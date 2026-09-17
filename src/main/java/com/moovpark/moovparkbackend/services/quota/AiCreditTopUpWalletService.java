package com.moovpark.moovparkbackend.services.quota;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.AiCreditTopUpGrant;
import com.moovpark.moovparkbackend.models.AiCreditTopUpReservation;
import com.moovpark.moovparkbackend.repositories.AiCreditTopUpGrantRepository;
import com.moovpark.moovparkbackend.repositories.AiCreditTopUpReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AiCreditTopUpWalletService {
    private final AiCreditTopUpGrantRepository grants;
    private final AiCreditTopUpReservationRepository reservations;
    private final ObjectMapper objectMapper;

    public record Result(boolean allowed, int reserved, int available, String status) {}
    private record Allocation(Integer grantId, int credits) {}

    @Transactional
    public Result reserve(Integer rootId, String reference, int credits, int ttlSeconds) {
        if (credits <= 0 || credits > 50_000) throw new IllegalArgumentException("credits out of range");
        if (reference == null || reference.isBlank() || reference.length() > 100)
            throw new IllegalArgumentException("invalid reference");
        Optional<AiCreditTopUpReservation> old = reservations.findByReferenceKey(reference);
        if (old.isPresent()) return result(old.get(), available(rootId));

        LocalDateTime now = LocalDateTime.now();
        releaseExpired(rootId, now);
        List<AiCreditTopUpGrant> fifo = grants.lockSpendableFifo(rootId, now);
        int available = fifo.stream().mapToInt(AiCreditTopUpGrant::getRemainingCredits).sum();
        if (available < credits) return new Result(false, 0, available, "INSUFFICIENT");

        int left = credits;
        List<Allocation> allocations = new ArrayList<>();
        for (AiCreditTopUpGrant grant : fifo) {
            if (left == 0) break;
            int take = Math.min(left, grant.getRemainingCredits());
            grant.setRemainingCredits(grant.getRemainingCredits() - take);
            allocations.add(new Allocation(grant.getId(), take));
            left -= take;
        }
        AiCreditTopUpReservation saved = reservations.save(AiCreditTopUpReservation.builder()
                .referenceKey(reference).rootPartnerId(rootId).reservedCredits(credits)
                .allocationsJson(write(allocations)).status(AiCreditTopUpReservation.Status.ACTIVE)
                .expiresAt(now.plusSeconds(Math.max(30, Math.min(ttlSeconds, 900)))).build());
        return result(saved, available - credits);
    }

    @Transactional
    public Result settle(String reference, int usedCredits) {
        AiCreditTopUpReservation r = reservations.lockByReferenceKey(reference)
                .orElseThrow(() -> new IllegalArgumentException("reservation not found"));
        if (r.getStatus() != AiCreditTopUpReservation.Status.ACTIVE) return result(r, 0);
        if (usedCredits < 0 || usedCredits > r.getReservedCredits())
            throw new IllegalArgumentException("used credits out of range");
        restoreUnused(r, usedCredits);
        r.setUsedCredits(usedCredits);
        r.setStatus(AiCreditTopUpReservation.Status.SETTLED);
        return result(r, 0);
    }

    @Transactional
    public Result release(String reference) {
        AiCreditTopUpReservation r = reservations.lockByReferenceKey(reference)
                .orElseThrow(() -> new IllegalArgumentException("reservation not found"));
        if (r.getStatus() != AiCreditTopUpReservation.Status.ACTIVE) return result(r, 0);
        restoreUnused(r, 0);
        r.setStatus(AiCreditTopUpReservation.Status.RELEASED);
        return result(r, 0);
    }

    private void releaseExpired(Integer rootId, LocalDateTime now) {
        for (AiCreditTopUpReservation r : reservations.lockExpired(rootId, now)) {
            restoreUnused(r, 0);
            r.setStatus(AiCreditTopUpReservation.Status.RELEASED);
        }
    }

    private void restoreUnused(AiCreditTopUpReservation r, int used) {
        List<Allocation> a = read(r.getAllocationsJson());
        int keep = used;
        for (Allocation x : a) {
            int consumed = Math.min(keep, x.credits());
            int refund = x.credits() - consumed;
            if (refund > 0) grants.lockById(x.grantId()).ifPresent(g ->
                    g.setRemainingCredits(g.getRemainingCredits() + refund));
            keep -= consumed;
        }
    }

    private int available(Integer rootId) {
        return grants.lockSpendableFifo(rootId, LocalDateTime.now()).stream()
                .mapToInt(AiCreditTopUpGrant::getRemainingCredits).sum();
    }
    private Result result(AiCreditTopUpReservation r, int available) {
        return new Result(r.getStatus() != AiCreditTopUpReservation.Status.RELEASED,
                r.getReservedCredits(), available, r.getStatus().name());
    }
    private String write(List<Allocation> value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (Exception e) { throw new IllegalStateException("cannot encode allocations", e); }
    }
    private List<Allocation> read(String value) {
        try { return objectMapper.readValue(value, new TypeReference<>() {}); }
        catch (Exception e) { throw new IllegalStateException("cannot decode allocations", e); }
    }
}
