package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.TalentRosterRequests.Invite;
import com.moovpark.moovparkbackend.dto.request.TalentRosterRequests.ManagedProfile;
import com.moovpark.moovparkbackend.dto.response.TalentRosterResponses.RosterEntry;
import com.moovpark.moovparkbackend.dto.response.TalentRosterResponses.RosterOverview;
import com.moovpark.moovparkbackend.security.TalentEmployerPrincipal;
import com.moovpark.moovparkbackend.services.talent.TalentRosterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Danh sách gia sư đăng hộ của trung tâm gia sư Lite (role TALENT_EMPLOYER, chain /api/talent/employer/**). partnerId lấy từ
 * token. Tổ chức không phải TUTOR_CENTER nhận {@code TALENT_ROSTER_TUTOR_CENTER_ONLY}.
 */
@RestController
@RequestMapping("/api/talent/employer/roster")
@RequiredArgsConstructor
@Tag(name = "Talent Employer Roster", description = "Trung tâm gia sư Lite: mời gia sư, tạo hồ sơ đăng hộ, gỡ khỏi danh sách")
public class TalentEmployerRosterController {

    private final TalentRosterService roster;

    @Operation(summary = "Danh sách gia sư của trung tâm kèm trạng thái, hạn mức còn lại")
    @GetMapping
    public ResponseEntity<RosterOverview> list(@AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(roster.overview(principal.partnerId()));
    }

    @Operation(summary = "Mời gia sư (email + tên) đồng ý cho trung tâm đăng hộ. Email chưa có hồ sơ và đã có hồ sơ cho cùng một phản hồi")
    @PostMapping("/invites")
    public ResponseEntity<RosterEntry> invite(@Valid @RequestBody Invite request,
                                              @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(roster.invite(principal.partnerId(), request));
    }

    @Operation(summary = "Tạo hồ sơ tối thiểu cho gia sư chưa có tài khoản rồi mời; hồ sơ chỉ công khai sau khi gia sư đồng ý")
    @PostMapping("/managed-profiles")
    public ResponseEntity<RosterEntry> createManaged(@Valid @RequestBody ManagedProfile request,
                                                     @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(roster.createManaged(principal.partnerId(), request));
    }

    @Operation(summary = "Gửi lại lời mời đang chờ (cách lần trước tối thiểu 24 giờ; link cũ chết)")
    @PostMapping("/{id}/resend")
    public ResponseEntity<RosterEntry> resend(@PathVariable Integer id, @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(roster.resend(principal.partnerId(), id));
    }

    @Operation(summary = "Gỡ gia sư khỏi danh sách (hồ sơ ẩn ngay; hồ sơ đăng hộ không còn ai đại diện thì xoá dữ liệu)")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remove(@PathVariable Integer id, @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        roster.remove(principal.partnerId(), id);
        return ResponseEntity.noContent().build();
    }
}
