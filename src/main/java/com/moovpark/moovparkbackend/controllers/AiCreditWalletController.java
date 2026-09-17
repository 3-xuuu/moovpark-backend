package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.services.quota.AiCreditTopUpWalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public/ai/credit-wallet")
public class AiCreditWalletController {
    private final AiCreditTopUpWalletService wallet;
    @Value("${app.ai.service-key:}") private String serviceKey;

    public record ReserveRequest(Integer rootId, String reference, int credits, int ttlSeconds) {}
    public record SettleRequest(String reference, int usedCredits) {}
    public record ReleaseRequest(String reference) {}

    @PostMapping("/reserve")
    public AiCreditTopUpWalletService.Result reserve(@RequestBody ReserveRequest req,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        verify(key);
        return wallet.reserve(req.rootId(), req.reference(), req.credits(), req.ttlSeconds());
    }
    @PostMapping("/settle")
    public AiCreditTopUpWalletService.Result settle(@RequestBody SettleRequest req,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        verify(key); return wallet.settle(req.reference(), req.usedCredits());
    }
    @PostMapping("/release")
    public AiCreditTopUpWalletService.Result release(@RequestBody ReleaseRequest req,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        verify(key); return wallet.release(req.reference());
    }
    private void verify(String key) {
        if (serviceKey != null && !serviceKey.isBlank() && !serviceKey.equals(key))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid AI service key");
    }
}
