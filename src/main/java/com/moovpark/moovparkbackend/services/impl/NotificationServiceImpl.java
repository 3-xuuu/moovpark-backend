package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.SendNotificationRequest;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.NotificationEvent;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.NotificationSummary;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.SendResult;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Notification;
import com.moovpark.moovparkbackend.models.NotificationRead;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.NotificationReadRepository;
import com.moovpark.moovparkbackend.repositories.NotificationRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationReadRepository notificationReadRepository;
    private final RestTemplate restTemplate;
    private final PlanQuotaValidator quotaValidator;
    private final SimpMessagingTemplate messagingTemplate;
    // Audience scope (loc notification theo lop cho phu huynh/giao vien).
    private final ParentRepository parentRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final StudentClassRepository studentClassRepository;
    private final ClassScheduleRepository classScheduleRepository;
    private final ClassRepository classRepository;
    private final PartnerRepository partnerRepository;

    @Value("${onesignal.app-id-family:}")
    private String oneSignalAppId;

    @Value("${onesignal.rest-key-family:}")
    private String oneSignalRestKey;

    // Cặp credential RIÊNG cho app teacher (origin teacher.moovpark.com).
    @Value("${onesignal.app-id-teacher:}")
    private String oneSignalAppIdTeacher;

    @Value("${onesignal.rest-key-teacher:}")
    private String oneSignalRestKeyTeacher;

    // Android notification channel UUID của app FAMILY (334dbfd5). PHẢI là channel
    // CÓ THẬT trong đúng app gửi — channel của app khác (vd df7ac559 của app cũ
    // 608ba0bc) → 400 "Could not find android_channel_id". Để TRỐNG → bỏ field,
    // OneSignal tự dùng default channel (vẫn gửi được, chỉ mất custom sound/importance).
    @Value("${onesignal.android-channel-id-family:}")
    private String oneSignalAndroidChannelId;

    private static final String ONESIGNAL_URL = "https://onesignal.com/api/v1/notifications";

    @Override
    @Transactional
    public SendResult send(SendNotificationRequest request, Integer partnerId, Integer branchId) {
        // Feature gate: Trial không được gửi thông báo (tính năng trả phí).
        // partnerId ở đây = rootTenantId → validator tự resolve root, an toàn.
        quotaValidator.assertFeatureAllowed(PlanFeature.NOTIFICATIONS, partnerId);

        final String type = "teacher".equalsIgnoreCase(request.type()) ? "teacher" : "parent";
        final String url = request.url() != null ? request.url() : "";

        // 1. Persist to DB. partnerId = root (audience/topic key); branchId = zone
        //    gửi (null nếu root) — chỉ phục vụ cô lập list quản trị, KHÔNG ảnh
        //    hưởng push (push vẫn nhắm theo classId/tag root).
        Notification notif = Notification.builder()
                .partnerId(partnerId)
                .branchId(branchId)
                .title(request.title())
                .message(request.message())
                .url(request.url())
                .type(type)
                .courseId(request.courseId())
                .classId(request.classId())
                .build();
        notificationRepository.save(notif);

        // 2. Side-effect (STOMP broadcast + OneSignal push) chạy SAU KHI commit.
        //
        // WHY afterCommit (không gọi inline trong transaction):
        //   (a) Hết race badge: client nhận STOMP event rồi refetch
        //       /unread-count NGAY. Nếu broadcast trong transaction, query đếm
        //       chạy TRƯỚC khi row notification commit → đếm ra số CŨ (vd. 3 thay
        //       vì 4); user phải bấm chuông lúc sau (đã commit) mới thấy đúng.
        //   (b) Không giữ DB connection mở suốt cú HTTP đồng bộ tới OneSignal
        //       (chậm) → tránh cạn connection pool dưới tải.
        runAfterCommit(() -> {
            broadcastInApp(notif, type, partnerId);
            pushToOneSignal(request.title(), request.message(), url, type, partnerId,
                    request.courseId(), request.classId());
        });

        return new SendResult(true, url);
    }

    /**
     * Chạy {@code action} sau khi transaction hiện tại commit thành công. Nếu
     * không có transaction đang active (vd. caller gọi ngoài @Transactional),
     * chạy ngay để không nuốt mất side-effect.
     */
    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    /**
     * Broadcast notification vừa tạo tới topic STOMP của tenant.
     *
     * <p><b>WHY topic = {@code /topic/notifications/{rootTenantId}/{type}}:</b>
     * khớp đúng read-model — list/unread-count đều scope theo (rootTenantId, type).
     * Teacher của Complex subscribe {@code .../{root}/teacher}, parent subscribe
     * {@code .../{root}/parent}. {@code partnerId} truyền vào đây đã là rootTenantId
     * (controller resolve trước khi gọi {@code send}).</p>
     *
     * <p><b>WHY tách method + swallow exception:</b> giống OneSignal — lỗi
     * broadcast (broker chưa sẵn sàng, không có subscriber) KHÔNG được rollback
     * việc save DB. Persistence là source-of-truth; realtime chỉ là lớp tiện ích.</p>
     *
     * <p><b>Lưu ý bảo mật (MVP):</b> {@code SimpleBroker} không authorize theo
     * destination → về lý thuyết client có thể subscribe topic tenant khác nếu
     * đoán được rootTenantId. Payload chỉ chứa nội dung vốn đã broadcast cho cả
     * group, nên rủi ro thấp và đồng nhất với chat hiện tại. Siết bằng
     * {@code ChannelInterceptor} kiểm tra quyền là việc của giai đoạn sau.</p>
     */
    private void broadcastInApp(Notification notif, String type, Integer rootTenantId) {
        try {
            NotificationEvent event = new NotificationEvent(
                    notif.getId(), notif.getTitle(), notif.getMessage(),
                    notif.getUrl(), type, notif.getCreatedAt());
            messagingTemplate.convertAndSend(
                    "/topic/notifications/" + rootTenantId + "/" + type, event);
        } catch (Exception ex) {
            log.error("STOMP notification broadcast failed for rootTenantId={}: {}",
                    rootTenantId, ex.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationSummary> getNotifications(Integer partnerId, String type) {
        return getNotifications(partnerId, type, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationSummary> getNotifications(Integer partnerId, String type, Integer userId) {
        List<Notification> notifications = (type != null && !type.isBlank())
                ? notificationRepository.findByPartnerIdAndTypeOrderByCreatedAtDesc(partnerId, type)
                : notificationRepository.findByPartnerIdOrderByCreatedAtDesc(partnerId);

        // Audience scope: phu huynh/giao vien CHI thay broadcast (classId null)
        // HOAC notif target dung lop cua ho. Admin/staff (scope null) thay tat ca.
        // Loc in-memory vi list per-tenant nho + da load san cho read-set ben duoi.
        Set<Integer> scopeClassIds = resolveAudienceClassIds(userId);
        if (scopeClassIds != null) {
            notifications = notifications.stream()
                    .filter(n -> n.getClassId() == null || scopeClassIds.contains(n.getClassId()))
                    .toList();
        }

        // WHY load read-set 1 phát (KHÔNG query per-row): N+1 sẽ kill latency
        //   khi user mở sheet có 50+ notifications. Lấy hết notificationId →
        //   query 1 lần để biết id nào đã read, build Set<Integer> để O(1) check.
        Set<Integer> readIds;
        if (userId != null && !notifications.isEmpty()) {
            List<Integer> ids = notifications.stream().map(Notification::getId).toList();
            readIds = new HashSet<>(notificationReadRepository.findReadIdsByUser(userId, ids));
        } else {
            readIds = Set.of();
        }

        return notifications.stream()
                .map(n -> toSummary(n, readIds.contains(n.getId())))
                .toList();
    }

    /**
     * Tap classId ma caller duoc phep thay notification target theo lop.
     *
     * <p><b>Tra ve:</b> {@code null} = caller la admin/staff → KHONG loc, xem tat
     * ca. {@code Set} (co the rong) = caller la phu huynh/giao vien → chi thay
     * notif broadcast (classId null) hoac trung lop trong set.</p>
     *
     * <p><b>WHY resolve theo identity (khong theo role/type param):</b> parent goi
     * → loc theo lop CON dang hoc; teacher goi → loc theo lop GV day; con lai
     * (Partner/CENTER/COMPLEX/staff) khong co record parent/teacher → null → xem
     * het. Mot ham dung cho moi caller, khong can biet role.</p>
     *
     * <p><b>WHY teacher gom 2 nguon:</b> ClassEntity.teacherId (homeroom) +
     * ClassSchedule.teacherId (buoi day o lop khac). GV co the day ke lop ma minh
     * khong phai chu nhiem → phai gom ca hai moi du.</p>
     */
    private Set<Integer> resolveAudienceClassIds(Integer userId) {
        if (userId == null) return null;

        var parent = parentRepository.findByUserId(userId);
        if (parent.isPresent()) {
            List<Integer> studentIds = studentRepository.findByParentId(parent.get().getId())
                    .stream().map(Student::getId).toList();
            if (studentIds.isEmpty()) return Set.of();
            return new HashSet<>(studentClassRepository.findActiveClassIdsByStudentIdIn(studentIds));
        }

        var teacher = teacherRepository.findByUserId(userId);
        if (teacher.isPresent()) {
            Integer teacherId = teacher.get().getId();
            Set<Integer> classIds = new HashSet<>(
                    classRepository.findByTeacherId(teacherId).stream().map(ClassEntity::getId).toList());
            classIds.addAll(classScheduleRepository.findDistinctClassIdsByTeacherId(teacherId));
            return classIds;
        }

        return null; // admin/staff → xem tat ca
    }

    @Override
    @Transactional(readOnly = true)
    public Page<NotificationSummary> pageNotifications(Integer partnerId, Integer branchId, String type, String search, Pageable pageable) {
        String normalizedType = (type == null) ? "" : type.trim();
        String normalizedSearch = (search == null) ? "" : search.trim();
        // Admin paginated endpoint không quan tâm read state per-user → isRead=false.
        // branchId != null = caller zone → CHỈ notif của zone (branch_id = zone);
        // null = root → thấy hết (gồm cả zone con gửi). [P7]
        Page<Notification> page = (branchId != null)
                ? notificationRepository.pageByPartnerAndBranch(partnerId, branchId, normalizedType, normalizedSearch, pageable)
                : notificationRepository.pageByPartner(partnerId, normalizedType, normalizedSearch, pageable);
        return page.map(n -> toSummary(n, false));
    }

    @Override
    @Transactional(readOnly = true)
    public long countUnread(Integer partnerId, Integer userId, String type) {
        // Empty string = no type filter — convention match với JPQL query.
        String normalizedType = (type == null) ? "" : type.trim();

        // Badge phai dem CUNG tap notif ma list hien (sau audience filter), neu
        // khong badge se lech (dem ca notif lop khac ma user khong thay).
        Set<Integer> scopeClassIds = resolveAudienceClassIds(userId);
        if (scopeClassIds == null) {
            return notificationReadRepository.countUnread(partnerId, userId, normalizedType);
        }
        // Sentinel [-1] khi rong → tranh JPQL `IN ()`; broadcast (classId null) van dem.
        List<Integer> classIds = scopeClassIds.isEmpty()
                ? List.of(-1)
                : new ArrayList<>(scopeClassIds);
        return notificationReadRepository.countUnreadScoped(partnerId, userId, normalizedType, classIds);
    }

    @Override
    @Transactional
    public void markAsRead(Integer notificationId, Integer userId) {
        NotificationRead.PK pk = new NotificationRead.PK(notificationId, userId);
        // existsById tránh INSERT + unique violation exception khi user click
        // notification đã đọc (vd. race condition giữa 2 tab). Cheap với
        // composite PK index.
        if (notificationReadRepository.existsById(pk)) return;
        notificationReadRepository.save(NotificationRead.builder()
                .notificationId(notificationId)
                .userId(userId)
                .readAt(LocalDateTime.now())
                .build());
    }

    @Override
    @Transactional
    public int markAllAsRead(Integer partnerId, Integer userId, String type) {
        String normalizedType = (type == null) ? "" : type.trim();
        return notificationReadRepository.markAllAsRead(partnerId, userId, normalizedType);
    }

    private NotificationSummary toSummary(Notification n, boolean isRead) {
        return new NotificationSummary(
                n.getId(), n.getTitle(), n.getMessage(),
                n.getUrl(), n.getType(),
                n.getCourseId(),
                n.getCourse() != null ? n.getCourse().getTitle() : null,
                n.getClassId(),
                n.getClassEntity() != null ? n.getClassEntity().getClassName() : null,
                n.getCreatedAt(),
                isRead);
    }

    // ──────────────────── Call push (HybeLive 1-1) ────────────────────
    @Override
    public void sendIncomingCallPush(String calleeUserId, boolean calleeIsTeacher,
                                     String callerName, String callId, String roomName) {
        // Directed theo external_id → phủ MỌI thiết bị của user (web + mobile cùng app).
        sendCallPush(calleeIsTeacher, callerName, callId, roomName, p -> {
            p.put("include_external_user_ids", java.util.List.of(calleeUserId));
            p.put("channel_for_external_user_ids", "push");
        });
    }

    @Override
    public void sendIncomingCallWebPush(String calleeUserId, boolean calleeIsTeacher,
                                        String callerName, String callId, String roomName) {
        // CHỈ web sub của callee: filter tag platform='web' AND uid=calleeUserId
        // (mobile đi đường device-token CallKit riêng → tránh 2 lớp chuông).
        sendCallPush(calleeIsTeacher, callerName, callId, roomName, p -> p.put("filters", java.util.List.of(
                Map.of("field", "tag", "key", "uid", "relation", "=", "value", calleeUserId),
                Map.of("operator", "AND"),
                Map.of("field", "tag", "key", "platform", "relation", "=", "value", "web"))));
    }

    /** Dựng payload call-push chung; [applyTargeting] quyết định nhắm ai (external_id vs filter web). */
    private void sendCallPush(boolean calleeIsTeacher, String callerName, String callId,
                              String roomName, java.util.function.Consumer<Map<String, Object>> applyTargeting) {
        // Route đúng OneSignal app nơi device callee đăng ký external_id.
        // Teacher devices ở app-id-teacher (ed90e53f); Parent ở app-id (608ba0bc).
        String appId = calleeIsTeacher ? oneSignalAppIdTeacher : oneSignalAppId;
        String restKey = calleeIsTeacher ? oneSignalRestKeyTeacher : oneSignalRestKey;
        if (appId == null || appId.isBlank() || restKey == null || restKey.isBlank()) {
            log.warn("Call-push: thiếu OneSignal credential (calleeIsTeacher={}) → bỏ qua", calleeIsTeacher);
            return;
        }

        try {
            String caller = (callerName == null || callerName.isBlank()) ? "MoovPark" : callerName;

            Map<String, Object> payload = new HashMap<>();
            payload.put("app_id", appId);
            // i18n: OneSignal tự chọn ngôn ngữ theo locale thiết bị, fallback "en".
            // KHÔNG biết trước ngôn ngữ callee nên gửi đủ 6 thứ tiếng app hỗ trợ.
            payload.put("headings", Map.of(
                    "en", "Incoming call",
                    "vi", "Cuộc gọi đến",
                    "th", "สายเรียกเข้า",
                    "id", "Panggilan masuk",
                    "ms", "Panggilan masuk",
                    "zh", "来电",
                    "zh-Hans", "来电",
                    "zh-Hant", "來電"));
            payload.put("contents", Map.of(
                    "en", caller + " is calling you",
                    "vi", caller + " đang gọi cho bạn",
                    "th", caller + " กำลังโทรหาคุณ",
                    "id", caller + " sedang menelepon Anda",
                    "ms", caller + " sedang memanggil anda",
                    "zh", caller + " 正在呼叫你",
                    "zh-Hans", caller + " 正在呼叫你",
                    "zh-Hant", caller + " 正在呼叫你"));
            applyTargeting.accept(payload);

            // data → app nhận diện & route sang màn cuộc gọi (CallProvider/CallHost).
            Map<String, Object> data = new HashMap<>();
            data.put("type", "incoming_call");
            data.put("callId", callId);
            data.put("roomName", roomName);
            data.put("callerName", caller);
            payload.put("data", data);

            // Ưu tiên cao + đánh thức + TTL ngắn (quá ~1 phút coi như gọi nhỡ).
            payload.put("priority", 10);
            payload.put("content_available", true);
            payload.put("ios_sound", "default");
            payload.put("ttl", 60);

            HttpHeaders headers = new HttpHeaders();
            // Key API mới của OneSignal (os_v2_app_...) dùng scheme "Key"; "Basic"
            // chỉ cho Legacy REST key. Sai scheme → 401.
            headers.set("Authorization", "Key " + restKey);
            headers.set("Content-Type", "application/json");

            var res = restTemplate.postForEntity(
                    ONESIGNAL_URL, new HttpEntity<>(payload, headers), String.class);
            // OneSignal trả 200 KỂ CẢ khi không ai nhận → body chứa {id, recipients,
            // errors}. recipients=0 / có "errors" = sai external_id/tag/chưa subscribe.
            // Log body để chẩn đoán "không nhận thông báo".
            if (!res.getStatusCode().is2xxSuccessful()) {
                log.warn("Call-push non-2xx (calleeIsTeacher={}): {} | {}",
                        calleeIsTeacher, res.getStatusCode(), res.getBody());
            } else {
                log.info("Call-push OK (calleeIsTeacher={}) resp={}", calleeIsTeacher, res.getBody());
            }
        } catch (Exception ex) {
            // Gọi nhỡ không được làm sập luồng caller — chỉ log.
            log.error("Call-push failed: {}", ex.getMessage());
        }
    }

    @Override
    public void sendLiveStartedPush(Integer classId, Integer partnerId, String code, String hostName) {
        if (classId == null || partnerId == null) return;

        String host = (hostName == null || hostName.isBlank()) ? "MoovPark" : hostName;

        // (A) Notification IN-APP (chuông + STOMP realtime) — LUÔN chạy, độc lập
        // OneSignal. WHY: push OS hay KHÔNG tới (web off-domain, mobile chưa
        // subscribe, thiếu credential) → in-app là đường ĐẢM BẢO phụ huynh thấy
        // "lớp đang live" + đếm vào badge chuông.
        persistLiveStartedInApp(classId, partnerId, code, host);

        // (B) OneSignal push (đánh thức app đóng / native) — best-effort.
        // Phụ huynh đều ở OneSignal app family (app-id / 608ba0bc).
        if (oneSignalAppId == null || oneSignalAppId.isBlank()
                || oneSignalRestKey == null || oneSignalRestKey.isBlank()) {
            log.warn("Live-push: thiếu OneSignal family credential → chỉ gửi in-app");
            return;
        }

        List<String> externalIds = resolveParentExternalIds(classId, partnerId);
        if (externalIds.isEmpty()) {
            log.warn("Live-push: không resolve được phụ huynh cho classId={} → bỏ OneSignal", classId);
            return;
        }

        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("app_id", oneSignalAppId);
            // i18n: gửi đủ 6 thứ tiếng; OneSignal chọn theo locale phụ huynh, fallback "en".
            payload.put("headings", Map.of(
                    "en", "Class is live",
                    "vi", "Lớp đang phát trực tiếp",
                    "th", "ชั้นเรียนกำลังถ่ายทอดสด",
                    "id", "Kelas sedang siaran langsung",
                    "ms", "Kelas sedang siaran langsung",
                    "zh", "课堂正在直播",
                    "zh-Hans", "课堂正在直播",
                    "zh-Hant", "課堂正在直播"));
            // Đính kèm mã phòng vào nội dung để phụ huynh có thể nhập tay nếu deep-link
            //   không mở được (web off-domain / app chưa cài). Vẫn giữ "Tap to watch".
            payload.put("contents", Map.of(
                    "en", host + " is live now. Tap to watch. Room code: " + code,
                    "vi", host + " đang phát trực tiếp. Nhấn để xem. Mã phòng: " + code,
                    "th", host + " กำลังถ่ายทอดสด แตะเพื่อรับชม รหัสห้อง: " + code,
                    "id", host + " sedang siaran langsung. Ketuk untuk menonton. Kode ruang: " + code,
                    "ms", host + " sedang siaran langsung. Ketuk untuk menonton. Kod bilik: " + code,
                    "zh", host + " 正在直播，点按观看。房间号：" + code,
                    "zh-Hans", host + " 正在直播，点按观看。房间号：" + code,
                    "zh-Hant", host + " 正在直播，點按觀看。房間號：" + code));
            payload.put("include_external_user_ids", externalIds);
            payload.put("channel_for_external_user_ids", "push");

            Map<String, Object> data = new HashMap<>();
            data.put("type", "live_started");
            data.put("code", code);
            data.put("hostName", host);
            payload.put("data", data);
            payload.put("priority", 10);

            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Key " + oneSignalRestKey);
            headers.set("Content-Type", "application/json");

            var res = restTemplate.postForEntity(
                    ONESIGNAL_URL, new HttpEntity<>(payload, headers), String.class);
            if (!res.getStatusCode().is2xxSuccessful()) {
                log.warn("Live-push non-2xx (classId={}): {}", classId, res.getStatusCode());
            }
        } catch (Exception ex) {
            log.error("Live-push failed (classId={}): {}", classId, ex.getMessage());
        }
    }

    /**
     * Lưu notification "lớp đang live" vào DB + broadcast STOMP cho phụ huynh.
     *
     * <p>partnerId của notification PHẢI là rootTenantId (khoá topic + read-model
     * scope theo root). classId = lớp → audience filter cho đúng phụ huynh lớp đó.
     * Ngôn ngữ text lấy theo {@code Partner.sourceLang} của root (không hardcode 1
     * thứ tiếng). Nuốt exception: in-app lỗi KHÔNG chặn OneSignal.</p>
     */
    private void persistLiveStartedInApp(Integer classId, Integer partnerId, String code, String host) {
        try {
            List<Integer> studentIds = studentClassRepository.findByClassId(classId)
                    .stream().map(sc -> sc.getStudentId()).distinct().toList();
            if (studentIds.isEmpty()) return;

            Integer rootTenantId = studentRepository.findAllById(studentIds).stream()
                    .map(Student::getRootTenantId).filter(rt -> rt != null)
                    .findFirst().orElseGet(() ->
                            // Fallback: leo lên root qua partner hierarchy (zone → complex).
                            // Tránh dùng sourceLang của zone (default "vi") khi root là "en".
                            partnerRepository.findById(partnerId)
                                    .map(p -> p.resolveTenantRootId())
                                    .orElse(partnerId));

            String lang = partnerRepository.findById(rootTenantId)
                    .map(p -> p.getSourceLang())
                    .filter(s -> s != null && !s.isBlank())
                    .orElse("vi");

            Notification notif = Notification.builder()
                    .partnerId(rootTenantId)
                    .branchId(null)
                    .title(liveStartedTitle(lang))
                    .message(liveStartedMessage(lang, host, code))
                    .url("?code=" + code)
                    .type("parent")
                    .classId(classId)
                    .build();
            notificationRepository.save(notif);
            broadcastInApp(notif, "parent", rootTenantId);
        } catch (Exception ex) {
            log.error("Live in-app notification failed (classId={}): {}", classId, ex.getMessage());
        }
    }

    private static String liveStartedTitle(String lang) {
        return switch (lang) {
            case "en" -> "Class is live";
            case "th" -> "ชั้นเรียนกำลังถ่ายทอดสด";
            case "id", "ms" -> "Kelas sedang siaran langsung";
            case "zh" -> "课堂正在直播";
            default -> "Lớp đang phát trực tiếp";
        };
    }

    private static String liveStartedMessage(String lang, String host, String code) {
        return switch (lang) {
            case "en" -> host + " is live now. Tap to watch. Room code: " + code;
            case "th" -> host + " กำลังถ่ายทอดสด แตะเพื่อรับชม รหัสห้อง: " + code;
            case "id" -> host + " sedang siaran langsung. Ketuk untuk menonton. Kode ruang: " + code;
            case "ms" -> host + " sedang siaran langsung. Ketuk untuk menonton. Kod bilik: " + code;
            case "zh" -> host + " 正在直播，点按观看。房间号：" + code;
            default -> host + " đang phát trực tiếp. Nhấn để xem. Mã phòng: " + code;
        };
    }

    // ──────────────────── OneSignal Integration ────────────────────

    /**
     * WHY: Tách riêng OneSignal call để send() đọc như story.
     * Nếu push fail, vẫn log error nhưng KHÔNG rollback DB persistence.
     */
    private void pushToOneSignal(String title, String message, String url,
                                  String type, Integer partnerId,
                                  Integer courseId, Integer classId) {
        // Fan-out theo nền tảng: subscriber của 1 "type" có thể nằm ở NHIỀU
        // OneSignal app (mỗi app = 1 cặp app_id/rest_key RIÊNG).
        //   - parent : family native + family web đều ở app 608ba0bc.
        //   - teacher: NATIVE (Flutter) ở app 608ba0bc, WEB ở app teacher riêng
        //              → phải gửi CẢ HAI, nếu không teacher native MẤT thông báo.
        // nativeFields=true CHỈ cho app có channel df7ac559 (608ba0bc). Gửi
        // android_channel_id sang app teacher (web-only) sẽ 400 "Could not find
        // android_channel_id".
        List<PushTarget> targets = new ArrayList<>();
        targets.add(new PushTarget(oneSignalAppId, oneSignalRestKey, true)); // family + teacher native
        if ("teacher".equalsIgnoreCase(type)) {
            targets.add(new PushTarget(oneSignalAppIdTeacher, oneSignalRestKeyTeacher, false)); // teacher web
        }

        for (PushTarget target : targets) {
            if (target.appId() == null || target.appId().isBlank()
                    || target.restKey() == null || target.restKey().isBlank()) {
                log.warn("OneSignal config thiếu (appId/restKey trống) cho type={} → bỏ qua 1 target", type);
                continue;
            }
            dispatchPush(target, title, message, url, type, partnerId, courseId, classId);
        }
    }

    /**
     * Gửi 1 push tới 1 OneSignal app cụ thể. WHY nuốt exception ở từng target:
     * lỗi 1 app (vd. teacher web 400) KHÔNG được chặn target còn lại (teacher
     * native) và KHÔNG rollback DB persistence.
     */
    private void dispatchPush(PushTarget target, String title, String message, String url,
                              String type, Integer partnerId, Integer courseId, Integer classId) {
        try {
            // Base payload (chung cho mọi cách nhắm audience).
            Map<String, Object> base = new HashMap<>();
            base.put("app_id", target.appId());
            base.put("headings", Map.of("en", title));
            base.put("contents", Map.of("en", message));
            base.put("data", Map.of("url", url));
            // Native-only fields: chỉ app có app Flutter native.
            if (target.nativeFields()) {
                // android_channel_id chỉ gửi khi cấu hình đúng UUID channel của app
                // family. Trống → bỏ field, tránh 400 "Could not find android_channel_id".
                if (oneSignalAndroidChannelId != null && !oneSignalAndroidChannelId.isBlank()) {
                    base.put("android_channel_id", oneSignalAndroidChannelId);
                }
                base.put("ios_sound", "default");
                base.put("content_available", true);
            }

            // WHY ưu tiên include_external_user_ids hơn tag filter:
            // Device tag (role/partnerId) trên WEB (OneSignal v16) hay rớt/conflict
            // 409 → filter theo tag match 0 thiết bị → user web KHÔNG nhận. external_id
            // = userId đăng ký qua OneSignal.login() (push.ts/screen_loading.dart) thì
            // đáng tin. Nên nhắm trực tiếp theo userId resolve từ DB:
            //   - có class            → user của lớp đó
            //   - không class+không course → TOÀN BỘ teacher/parent của tenant
            //   - còn lại (course-scope)   → tag filter (giữ nguyên)
            boolean useExternal = false;
            List<String> externalIds = List.of();
            if ("teacher".equalsIgnoreCase(type) || "parent".equalsIgnoreCase(type)) {
                if (classId != null) {
                    useExternal = true;
                    externalIds = "teacher".equalsIgnoreCase(type)
                            ? resolveTeacherExternalIds(classId)
                            : resolveParentExternalIds(classId, partnerId);
                } else if (courseId == null && partnerId != null) {
                    useExternal = true;
                    externalIds = "teacher".equalsIgnoreCase(type)
                            ? resolveTeacherExternalIdsByPartner(partnerId)
                            : resolveParentExternalIdsByPartner(partnerId);
                }
            }

            if (useExternal && !externalIds.isEmpty()) {
                // Chunk 2000/req: OneSignal giới hạn ~2000 external_id mỗi request,
                // tenant lớn (nhiều phụ huynh) vượt sẽ 400 → mất push cả lô.
                final int MAX = 2000;
                for (int i = 0; i < externalIds.size(); i += MAX) {
                    List<String> chunk = externalIds.subList(i, Math.min(i + MAX, externalIds.size()));
                    Map<String, Object> payload = new HashMap<>(base);
                    payload.put("include_external_user_ids", chunk);
                    payload.put("channel_for_external_user_ids", "push");
                    postOneSignal(target, payload, type);
                }
            } else {
                if (useExternal) {
                    log.warn("No userIds resolved (type={}, classId={}, partnerId={}) → fallback tag filter",
                            type, classId, partnerId);
                }
                // classId đã đi đường external → fallback KHÔNG kèm classId (tag
                // classId không tồn tại trên thiết bị, sẽ match rỗng).
                base.put("filters", buildFilters(type, partnerId, courseId, useExternal ? null : classId));
                postOneSignal(target, base, type);
            }
        } catch (Exception ex) {
            log.error("OneSignal push failed (appId={}, type={}): {}",
                    target.appId(), type, ex.getMessage());
        }
    }

    @Override
    public void pushChatMessage(String senderName, String preview, String room,
                                List<Integer> recipientUserIds) {
        if (recipientUserIds == null || recipientUserIds.isEmpty()) return;
        List<String> externalIds = recipientUserIds.stream()
                .filter(java.util.Objects::nonNull)
                .map(String::valueOf)
                .distinct()
                .toList();
        if (externalIds.isEmpty()) return;

        String title = (senderName == null || senderName.isBlank()) ? "Tin nhắn mới" : senderName;
        String body = preview == null ? "" : preview;

        // Recipient chat có thể là teacher (native + web) hoặc parent (native + web
        // cùng app family). Gửi CẢ 2 app; external_id không khớp trong 1 app → no-op
        // (userId global, không đụng namespace) nên an toàn.
        List<PushTarget> targets = new ArrayList<>();
        targets.add(new PushTarget(oneSignalAppId, oneSignalRestKey, true));        // family + teacher native
        targets.add(new PushTarget(oneSignalAppIdTeacher, oneSignalRestKeyTeacher, false)); // teacher web

        for (PushTarget target : targets) {
            if (target.appId() == null || target.appId().isBlank()
                    || target.restKey() == null || target.restKey().isBlank()) {
                continue;
            }
            try {
                Map<String, Object> base = new HashMap<>();
                base.put("app_id", target.appId());
                base.put("headings", Map.of("en", title));
                base.put("contents", Map.of("en", body));
                // data.type='chat' + room → client suppress banner khi đang xem đúng
                // room (foregroundWillDisplay) và route khi user chạm.
                base.put("data", Map.of("url", "/chat", "type", "chat", "room", room == null ? "" : room));
                if (target.nativeFields()) {
                    if (oneSignalAndroidChannelId != null && !oneSignalAndroidChannelId.isBlank()) {
                        base.put("android_channel_id", oneSignalAndroidChannelId);
                    }
                    base.put("ios_sound", "default");
                    base.put("content_available", true);
                }
                final int MAX = 2000;
                for (int i = 0; i < externalIds.size(); i += MAX) {
                    List<String> chunk = externalIds.subList(i, Math.min(i + MAX, externalIds.size()));
                    Map<String, Object> payload = new HashMap<>(base);
                    payload.put("include_external_user_ids", chunk);
                    payload.put("channel_for_external_user_ids", "push");
                    postOneSignal(target, payload, "chat");
                }
            } catch (Exception ex) {
                log.error("OneSignal chat push failed (appId={}): {}", target.appId(), ex.getMessage());
            }
        }
    }

    // ──────────────────── Class meeting (lịch họp lớp) ────────────────────

    @Override
    public void sendMeetingNotification(Integer classId, Integer partnerId, String meetingTitle,
                                        LocalDateTime meetingAt, String hostName, boolean isReminder) {
        if (classId == null) return;
        String title = meetingTitle == null ? "" : meetingTitle.strip();

        // (A) In-app bell + STOMP — đường đảm bảo (độc lập OneSignal).
        Integer rootTenantId = persistMeetingInApp(classId, partnerId, title, meetingAt, isReminder);

        // (B) OneSignal push tới phụ huynh lớp — best-effort.
        if (oneSignalAppId == null || oneSignalAppId.isBlank()
                || oneSignalRestKey == null || oneSignalRestKey.isBlank()) return;
        Integer scopeTenant = rootTenantId != null ? rootTenantId : partnerId;
        List<String> externalIds = resolveParentExternalIds(classId, scopeTenant);
        if (externalIds.isEmpty()) return;
        try {
            String when = formatMeetingWhen(meetingAt);
            Map<String, Object> payload = new HashMap<>();
            payload.put("app_id", oneSignalAppId);
            payload.put("headings", meetingHeadings(isReminder));
            payload.put("contents", meetingContents(title, when));
            payload.put("include_external_user_ids", externalIds);
            payload.put("channel_for_external_user_ids", "push");
            Map<String, Object> data = new HashMap<>();
            data.put("type", "class_meeting");
            data.put("classId", classId);
            data.put("url", "/chat");
            payload.put("data", data);
            payload.put("priority", 10);

            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Key " + oneSignalRestKey);
            headers.set("Content-Type", "application/json");
            var res = restTemplate.postForEntity(
                    ONESIGNAL_URL, new HttpEntity<>(payload, headers), String.class);
            if (!res.getStatusCode().is2xxSuccessful()) {
                log.warn("Meeting-push non-2xx (classId={}): {}", classId, res.getStatusCode());
            }
        } catch (Exception ex) {
            log.error("Meeting-push failed (classId={}): {}", classId, ex.getMessage());
        }
    }

    /**
     * Persist notification lịch họp vào DB (bell) + broadcast STOMP cho phụ huynh
     * lớp. Mirror {@link #persistLiveStartedInApp}: partnerId của notif = rootTenantId,
     * classId = lớp (audience filter), text theo {@code Partner.sourceLang} root.
     * Trả rootTenantId để caller push OneSignal đúng scope. Nuốt lỗi.
     */
    private Integer persistMeetingInApp(Integer classId, Integer partnerId, String title,
                                        LocalDateTime meetingAt, boolean isReminder) {
        try {
            List<Integer> studentIds = studentClassRepository.findByClassId(classId)
                    .stream().map(sc -> sc.getStudentId()).distinct().toList();
            Integer rootTenantId = studentIds.isEmpty() ? null : studentRepository.findAllById(studentIds).stream()
                    .map(Student::getRootTenantId).filter(rt -> rt != null).findFirst().orElse(null);
            if (rootTenantId == null) {
                rootTenantId = partnerRepository.findById(partnerId)
                        .map(p -> p.resolveTenantRootId()).orElse(partnerId);
            }
            String lang = partnerRepository.findById(rootTenantId)
                    .map(p -> p.getSourceLang())
                    .filter(s -> s != null && !s.isBlank())
                    .orElse("vi");
            String when = formatMeetingWhen(meetingAt);

            Notification notif = Notification.builder()
                    .partnerId(rootTenantId)
                    .branchId(null)
                    .title(meetingHeading(lang, isReminder))
                    .message(meetingBody(title, when))
                    .url("/chat")
                    .type("parent")
                    .classId(classId)
                    .build();
            notificationRepository.save(notif);
            broadcastInApp(notif, "parent", rootTenantId);
            return rootTenantId;
        } catch (Exception ex) {
            log.error("Meeting in-app notification failed (classId={}): {}", classId, ex.getMessage());
            return null;
        }
    }

    private static String formatMeetingWhen(LocalDateTime t) {
        return t == null ? "" : t.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm dd/MM"));
    }

    /** Body = tiêu đề + giờ (heading đã mang nhãn localized "Lịch họp mới"/"Sắp tới giờ họp"). */
    private static String meetingBody(String title, String when) {
        String t = title == null ? "" : title;
        if (when == null || when.isBlank()) return t;
        return t.isBlank() ? when : t + " · " + when;
    }

    private static String meetingHeading(String lang, boolean reminder) {
        if (reminder) {
            return switch (lang) {
                case "en" -> "Meeting starting soon";
                case "th" -> "ใกล้ถึงเวลาประชุม";
                case "id" -> "Pertemuan akan segera dimulai";
                case "ms" -> "Mesyuarat akan bermula";
                case "zh" -> "会议即将开始";
                default -> "Sắp tới giờ họp";
            };
        }
        return switch (lang) {
            case "en" -> "New meeting";
            case "th" -> "การประชุมใหม่";
            case "id" -> "Pertemuan baru";
            case "ms" -> "Mesyuarat baharu";
            case "zh" -> "新会议";
            default -> "Lịch họp mới";
        };
    }

    /** Headings đa ngữ cho OneSignal (device tự chọn theo locale, fallback "en"). */
    private Map<String, String> meetingHeadings(boolean reminder) {
        Map<String, String> m = new HashMap<>();
        for (String l : List.of("en", "vi", "th", "id", "ms", "zh")) m.put(l, meetingHeading(l, reminder));
        m.put("zh-Hans", meetingHeading("zh", reminder));
        m.put("zh-Hant", meetingHeading("zh", reminder));
        return m;
    }

    /** Contents đa ngữ — body language-neutral (tiêu đề user + giờ). */
    private Map<String, String> meetingContents(String title, String when) {
        String body = meetingBody(title, when);
        Map<String, String> m = new HashMap<>();
        for (String l : List.of("en", "vi", "th", "id", "ms", "zh", "zh-Hans", "zh-Hant")) m.put(l, body);
        return m;
    }

    /** POST 1 payload tới OneSignal. Tách ra để dispatchPush gửi nhiều chunk dùng chung. */
    private void postOneSignal(PushTarget target, Map<String, Object> payload, String type) {
        HttpHeaders headers = new HttpHeaders();
        // Key API mới của OneSignal (os_v2_app_...) dùng scheme "Key"; "Basic"
        // chỉ cho Legacy REST key. Sai scheme → 401.
        headers.set("Authorization", "Key " + target.restKey());
        headers.set("Content-Type", "application/json");

        var response = restTemplate.postForEntity(
                ONESIGNAL_URL, new HttpEntity<>(payload, headers), String.class);
        if (!response.getStatusCode().is2xxSuccessful()) {
            log.warn("OneSignal non-2xx (appId={}, type={}): {}",
                    target.appId(), type, response.getStatusCode());
        }
    }

    /**
     * Một đích gửi OneSignal: app_id + REST key của app đó, và có gắn native
     * field (android_channel_id/ios_sound/content_available) hay không.
     */
    private record PushTarget(String appId, String restKey, boolean nativeFields) {}

    /**
     * Resolve OneSignal external_ids (= Teacher.userId) cho tất cả GV của lớp:
     * homeroom (ClassEntity.teacherId) + GV có buổi dạy (ClassSchedule.teacherId).
     *
     * WHY 2 nguồn: GV chủ nhiệm (homeroom) không nhất thiết có lịch dạy riêng
     * trong ClassSchedule; ngược lại GV dạy thuê không có trường homeroom → phải
     * gộp cả 2 để không bỏ sót ai.
     */
    /**
     * Resolve external_ids (= Teacher.userId) cho TOÀN BỘ teacher của 1 tenant
     * (root). Dùng khi gửi notif teacher KHÔNG chọn class+course (broadcast tenant)
     * — thay tag filter role+partnerId vốn không đáng tin trên web. partnerId LUÔN
     * = rootTenantId; teacher chỉ link 1 root nên findByRootTenantId là đủ.
     */
    private List<String> resolveTeacherExternalIdsByPartner(Integer partnerId) {
        return teacherRepository.findByRootTenantId(partnerId).stream()
                .map(t -> t.getUserId() != null ? String.valueOf(t.getUserId()) : null)
                .filter(id -> id != null)
                .distinct()
                .toList();
    }

    /**
     * Resolve external_ids (= Parent.userId) cho TOÀN BỘ phụ huynh của 1 tenant
     * (root + zone con — findByPartnerId đã gộp). Dùng khi gửi notif parent KHÔNG
     * chọn class+course (broadcast tenant).
     */
    private List<String> resolveParentExternalIdsByPartner(Integer partnerId) {
        return parentRepository.findByPartnerId(partnerId).stream()
                .map(p -> p.getUserId() != null ? String.valueOf(p.getUserId()) : null)
                .filter(id -> id != null)
                .distinct()
                .toList();
    }

    private List<String> resolveTeacherExternalIds(Integer classId) {
        Set<Integer> teacherIds = new HashSet<>();
        classRepository.findById(classId)
                .map(ClassEntity::getTeacherId)
                .ifPresent(teacherIds::add);
        classScheduleRepository.findByClassId(classId).forEach(s -> {
            if (s.getTeacherId() != null) teacherIds.add(s.getTeacherId());
        });
        if (teacherIds.isEmpty()) return List.of();
        return teacherRepository.findAllById(teacherIds).stream()
                .map(t -> t.getUserId() != null ? String.valueOf(t.getUserId()) : null)
                .filter(id -> id != null)
                .distinct()
                .toList();
    }

    /**
     * Resolve OneSignal external_ids (= Parent.userId) cho tất cả PH của học
     * sinh trong lớp: StudentClass → studentId → Student.parentId → Parent.userId.
     *
     * WHY cần partnerId: dùng findParentIdsByStudentIdsAndRootTenantId để scope
     * đúng tenant, tránh leak parent của tenant khác khi có studentId trùng id
     * giữa các schema (PG sequence riêng → về lý thuyết không trùng, nhưng
     * defensive là cần thiết).
     */
    private List<String> resolveParentExternalIds(Integer classId, Integer partnerId) {
        List<Integer> studentIds = studentClassRepository.findByClassId(classId)
                .stream()
                .map(sc -> sc.getStudentId())
                .distinct()
                .toList();
        if (studentIds.isEmpty()) return List.of();
        // Ưu tiên scope theo tenant (defensive). Nếu rỗng → fallback resolve thuần
        // theo studentIds. WHY: live-announce gửi partnerId = class.partnerId, có
        // thể KHÁC student.rootTenantId (lớp thuộc zone/branch) → query có lọc
        // rootTenant trả rỗng khiến phụ huynh KHÔNG nhận push. studentIds đã thuộc
        // đúng 1 class (1 tenant) nên fallback vẫn an toàn.
        List<Integer> parentIds = (partnerId != null)
                ? studentRepository.findParentIdsByStudentIdsAndRootTenantId(studentIds, partnerId)
                : List.of();
        if (parentIds.isEmpty()) {
            parentIds = studentRepository.findParentIdsByStudentIds(studentIds);
        }
        if (parentIds.isEmpty()) return List.of();
        return parentRepository.findAllById(parentIds).stream()
                .map(p -> p.getUserId() != null ? String.valueOf(p.getUserId()) : null)
                .filter(id -> id != null)
                .distinct()
                .toList();
    }

    /**
     * Build OneSignal filter list.
     * Base filters: role + partnerId (always required).
     * Optional filters: courseId, classId — narrow down audience.
     *
     * WHY courseId/classId as OneSignal tags?
     * -> Mobile apps set tags on each user device:
     *    tag "courseId" = enrolled course IDs (comma-separated or per-tag).
     *    tag "classId" = enrolled class IDs.
     *    This lets OneSignal target only users in a specific course/class.
     */
    private List<Map<String, Object>> buildFilters(String role, Integer partnerId,
                                                    Integer courseId, Integer classId) {
        List<Map<String, Object>> filters = new ArrayList<>();

        filters.add(Map.of("field", "tag", "key", "role", "relation", "=", "value", role));
        filters.add(Map.of("operator", "AND"));
        filters.add(Map.of("field", "tag", "key", "partnerId", "relation", "=", "value", partnerId.toString()));

        if (courseId != null) {
            filters.add(Map.of("operator", "AND"));
            filters.add(Map.of("field", "tag", "key", "courseId", "relation", "=", "value", courseId.toString()));
        }

        if (classId != null) {
            filters.add(Map.of("operator", "AND"));
            filters.add(Map.of("field", "tag", "key", "classId", "relation", "=", "value", classId.toString()));
        }

        return filters;
    }
}
