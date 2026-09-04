package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.integration.proguidepass.HybeLiveSessionClient;
import com.moovpark.moovparkbackend.integration.proguidepass.HybeLiveSessionClient.HybeLiveSession;
import com.moovpark.moovparkbackend.integration.proguidepass.ProGuidePassTokenFactory;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.ChatMembershipService;
import com.moovpark.moovparkbackend.services.push.CallRingPushService;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * HybeLiveController — cầu nối MoovPark ↔ HybeLive (live session của ProGuidePass).
 *
 * <h3>WHY có controller này (token exchange):</h3>
 * Teacher login MoovPark cầm token MoovPark (HS512, không iss/aud) — HybeLive
 * KHÔNG chấp nhận. SigningKey của ProGuidePass chỉ được giữ ở server MoovPark,
 * tuyệt đối không đẩy xuống FE. Nên FE gọi controller này (Bearer = token
 * MoovPark); BE xác thực teacher rồi mint token ProGuidePass để (1) gọi HybeLive
 * tạo phòng và (2) cấp lại cho FE 1 token ngắn hạn để vào hub/LiveKit.
 *
 * <h3>Identity:</h3>
 * {@code sub = "moovpark:<userId>"} — namespace để không đụng user thật của
 * ProGuidePass; mint NHẤT QUÁN cho cùng teacher (HybeLive check host theo sub).
 */
@RestController
@RequiredArgsConstructor
@Slf4j
@RequestMapping("/api/hybelive")
@Tag(name = "HybeLive", description = "[WEB/APP] Tạo & tham gia phòng live HybeLive (ProGuidePass)")
public class HybeLiveController {

    private final HybeLiveSessionClient hybeLiveClient;
    private final ProGuidePassTokenFactory tokenFactory;
    private final NotificationService notificationService;
    private final CallRingPushService callRingPushService;
    private final TeacherRepository teacherRepository;
    private final ParentRepository parentRepository;
    private final PlanQuotaValidator quotaValidator;
    private final ChatMembershipService chatMembershipService;

    /** sub gửi sang ProGuidePass — namespace theo userId của MoovPark. */
    private static String subFor(User user) {
        return "moovpark:" + user.getId();
    }

    /**
     * Tên hiển thị (claim {@code name} của JWT HybeLive → callerName/hostName mà
     * đầu kia thấy).
     *
     * <p><b>WHY ưu tiên hồ sơ Teacher/Parent thay vì {@code User.fullName}:</b>
     * Tên thật của GV/PH nằm ở entity hồ sơ ({@code Teacher.fullName} /
     * {@code Parent.fullName}) — {@code User.fullName} thường RỖNG với tài khoản
     * giáo viên, khiến code cũ rơi xuống fallback {@code username} (vd hiện
     * "Teacher AB" thay vì "Alim Hussain"). Đây cũng đúng nguồn mà
     * {@code ChatController} dùng để resolve {@code partnerName} (đang hiển thị
     * đúng), nên đồng bộ 2 luồng. Thứ tự fallback: hồ sơ → User.fullName → username.</p>
     */
    private String displayNameOf(User user) {
        String profileName = teacherRepository.findByUserId(user.getId())
                .map(t -> t.getFullName())
                .filter(s -> s != null && !s.isBlank())
                .orElseGet(() -> parentRepository.findByUserId(user.getId())
                        .map(p -> p.getFullName())
                        .filter(s -> s != null && !s.isBlank())
                        .orElse(null));
        if (profileName != null && !profileName.isBlank()) {
            return profileName;
        }
        return (user.getFullName() != null && !user.getFullName().isBlank())
                ? user.getFullName() : user.getUsername();
    }

    // Chỉ TEACHER được host (tạo phòng). PARENT chỉ join nên không có quyền ở đây.
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(summary = "[WEB/APP] Tạo phòng live HybeLive (BE broker, FE không cầm key ProGuidePass)")
    @PostMapping("/sessions")
    public ResponseEntity<CreateSessionResponse> createSession(
            @RequestBody(required = false) CreateSessionRequest req,
            @AuthenticationPrincipal User user) {

        // Plan gate follows LIVE_SESSIONS for the tenant's current plan.
        // An unassigned teacher has no tenant subscription to validate, so keep fail-open.
        assertLiveSessionsAllowed(user);

        String sub = subFor(user);
        String name = displayNameOf(user);
        String sessionName = (req != null && req.name() != null && !req.name().isBlank())
                ? req.name() : "Live • " + name;
        String hostDisplay = (req != null && req.hostDisplayName() != null && !req.hostDisplayName().isBlank())
                ? req.hostDisplayName() : name;

        HybeLiveSession session = hybeLiveClient.createSession(
                sub, name, user.getEmail(), sessionName, hostDisplay);

        // Token ngắn hạn cho FE vào hub/LiveKit. Cùng sub → host-check ở HybeLive
        // (DELETE / livekit-token role=host) sẽ khớp đúng phòng vừa tạo.
        String feToken = tokenFactory.mintToken(sub, name, name, user.getEmail());

        return ResponseEntity.ok(new CreateSessionResponse(
                session,
                hybeLiveClient.getBaseUrl(),
                hybeLiveClient.getBaseUrl() + session.qrUrl(),
                feToken,
                tokenFactory.getAccessTokenMinutes()));
    }

    // TEACHER (host) + PARENT (visitor web join) đều cần token để vào hub/LiveKit.
    @PreAuthorize("hasAnyRole('TEACHER', 'PARENT')")
    @Operation(summary = "[WEB/APP] Cấp token ProGuidePass ngắn hạn cho FE (vào hub/LiveKit, refresh)")
    @PostMapping("/token")
    public ResponseEntity<TokenResponse> issueToken(@AuthenticationPrincipal User user) {
        // The web host creates sessions directly through the HybeLive hub after this
        // exchange, so gating only POST /sessions leaves a complete bypass.
        assertLiveSessionsAllowed(user);
        String name = displayNameOf(user);
        String token = tokenFactory.mintToken(subFor(user), name, name, user.getEmail());
        return ResponseEntity.ok(new TokenResponse(
                token, hybeLiveClient.getBaseUrl(), tokenFactory.getAccessTokenMinutes()));
    }

    // TEACHER + PARENT đều có thể là caller của cuộc gọi 1-1.
    @PreAuthorize("hasAnyRole('TEACHER', 'PARENT')")
    @Operation(summary = "[APP] Đẩy push 'cuộc gọi đến' để đánh thức app callee khi đang đóng/nền")
    @PostMapping("/call-push")
    public ResponseEntity<Void> callPush(
            @RequestBody CallPushRequest req,
            @AuthenticationPrincipal User user) {

        if (req == null || req.calleeUserId() == null || req.calleeUserId().isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        // Role callee = NGƯỢC với caller (teacher↔parent). Suy từ principal —
        // KHÔNG tin client để khỏi bị spoof target app OneSignal.
        Integer calleeUserId = parseAndAuthorizeCallee(user, req.calleeUserId());
        boolean callerIsTeacher = user.getRoles() != null && user.getRoles().contains(UserRole.TEACHER);
        boolean calleeIsTeacher = !callerIsTeacher;
        String caller = displayNameOf(user);
        String callee = calleeUserId.toString();

        // Ưu tiên CHUÔNG killed-state (FCM data + APNs VoIP) → app callee tự bật
        // CallKit/ConnectionService đổ chuông như cuộc gọi thật.
        int rang = callRingPushService.sendCallRing(
                callee, calleeIsTeacher, caller, req.callId(), req.roomName());

        log.info("call-push: callee={} calleeIsTeacher={} deviceRang={} → {}",
                callee, calleeIsTeacher, rang, rang == 0 ? "external_id(web+mobile)" : "web-only filter");
        if (rang == 0) {
            // Callee KHÔNG có device-token chuông (web-only, hoặc app cũ) → push
            // external_id phủ mọi sub (web + mobile) → web tab nền/đóng có banner.
            notificationService.sendIncomingCallPush(
                    callee, calleeIsTeacher, caller, req.callId(), req.roomName());
        } else {
            // Mobile đã nhận chuông qua device-token (CallKit). Callee có thể CÒN mở
            // web ở tab nền/đóng → push riêng nhắm CHỈ web (filter platform=web) để
            // web vẫn có banner mà KHÔNG gây 2 lớp chuông trên mobile.
            notificationService.sendIncomingCallWebPush(
                    callee, calleeIsTeacher, caller, req.callId(), req.roomName());
        }

        // 202: đã nhận yêu cầu push; gọi nhỡ/không có device là chuyện bình thường.
        return ResponseEntity.accepted().build();
    }

    // TEACHER + PARENT: huỷ chuông ở máy callee khi caller cúp lúc đang đổ chuông.
    @PreAuthorize("hasAnyRole('TEACHER', 'PARENT')")
    @Operation(summary = "[APP] Tắt chuông CallKit ở máy callee khi caller huỷ trước khi callee nghe")
    @PostMapping("/call-cancel-push")
    public ResponseEntity<Void> callCancelPush(
            @RequestBody CallPushRequest req,
            @AuthenticationPrincipal User user) {

        if (req == null || req.calleeUserId() == null || req.calleeUserId().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        Integer calleeUserId = parseAndAuthorizeCallee(user, req.calleeUserId());
        // Role callee = NGƯỢC caller, suy từ principal (giống callPush) — KHÔNG
        // tin client, và bắt buộc để chọn đúng project FCM (family/teacher).
        boolean callerIsTeacher = user.getRoles() != null && user.getRoles().contains(UserRole.TEACHER);
        callRingPushService.sendCallEnd(calleeUserId.toString(), !callerIsTeacher, req.callId(), displayNameOf(user));
        return ResponseEntity.accepted().build();
    }

    // TEACHER + PARENT: callee từ chối cuộc gọi từ CallKit lúc app killed (chưa có hub).
    @PreAuthorize("hasAnyRole('TEACHER', 'PARENT')")
    @Operation(summary = "[APP] Callee từ chối cuộc gọi 1-1 từ killed-state (không qua hub)")
    @PostMapping("/call-reject")
    public ResponseEntity<Void> callReject(
            @RequestBody CallRejectRequest req,
            @AuthenticationPrincipal User user) {

        if (req == null || req.callId() == null || req.callId().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        // Identity callee = user đang đăng nhập (KHÔNG tin client) → đẩy reject sang
        // HybeLive thay cho callee; HybeLive báo OnCallRejected cho caller.
        hybeLiveClient.rejectCall(subFor(user), req.callId().trim());
        return ResponseEntity.accepted().build();
    }

    // Chỉ TEACHER (host) thông báo lớp đang phát trực tiếp.
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(summary = "[APP] Thông báo phụ huynh của lớp rằng GV đang phát trực tiếp (join 1 chạm)")
    @PostMapping("/live-announce")
    public ResponseEntity<Void> liveAnnounce(
            @RequestBody LiveAnnounceRequest req,
            @AuthenticationPrincipal User user) {

        if (req == null || req.classId() == null
                || req.code() == null || req.code().isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        if (!chatMembershipService.isClassTeacher(user.getId(), req.classId())) {
            throw new ForbiddenException("Teachers may only announce live sessions for their own classes.");
        }
        Integer classPartnerId = chatMembershipService.partnerIdForRoom("class_" + req.classId());
        if (classPartnerId == null) {
            return ResponseEntity.notFound().build();
        }
        quotaValidator.assertFeatureAllowed(PlanFeature.LIVE_SESSIONS, classPartnerId);

        notificationService.sendLiveStartedPush(
                req.classId(), classPartnerId, req.code(), displayNameOf(user));

        return ResponseEntity.accepted().build();
    }

    // ──────────────────── DTOs ────────────────────

    public record CreateSessionRequest(String name, String hostDisplayName) {}

    /** Body app gửi để đánh thức callee. calleeUserId = userId TRẦN (không "moovpark:"). */
    public record CallPushRequest(String calleeUserId, String callId, String roomName) {}

    /** Body app gửi để callee từ chối cuộc gọi từ killed-state (chỉ cần callId). */
    public record CallRejectRequest(String callId) {}

    /** Body GV gửi để thông báo phụ huynh lớp về phiên live. */
    public record LiveAnnounceRequest(Integer classId, Integer partnerId, String code, String sessionName) {}

    public record CreateSessionResponse(
            HybeLiveSession session,
            String hybeLiveBaseUrl,
            String qrUrl,           // URL tuyệt đối ảnh QR (public, dùng cho <img src>)
            String accessToken,     // token ProGuidePass ngắn hạn cho FE
            long tokenExpiresMinutes
    ) {}

    public record TokenResponse(
            String accessToken,
            String hybeLiveBaseUrl,
            long tokenExpiresMinutes
    ) {}

    private Integer parseAndAuthorizeCallee(User caller, String rawCalleeUserId) {
        final Integer calleeUserId;
        try {
            calleeUserId = Integer.valueOf(rawCalleeUserId.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid callee user id.", ex);
        }
        if (!chatMembershipService.canDirectMessage(caller.getId(), calleeUserId)) {
            throw new ForbiddenException("Caller and callee do not share an active school relationship.");
        }
        return calleeUserId;
    }

    private void assertLiveSessionsAllowed(User user) {
        Integer tenantId = teacherRepository.findByUserId(user.getId())
                .map(t -> t.getRootTenantId())
                .orElseGet(() -> parentRepository.findByUserId(user.getId())
                        .map(p -> p.getPartnerId())
                        .orElse(null));
        if (tenantId != null) {
            quotaValidator.assertFeatureAllowed(PlanFeature.LIVE_SESSIONS, tenantId);
        }
    }
}
