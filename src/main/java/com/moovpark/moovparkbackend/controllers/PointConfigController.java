package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PointRequests.SaveCatalogItemRequest;
import com.moovpark.moovparkbackend.dto.request.PointRequests.SavePackageRequest;
import com.moovpark.moovparkbackend.dto.request.PointRequests.SaveProgramRequest;
import com.moovpark.moovparkbackend.dto.response.PointResponses.CatalogItemView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.PackageView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.ProgramView;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.points.PointCatalogService;
import com.moovpark.moovparkbackend.services.points.PointStockService;
import com.moovpark.moovparkbackend.services.points.PointPackageService;
import com.moovpark.moovparkbackend.services.points.PointProgramService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Cấu hình ví điểm của tổ hợp (docs/WALLET_POINTS_PLAN.md W1): chương trình điểm, gói nạp, danh
 * mục món.
 *
 * <p>Cửa ngoài ở URL ({@code Endpoints.POINTS_ROUTES}): đọc mở cho chủ tổ hợp / chủ khu, lễ tân và
 * kế toán; ghi chỉ tài khoản chủ (COMPLEX, PARTNER). Ai sửa cái gì — chỉ chủ tổ hợp với chương trình
 * và gói, chủ khu cho thuê với món của khu mình — do các service quyết.</p>
 */
@RestController
@RequestMapping("/api/partner/points")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('COMPLEX','CENTER','PARTNER','RECEPTION','ACCOUNTANT')")
@Tag(name = "Partner - Points", description = "Points wallet setup: program, top-up packages, catalog")
public class PointConfigController {

    private final CallerContextService callerContextService;
    private final PointProgramService programService;
    private final PointPackageService packageService;
    private final PointCatalogService catalogService;
    private final PointStockService stockService;

    // ───────────────────────────── chương trình ─────────────────────────────

    @Operation(summary = "Points program of the caller's complex (defaults when not set up yet)")
    @GetMapping("/program")
    @PreAuthorize("hasAnyRole('COMPLEX','CENTER','PARTNER','RECEPTION','ACCOUNTANT','CASHIER')")
    public ProgramView getProgram(@AuthenticationPrincipal User user) {
        return programService.get(callerContextService.resolve(user));
    }

    @Operation(summary = "Save the points program (complex owner only; point value locks after first issue)")
    @PutMapping("/program")
    public ProgramView saveProgram(@Valid @RequestBody SaveProgramRequest request,
                                   @AuthenticationPrincipal User user) {
        return programService.save(callerContextService.resolve(user), request);
    }

    // ───────────────────────────── gói nạp ─────────────────────────────

    @Operation(summary = "Top-up packages; price = paid points × point value")
    @GetMapping("/packages")
    public List<PackageView> listPackages(@RequestParam(defaultValue = "false") boolean includeInactive,
                                          @AuthenticationPrincipal User user) {
        return packageService.list(callerContextService.resolve(user), includeInactive);
    }

    @Operation(summary = "Create a top-up package (complex owner only)")
    @PostMapping("/packages")
    @ResponseStatus(HttpStatus.CREATED)
    public PackageView createPackage(@Valid @RequestBody SavePackageRequest request,
                                     @AuthenticationPrincipal User user) {
        return packageService.create(callerContextService.resolve(user), request);
    }

    @Operation(summary = "Update a top-up package (complex owner only)")
    @PutMapping("/packages/{id}")
    public PackageView updatePackage(@PathVariable Integer id, @Valid @RequestBody SavePackageRequest request,
                                     @AuthenticationPrincipal User user) {
        return packageService.update(callerContextService.resolve(user), id, request);
    }

    @Operation(summary = "Show or hide a top-up package (complex owner only)")
    @PostMapping("/packages/{id}/active")
    public PackageView setPackageActive(@PathVariable Integer id, @RequestParam boolean value,
                                        @AuthenticationPrincipal User user) {
        return packageService.setActive(callerContextService.resolve(user), id, value);
    }

    // ───────────────────────────── danh mục ─────────────────────────────

    @Operation(summary = "Catalog items; zone accounts see only their own zone's items")
    @GetMapping("/catalog")
    @PreAuthorize("hasAnyRole('COMPLEX','CENTER','PARTNER','RECEPTION','ACCOUNTANT','CASHIER')")
    public List<CatalogItemView> listCatalog(@RequestParam(required = false) Integer zoneId,
                                             @RequestParam(defaultValue = "false") boolean includeInactive,
                                             @AuthenticationPrincipal User user) {
        return catalogService.list(callerContextService.resolve(user), zoneId, includeInactive);
    }

    @Operation(summary = "Create a catalog item (complex owner: complex + self-run zones; leased zone owner: own zone)")
    @PostMapping("/catalog")
    @ResponseStatus(HttpStatus.CREATED)
    public CatalogItemView createCatalogItem(@Valid @RequestBody SaveCatalogItemRequest request,
                                             @AuthenticationPrincipal User user) {
        return catalogService.create(callerContextService.resolve(user), request);
    }

    @Operation(summary = "Update a catalog item")
    @PutMapping("/catalog/{id}")
    public CatalogItemView updateCatalogItem(@PathVariable Integer id,
                                             @Valid @RequestBody SaveCatalogItemRequest request,
                                             @AuthenticationPrincipal User user) {
        return catalogService.update(callerContextService.resolve(user), id, request);
    }

    @Operation(summary = "Show or hide a catalog item")
    @PostMapping("/catalog/{id}/active")
    public CatalogItemView setCatalogItemActive(@PathVariable Integer id, @RequestParam boolean value,
                                                @AuthenticationPrincipal User user) {
        return catalogService.setActive(callerContextService.resolve(user), id, value);
    }

    @PostMapping("/catalog/{id}/stock")
    public com.moovpark.moovparkbackend.dto.response.PointResponses.StockMovementView changeStock(
            @PathVariable Integer id, @Valid @RequestBody com.moovpark.moovparkbackend.dto.request.PointRequests.StockChangeRequest request,
            @AuthenticationPrincipal User user) {
        return stockService.change(callerContextService.resolve(user), user.getId(), id,
                request.quantityDelta(), request.note());
    }

    @GetMapping("/catalog/{id}/stock-movements")
    public java.util.List<com.moovpark.moovparkbackend.dto.response.PointResponses.StockMovementView> stockMovements(
            @PathVariable Integer id, @AuthenticationPrincipal User user) {
        return stockService.history(callerContextService.resolve(user), id);
    }
}
