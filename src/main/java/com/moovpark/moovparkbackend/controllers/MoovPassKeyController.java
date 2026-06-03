package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.GenerateMoovPassRequest;
import com.moovpark.moovparkbackend.dto.request.TopUpSessionsRequest;
import com.moovpark.moovparkbackend.dto.response.MoovPassKeyResponses.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.MoovPassKeyService;
import com.moovpark.moovparkbackend.services.PartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/partner/moovpass-keys")
@RequiredArgsConstructor
@Tag(name = "Partner - MoovPass Keys", description = "MoovPass key generation and management")
public class MoovPassKeyController {

    private final MoovPassKeyService keyService;
    private final PartnerService partnerService;

    @Operation(summary = "List all keys (center-aware)")
    @GetMapping
    public ResponseEntity<List<KeySummary>> listKeys(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(keyService.listKeys(getPartnerId(user)));
    }

    @Operation(summary = "Get form data for key generation (users + classes dropdowns)")
    @GetMapping("/generate-form")
    public ResponseEntity<GenerateFormData> getGenerateForm(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(keyService.getGenerateFormData(getPartnerId(user)));
    }

    @Operation(summary = "Generate MoovPass keys (batch for EntryPass, single for ClassPass)")
    @PostMapping("/generate")
    public ResponseEntity<GenerateResult> generateKeys(
            @Valid @RequestBody GenerateMoovPassRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(keyService.generateKeys(request, getPartnerId(user)));
    }

    @Operation(summary = "Get single key print data (with QR code)")
    @GetMapping("/print/{id}")
    public ResponseEntity<PrintKeyData> printKey(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(keyService.getPrintKey(id, getPartnerId(user)));
    }

    @Operation(summary = "Get batch key print data")
    @GetMapping("/print")
    public ResponseEntity<List<PrintKeyData>> printKeys(
            @RequestParam String ids,
            @AuthenticationPrincipal User user) {
        var idList = Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Integer::parseInt)
                .toList();
        return ResponseEntity.ok(keyService.getPrintKeys(idList, getPartnerId(user)));
    }

    @Operation(summary = "Top-up sessions into an existing Session Pass (cộng buổi vào thẻ cũ)")
    @PostMapping("/{id}/top-up")
    public ResponseEntity<Void> topUpSessions(
            @PathVariable Integer id,
            @Valid @RequestBody TopUpSessionsRequest request,
            @AuthenticationPrincipal User user) {
        keyService.topUpSessions(id, request.additionalSessions(), request.amount(),
                request.note(), request.bankAccountIndex(), getPartnerId(user));
        return ResponseEntity.noContent().build();
    }

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }
}

