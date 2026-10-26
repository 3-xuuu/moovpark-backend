package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.PointLedgerEntry;
import com.moovpark.moovparkbackend.models.PointWallet;
import com.moovpark.moovparkbackend.models.enums.PointLedgerEntryType;
import java.util.*;

/** Reconstruct only provable paid lots. Historical paid spending has no FIFO contract. */
public final class LegacyPaidPointAccounting {
    private LegacyPaidPointAccounting() {}
    public record Result(Map<Integer,Integer> remainingByTopup, String reason, Integer entryId,
                         Map<Integer,Integer> availableAtEntry) {
        public boolean complete() { return reason == null; }
    }
    private record Spend(Map<Integer,Integer> lots, int points) {}

    public static Result replay(PointWallet wallet, List<PointLedgerEntry> ledger) {
        return replay(wallet,ledger,Map.of());
    }

    public static Result replay(PointWallet wallet,List<PointLedgerEntry> ledger,Map<Integer,Map<Integer,Integer>> reviews) {
        var balances=checkBalances(wallet,ledger);
        if (balances!=null) return balances;
        Set<Integer> usedReviews=new HashSet<>();
        Map<Integer,Integer> lots = new LinkedHashMap<>();
        Map<Integer,Spend> spent = new HashMap<>();
        Set<Integer> returned = new HashSet<>();
        long paid=0, bonus=0;
        int last=0;
        for (var row:ledger) {
            if (row.getId()==null || row.getId()<=last || !Objects.equals(row.getWalletId(),wallet.getId())) {
                return failure("POINT_LEDGER_INCONSISTENT",row,lots);
            }
            last=row.getId();paid+=row.getPaidDelta();bonus+=row.getBonusDelta();
            if (paid<0 || bonus<0 || paid!=row.getPaidAfter() || bonus!=row.getBonusAfter()) {
                return failure("POINT_LEDGER_INCONSISTENT",row,lots);
            }
            int delta=row.getPaidDelta();
            if (delta==0) continue;
            var type=row.getEntryType();
            if (type==PointLedgerEntryType.TOPUP && delta>0) {
                if (row.getRefId()==null || lots.containsKey(row.getRefId())) return failure("TOPUP_LEDGER_MISMATCH",row,lots);
                lots.put(row.getRefId(),delta);
            } else if (type==PointLedgerEntryType.REDEEM_VOID && delta>0) {
                Spend original=spent.get(row.getRefId());
                if (original==null || original.points()!=delta || !returned.add(row.getRefId())) {
                    return failure("POINT_RETURN_SOURCE_MISMATCH",row,lots);
                }
                original.lots().forEach((lot,quantity) -> lots.merge(lot,quantity,Math::addExact));
            } else if ((type==PointLedgerEntryType.TOPUP_VOID || type==PointLedgerEntryType.CREDIT_MIGRATION) && delta<0) {
                int available=lots.getOrDefault(row.getRefId(),0);
                long quantity=-(long)delta;
                if (quantity>available) return failure("POINT_SOURCE_OVERDRAWN",row,lots);
                lots.put(row.getRefId(),available-(int)quantity);
            } else if ((type==PointLedgerEntryType.REDEEM || type==PointLedgerEntryType.REFUND || type==PointLedgerEntryType.ADJUST) && delta<0) {
                // A manual paid-point reduction (ADJUST) has no order to explain it, so even with a single source it is never
                // attributed automatically: it needs reviewed evidence. A positive ADJUST has no money source and still stops
                // replay (PAID_ADJUSTMENT_REQUIRES_EVIDENCE).
                long quantity=-(long)delta;
                var available=new LinkedHashMap<Integer,Integer>();
                lots.forEach((lot,balance) -> {if(balance>0) available.put(lot,balance);});
                long total=available.values().stream().mapToLong(Integer::longValue).sum();
                if (quantity>total) return failure("POINT_SOURCE_OVERDRAWN",row,lots);
                // With one source, or when emptying every source, attribution is exact.
                Map<Integer,Integer> uses=new LinkedHashMap<>();
                var reviewed=reviews.get(row.getId());
                if (type==PointLedgerEntryType.ADJUST && reviewed==null) return failure("POINT_LOT_ALLOCATION_REQUIRED",row,Map.copyOf(available));
                if (reviewed!=null) {
                    long assigned=reviewed.values().stream().mapToLong(Integer::longValue).sum();
                    if (reviewed.isEmpty() || assigned!=quantity || reviewed.entrySet().stream().anyMatch(e ->
                            e.getValue()<=0 || e.getValue()>available.getOrDefault(e.getKey(),0))) {
                        return failure("POINT_REVIEW_ALLOCATION_MISMATCH",row,lots);
                    }
                    uses.putAll(reviewed);usedReviews.add(row.getId());
                } else if (available.size()>1 && quantity!=total) return failure("POINT_LOT_ALLOCATION_REQUIRED",row,lots);
                else if (quantity==total) uses.putAll(available);
                else if (available.size()==1) uses.put(available.keySet().iterator().next(),(int)quantity);
                else return failure("POINT_SOURCE_OVERDRAWN",row,lots);
                uses.forEach((lot,used) -> lots.put(lot,lots.get(lot)-used));
                if (type==PointLedgerEntryType.REDEEM) {
                    if (row.getRefId()==null || spent.putIfAbsent(row.getRefId(),new Spend(Map.copyOf(uses),(int)quantity))!=null) {
                        return failure("POINT_RETURN_SOURCE_MISMATCH",row,lots);
                    }
                }
            } else return failure("PAID_ADJUSTMENT_REQUIRES_EVIDENCE",row,lots);
        }
        long total=lots.values().stream().mapToLong(Integer::longValue).sum();
        if (!usedReviews.equals(reviews.keySet())) return new Result(Map.of(),"POINT_REVIEW_ALLOCATION_MISMATCH",null,Map.of());
        if (paid!=wallet.getPaidBalance() || bonus!=wallet.getBonusBalance() || total!=paid) {
            return new Result(Map.of(),"POINT_LEDGER_INCONSISTENT",last,Map.copyOf(lots));
        }
        return new Result(Map.copyOf(lots),null,null,Map.of());
    }

    /** Validate the complete balance chain even when source attribution stops at an earlier ambiguity. */
    private static Result checkBalances(PointWallet wallet,List<PointLedgerEntry> ledger) {
        long paid=0,bonus=0;int last=0;
        for(var row:ledger) {
            if(row.getId()==null || row.getId()<=last || !Objects.equals(row.getWalletId(),wallet.getId())) {
                return failure("POINT_LEDGER_INCONSISTENT",row,Map.of());
            }
            last=row.getId();paid+=row.getPaidDelta();bonus+=row.getBonusDelta();
            if(paid<0 || bonus<0 || paid!=row.getPaidAfter() || bonus!=row.getBonusAfter()) {
                return failure("POINT_LEDGER_INCONSISTENT",row,Map.of());
            }
        }
        return paid==wallet.getPaidBalance() && bonus==wallet.getBonusBalance()?null:
                new Result(Map.of(),"POINT_LEDGER_INCONSISTENT",last,Map.of());
    }

    private static Result failure(String reason, PointLedgerEntry row, Map<Integer,Integer> lots) {
        return new Result(Map.of(),reason,row.getId(),Map.copyOf(lots));
    }
}
