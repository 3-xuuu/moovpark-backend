package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.RevenueResponses.PartnerRevenueSummary;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Revenue API — query du lieu doanh thu tu revenue_ledger.
 * <p>
 * <b>WHY tach controller rieng (khong nhap vao PartnerController):</b>
 *   - PartnerController da rat lon (~350 dong, multi-role mixing).
 *   - Revenue la concern doc lap: Co the chuyen sang microservice/read-replica
 *     trong tuong lai ma khong dong vao Partner CRUD.
 *   - URL prefix /api/partner/revenue (singular) tach voi /api/partners
 *     (collection CRUD) — REST convention.
 * <p>
 * <b>Auth scope:</b> Bat ky role co tenant nao deu duoc xem doanh thu cua tenant
 * minh thuoc ve. Service tu resolve Complex vs Zone scope dua tren parentId.
 * STAFF roles (RECEPTION/SALES/ACADEMIC) co the can phan quyen mo hon — hien
 * tai gioi han admin roles thoi de tranh leak so lieu tai chinh.
 */
@RestController
@RequestMapping("/api/partner/revenue")
@RequiredArgsConstructor
@Tag(name = "Partner - Revenue", description = "Roll-up doanh thu tu revenue_ledger")
public class PartnerRevenueController {

    private final RevenueLedgerService revenueLedgerService;
    private final PartnerService partnerService;
    private final com.moovpark.moovparkbackend.services.RevenueLedgerRowsService ledgerRowsService;

    /** TC-E-13. No partnerId parameter by design: scope is derived from the caller (root = whole tree, branch = itself). */
    @Operation(summary = "Ledger rows (paged) cua tenant caller")
    @GetMapping("/ledger")
    public ResponseEntity<com.moovpark.moovparkbackend.dto.response.RevenueResponses.LedgerPage> getLedger(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String currency,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ledgerRowsService.forCaller(user, from, to, currency, page, size));
    }

    /**
     * GET /api/partner/revenue/summary?from=YYYY-MM-DD&to=YYYY-MM-DD
     * <p>
     * Tra ve breakdown theo source_type + daily trend cho tenant cua caller.
     * Khong nhan tenantId qua query param de tranh leak data: tenant id luon
     * derive tu user authenticated.
     */
    @Operation(summary = "Doanh thu tach theo tung currency, khong quy doi FX")
    @GetMapping("/currency-groups")
    public ResponseEntity<com.moovpark.moovparkbackend.dto.response.RevenueResponses.PartnerRevenueCurrencyGroups>
    getCurrencyGroups(
            @AuthenticationPrincipal User user,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        var partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(revenueLedgerService.getCurrencyGroupsForPartner(partnerId, from, to));
    }

    @Operation(summary = "Roll-up doanh thu cua tenant caller (Complex hoac Zone)")
    @GetMapping("/summary")
    // Phân quyền gom về SecurityConfig (Endpoints.REVENUE_ROUTES).
    public ResponseEntity<PartnerRevenueSummary> getSummary(
            @AuthenticationPrincipal User user,
            @Parameter(description = "Ngay bat dau (inclusive), format YYYY-MM-DD")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Ngay ket thuc (inclusive), format YYYY-MM-DD")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "ISO 4217 code (vd VND): chi xem doanh thu cua dong tien nay, khong quy doi")
            @RequestParam(required = false) String currency
    ) {
        var partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(revenueLedgerService.getSummaryForPartner(partnerId, from, to, currency));
    }
}
