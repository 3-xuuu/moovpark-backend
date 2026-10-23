package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.SessionLedgerEntry;
import com.moovpark.moovparkbackend.models.enums.LedgerEntryType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * C2: replay append-only ledger as FIFO lots. Attendance reversal restores the original units (and their price),
 * rather than buying a new unit at today's price. Debt consumes the next purchased units before they become available.
 * This class does no I/O; money is divided by cumulative rounding so a whole lot always sums to the original receipt.
 */
public final class SessionLotAccounting {
    private SessionLotAccounting() {}

    public record Slice(Integer sourceLotId, int quantity, BigDecimal amount, String currency, boolean paid) {
        public Slice(Integer sourceLotId, int quantity, BigDecimal amount, String currency) {
            this(sourceLotId, quantity, amount, currency, amount != null && amount.signum() > 0);
        }
    }
    public record Valuation(BigDecimal acquiredValue, BigDecimal remainingValue, BigDecimal consumedValue, int acquiredSessions, int paidSessions, int paidRemaining,
                            int balance, String currency, boolean complete, boolean mixedCurrencies,
                            List<Slice> remainingLots, List<Slice> acquiredLots) {}

    private static final class Unit {
        final Integer origin;
        final int order;
        final boolean paid;
        final BigDecimal amount;
        final String currency;
        Unit(Integer origin, int order, BigDecimal amount, String currency, boolean paid) {
            this.paid = paid;
            this.origin = origin; this.order = order; this.amount = amount; this.currency = currency;
        }
    }
    private static final class Debit {
        Unit unit;
        boolean active = true;
        Debit(Unit unit) { this.unit = unit; }
    }
    private static final class Card {
        final List<Unit> available = new ArrayList<>();
        final List<Unit> acquiredUnits = new ArrayList<>();
        final List<Debit> debt = new ArrayList<>();
        final Map<Integer, List<Debit>> attendance = new HashMap<>();
        BigDecimal acquired = BigDecimal.ZERO;
        int paid, balance, acquiredSessions;
        boolean complete = true;
        int unresolvedCorrections;
        final Set<String> currencies = new HashSet<>();
    }

    /** C12: cumulative charged session value, separated by actual lot currency. No cash-receipt meaning. */
    public record EarnedSnapshot(Map<String,BigDecimal> amounts, int chargedSessions, int freeSessions, int unresolvedSessions) {}

    /** Same FIFO replay as refund/transfer valuation; caller supplies one student's class history in posting order. */
    public static EarnedSnapshot earned(List<SessionLedgerEntry> entries) {
        var amounts=new TreeMap<String,BigDecimal>();
        int charged=0,free=0,unresolved=0;
        for (var item:replay(entries).entrySet()) {
            var card=item.getValue();
            unresolved+=card.unresolvedCorrections;
            for (var debits:card.attendance.values()) for (var debit:debits) {
                if (!debit.active) continue;
                charged++;
                var unit=debit.unit;
                if (item.getKey()==null || unit==null || unit.amount==null
                        || unit.paid && (unit.currency==null || unit.currency.isBlank())) {
                    unresolved++;
                } else if (!unit.paid) free++;
                else amounts.merge(unit.currency,unit.amount,BigDecimal::add);
            }
        }
        return new EarnedSnapshot(Collections.unmodifiableMap(amounts),charged,free,unresolved);
    }

    /** Caller supplies entries of ONE enrollment ordered by createdAt, then id. */
    public static Valuation value(List<SessionLedgerEntry> entries, Collection<Integer> keyIds) {
        Map<Integer, Card> cards = replay(entries);
        BigDecimal acquired = BigDecimal.ZERO, remaining = BigDecimal.ZERO, consumed = BigDecimal.ZERO;
        int paid = 0, paidRemaining = 0, balance = 0, acquiredSessions = 0;
        boolean complete = true;
        Set<String> currencies = new HashSet<>();
        List<Slice> slices = new ArrayList<>(), acquiredLots = new ArrayList<>();
        for (Integer keyId : keyIds) {
            Card c = cards.get(keyId);
            if (c == null) { complete = false; continue; }
            acquired = acquired.add(c.acquired); paid += c.paid; balance += c.balance; acquiredSessions += c.acquiredSessions;
            complete &= c.complete;
            currencies.addAll(c.currencies);
            for (Unit unit : c.available) {
                if (unit.amount == null) { complete = false; continue; }
                remaining = remaining.add(unit.amount);
                if (unit.paid) paidRemaining++;
            }
            for (var debits : c.attendance.values()) for (Debit debit : debits) {
                if (debit.active && debit.unit != null && debit.unit.amount != null) consumed = consumed.add(debit.unit.amount);
            }
            slices.addAll(slices(c.available));
            acquiredLots.addAll(slices(c.acquiredUnits));
        }
        boolean mixed = currencies.size() > 1;
        return new Valuation(mixed ? BigDecimal.ZERO : acquired, mixed ? BigDecimal.ZERO : remaining,
                mixed ? BigDecimal.ZERO : consumed, acquiredSessions, paid, paidRemaining, balance,
                currencies.size() == 1 ? currencies.iterator().next() : null,
                complete && currencies.size() <= 1, currencies.size() > 1, List.copyOf(slices), List.copyOf(acquiredLots));
    }

    public static List<Slice> transferLots(List<SessionLedgerEntry> entries, Integer keyId, int quantity) {
        Card card = replay(entries).get(keyId);
        if (card == null || quantity < 0 || quantity > card.available.size()) {
            throw new IllegalStateException("Session ledger does not cover the sessions being transferred.");
        }
        return slices(card.available.subList(0, quantity));
    }

    private static Map<Integer, Card> replay(List<SessionLedgerEntry> entries) {
        Map<Integer, Card> cards = new LinkedHashMap<>();
        int order = 0;
        for (SessionLedgerEntry e : entries) {
            Card c = cards.computeIfAbsent(e.getMoovPassKeyId(), ignored -> new Card());
            int quantity = e.getQuantity();
            c.balance += quantity;
            if (e.getEntryType() == LedgerEntryType.CONSUME_REVERSAL) {
                List<Debit> debits = c.attendance.getOrDefault(e.getClassScheduleId(), List.of());
                int restored = 0;
                for (int i = debits.size() - 1; i >= 0 && restored < quantity; i--) {
                    Debit d = debits.get(i);
                    if (!d.active) continue;
                    d.active = false; restored++;
                    if (d.unit != null) c.available.add(d.unit);
                }
                // Old orphan reversals have no known purchase price; never invent money for them.
                while (restored++ < quantity) { c.available.add(new Unit(null, order++, null, null, false)); c.complete = false; c.unresolvedCorrections++; }
                c.available.sort(Comparator.comparingInt(u -> u.order));
            } else if (quantity > 0) {
                c.acquiredSessions += quantity;
                BigDecimal amount = e.getLotAmount();
                String currency = e.getLotCurrency();
                boolean priced = amount != null && amount.signum() >= 0
                        && (amount.signum() == 0 || currency != null && !currency.isBlank());
                c.complete &= priced;
                boolean paid=priced && (e.getPaidLot()!=null ? e.getPaidLot() : amount.signum()>0);
                if (priced) {
                    c.acquired = c.acquired.add(amount);
                    if (paid) { c.paid += quantity; if (currency!=null) c.currencies.add(currency); }
                }
                BigDecimal previous = BigDecimal.ZERO;
                for (int i = 1; i <= quantity; i++) {
                    BigDecimal cumulative = priced ? amount.multiply(BigDecimal.valueOf(i))
                            .divide(BigDecimal.valueOf(quantity), 2, RoundingMode.HALF_UP) : null;
                    Unit unit = new Unit(e.getSourceLotId() == null ? e.getId() : e.getSourceLotId(), order++,
                            priced ? cumulative.subtract(previous) : null, currency, paid);
                    c.acquiredUnits.add(unit);
                    if (priced) previous = cumulative;
                    Debit owed = c.debt.stream().filter(d -> d.active && d.unit == null).findFirst().orElse(null);
                    if (owed == null) c.available.add(unit); else owed.unit = unit;
                }
            } else {
                for (int i = 0; i < -quantity; i++) {
                    Unit unit = c.available.isEmpty() ? null : c.available.remove(0);
                    Debit debit = new Debit(unit);
                    if (unit == null) c.debt.add(debit);
                    if (e.getEntryType().isPerSession()) {
                        c.attendance.computeIfAbsent(e.getClassScheduleId(), ignored -> new ArrayList<>()).add(debit);
                    }
                }
            }
        }
        return cards;
    }

    private static List<Slice> slices(List<Unit> units) {
        List<Slice> out = new ArrayList<>();
        // Keep units with the same origin and price together. Transfers preserve rounding residuals exactly.
        for (Unit u : units) {
            Slice last = out.isEmpty() ? null : out.get(out.size() - 1);
            if (last != null && Objects.equals(last.sourceLotId(), u.origin) && Objects.equals(last.currency(), u.currency) && last.paid() == u.paid
                    && last.amount() != null && u.amount != null
                    && last.amount().compareTo(u.amount.multiply(BigDecimal.valueOf(last.quantity()))) == 0) {
                out.set(out.size() - 1, new Slice(u.origin, last.quantity() + 1, last.amount().add(u.amount), u.currency, u.paid));
            } else out.add(new Slice(u.origin, 1, u.amount, u.currency, u.paid));
        }
        return out;
    }
}
