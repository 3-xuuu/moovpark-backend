package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.security.AiServiceKeyGuard;
import com.moovpark.moovparkbackend.services.quota.AiCreditTopUpWalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public/ai/credit-wallet")
public class AiCreditWalletController {
    private final AiCreditTopUpWalletService wallet;
    private final AiServiceKeyGuard serviceKeyGuard;

    public record ReserveRequest(Integer rootId, String reference, int credits, int ttlSeconds) {}
    public record SettleRequest(String reference, int usedCredits) {}
    public record ReleaseRequest(String reference) {}

    @PostMapping("/reserve")
    public AiCreditTopUpWalletService.Result reserve(@RequestBody ReserveRequest req,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return wallet.reserve(req.rootId(), req.reference(), req.credits(), req.ttlSeconds());
    }
    @PostMapping("/settle")
    public AiCreditTopUpWalletService.Result settle(@RequestBody SettleRequest req,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return wallet.settle(req.reference(), req.usedCredits());
    }
    @PostMapping("/release")
    public AiCreditTopUpWalletService.Result release(@RequestBody ReleaseRequest req,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return wallet.release(req.reference());
    }
}
