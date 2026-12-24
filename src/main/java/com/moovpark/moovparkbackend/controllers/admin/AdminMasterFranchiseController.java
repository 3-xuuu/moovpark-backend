package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.services.master.MasterFranchiseService;
import com.moovpark.moovparkbackend.services.master.MasterFranchiseService.View;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin/master-franchise")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
public class AdminMasterFranchiseController {

    private final MasterFranchiseService service;

    public record CreateRequest(Integer investmentId, @NotBlank @Size(max = 255) String name,
                                @NotBlank @Size(min = 2, max = 2) String country,
                                @NotBlank @Size(max = 120) String province, @NotNull LocalDate termStart) {}

    public record LocationRequest(@NotNull Integer partnerId, @NotNull LocalDate openedOn, @Positive Integer provinceNumber) {}

    public record FeeRequest(@Positive long amount, @NotBlank @Size(max = 10) String currency,
                             @NotNull LocalDate collectedOn) {}

    public record PaidRequest(@NotNull LocalDate paidOn) {}

    @GetMapping
    public List<View> list() {
        return service.list();
    }

    @PostMapping
    public View create(@Valid @RequestBody CreateRequest r) {
        return service.create(r.investmentId(), r.name(), r.country(), r.province(), r.termStart());
    }

    @PostMapping("/{id}/renew")
    public View renew(@PathVariable Long id) {
        return service.renew(id);
    }

    @PostMapping("/{id}/end")
    public View end(@PathVariable Long id) {
        return service.end(id);
    }

    @PostMapping("/{id}/locations")
    public View addLocation(@PathVariable Long id, @Valid @RequestBody LocationRequest r) {
        return service.addLocation(id, r.partnerId(), r.openedOn(), r.provinceNumber());
    }

    @DeleteMapping("/locations/{locationId}")
    public View removeLocation(@PathVariable Long locationId) {
        return service.removeLocation(locationId);
    }

    @PostMapping("/locations/{locationId}/license-fee")
    public View licenseFee(@PathVariable Long locationId, @Valid @RequestBody FeeRequest r) {
        return service.recordLicenseFee(locationId, r.amount(), r.currency(), r.collectedOn());
    }

    @PostMapping("/earnings/{earningId}/paid")
    public View paid(@PathVariable Long earningId, @Valid @RequestBody PaidRequest r) {
        return service.markPaid(earningId, r.paidOn());
    }
}
