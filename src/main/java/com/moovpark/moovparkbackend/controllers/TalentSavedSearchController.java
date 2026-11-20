package com.moovpark.moovparkbackend.controllers;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.services.talent.TalentSavedSearchService;
import com.moovpark.moovparkbackend.services.talent.TalentSavedSearchService.Request;
import com.moovpark.moovparkbackend.services.talent.TalentSavedSearchService.View;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Tìm kiếm việc đã lưu + báo tin mới của ứng viên đang đăng nhập (talent.moovpark.com/me). */
@RestController
@RequestMapping("/api/talent/me/saved-searches")
@RequiredArgsConstructor
@Tag(name = "Talent - Saved searches", description = "Tìm kiếm việc đã lưu và thư báo tin mới")
public class TalentSavedSearchController {

    private final TalentProfileRepository profiles;
    private final TalentSavedSearchService service;

    public record NotifyRequest(@JsonProperty("notify") @NotNull Boolean notifyOn) {}

    @Operation(summary = "Lưu một tìm kiếm việc (tối đa 10)")
    @PostMapping
    @Transactional
    public ResponseEntity<View> create(@AuthenticationPrincipal UserDetails principal, @Valid @RequestBody Request request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(resolveSelf(principal), request));
    }

    @Operation(summary = "Các tìm kiếm đã lưu, mới nhất trước")
    @GetMapping
    @Transactional(readOnly = true)
    public List<View> list(@AuthenticationPrincipal UserDetails principal) {
        return service.list(resolveSelf(principal));
    }

    @Operation(summary = "Bật/tắt thư báo tin mới cho một tìm kiếm")
    @PatchMapping("/{id}")
    @Transactional
    public View setNotify(@AuthenticationPrincipal UserDetails principal, @PathVariable Integer id,
                          @Valid @RequestBody NotifyRequest request) {
        return service.setNotify(resolveSelf(principal), id, request.notifyOn());
    }

    @Operation(summary = "Xoá một tìm kiếm đã lưu")
    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserDetails principal, @PathVariable Integer id) {
        service.delete(resolveSelf(principal), id);
        return ResponseEntity.noContent().build();
    }

    /** Ghi thì khoá dòng hồ sơ (giữ hạn mức 10 đúng khi gọi song song), đọc thì không. */
    private TalentProfile resolveSelf(UserDetails principal) {
        if (principal == null) throw new ResourceNotFoundException("Could not identify the signed-in candidate.");
        var profile = org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly()
                ? profiles.findByEmail(principal.getUsername())
                : profiles.findByEmailForUpdate(principal.getUsername());
        return profile.orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found."));
    }
}
