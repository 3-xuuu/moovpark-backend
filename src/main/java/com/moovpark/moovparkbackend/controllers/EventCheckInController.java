package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.EventRegistrationResponses.CheckInDashboard;
import com.moovpark.moovparkbackend.dto.response.EventRegistrationResponses.CheckInResult;
import com.moovpark.moovparkbackend.dto.response.EventRegistrationResponses.EventScanHistoryRow;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.EventCheckInService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * EventCheckInController — Endpoints cho staff quet QR tai cua su kien
 * + admin dashboard live theo doi diem danh.
 */
@RestController
@RequestMapping("/api/event-check-in")
@RequiredArgsConstructor
// [D] Toàn bộ là thao tác staff tại cửa sự kiện (scan QR + dashboard).
@PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','GATE_SCANNER')")
@Tag(name = "Event Check-in", description = "Quet ma QR va theo doi check-in tai su kien")
public class EventCheckInController {

    private final EventCheckInService checkInService;

    /**
     * Request body cho scan endpoint.
     *
     * WHY record + @RequestBody? Validation o service layer, body nho gon.
     * count optional → null = default cho ca nhom vao.
     */
    public record ScanRequest(String ticketCode, Integer count) {}

    @Operation(summary = "[STAFF] Quet QR de check-in")
    @PostMapping("/scan")
    public ResponseEntity<CheckInResult> scan(
            @RequestBody ScanRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(checkInService.scan(request.ticketCode(), request.count(), user));
    }

    @Operation(summary = "[ADMIN] Dashboard live cua 1 event")
    @GetMapping("/events/{eventId}")
    public ResponseEntity<CheckInDashboard> dashboard(@PathVariable Integer eventId,
                                                      @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(checkInService.getEventDashboard(eventId, user));
    }

    /**
     * [WEB ADMIN] Paginated history các scan event ticket — phục vụ trang
     * /admin/scan/history tab "Event".
     *
     * <p>WHY hierarchy 1 tầng: design Staff/Gate Scanner gắn vào leaf Partner.
     * COMPLEX/CENTER chỉ aggregate view của con trực tiếp.</p>
     */
    @Operation(summary = "[ADMIN] Paginated history event check-in scans")
    @GetMapping("/history")
    public ResponseEntity<Page<EventScanHistoryRow>> getHistory(
            @RequestParam Integer partnerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @PageableDefault(size = 20) Pageable pageable,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(
                checkInService.getCheckInHistory(partnerId, fromDate, toDate, pageable, user));
    }
}
