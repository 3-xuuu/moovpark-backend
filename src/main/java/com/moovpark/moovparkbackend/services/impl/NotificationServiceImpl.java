package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.SendNotificationRequest;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.NotificationEvent;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.NotificationSummary;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.SendResult;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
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
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.NotificationScope;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.StaffNotice;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.utils.LanguageResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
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
    private final com.moovpark.moovparkbackend.repositories.TeacherZoneAssignmentRepository teacherZoneAssignmentRepository;
    private final PartnerRepository partnerRepository;
    // Audience "staff": nhân viên của root + chi nhánh, cộng chủ trường.
    private final com.moovpark.moovparkbackend.repositories.StaffRepository staffRepository;
    // NotificationScope (Lô 2b): assertNotificationVisible cần tenantsOfChildren(ctx) cho PARENT.
    private final CallerContextService callerContextService;
    // Ghi thông báo sau commit cần transaction riêng — xem deliverStaffNotice().
    private final org.springframework.transaction.PlatformTransactionManager transactionManager;

    @Value("${onesignal.app-id-family:}")
    private String oneSignalAppId;

    @Value("${onesignal.rest-key-family:}")
    private String oneSignalRestKey;

    // Cặp credential RIÊNG cho app teacher (origin teacher.moovpark.com).
    @Value("${onesignal.app-id-teacher:}")
    private String oneSignalAppIdTeacher;

    @Value("${onesignal.rest-key-teacher:}")
    private String oneSignalRestKeyTeacher;

    // Cặp credential RIÊNG cho app school (origin school.moovpark.com). Web push gắn
    // theo origin, nên không thể dùng lại app teacher.
    @Value("${onesignal.app-id-school:}")
    private String oneSignalAppIdSchool;

    @Value("${onesignal.rest-key-school:}")
    private String oneSignalRestKeySchool;

    // Origin school-web, để dựng URL tuyệt đối cho field `url` của payload. Xem
    // schoolLaunchUrl().
    @Value("${onesignal.school-web-origin:}")
    private String schoolWebOrigin;

    // Android notification channel UUID của app FAMILY (334dbfd5). PHẢI là channel
    // CÓ THẬT trong đúng app gửi — channel của app khác (vd df7ac559 của app cũ
    // 608ba0bc) → 400 "Could not find android_channel_id". Để TRỐNG → bỏ field,
    // OneSignal tự dùng default channel (vẫn gửi được, chỉ mất custom sound/importance).
    @Value("${onesignal.android-channel-id-family:}")
    private String oneSignalAndroidChannelId;

    private static final String ONESIGNAL_URL = "https://onesignal.com/api/v1/notifications";

    /** Audience thứ ba, cạnh "teacher" và "parent". Nhân viên trường (school-web). */
    public static final String STAFF_AUDIENCE = "staff";

    @Override
    @Transactional
    public SendResult send(SendNotificationRequest request, Integer partnerId, Integer branchId) {
        // Feature gate: Trial không được gửi thông báo (tính năng trả phí).
        // partnerId ở đây = rootTenantId → validator tự resolve root, an toàn.
        quotaValidator.assertFeatureAllowed(PlanFeature.NOTIFICATIONS, partnerId);

        final String type = normalizeAudience(request.type());
        final String url = request.url() != null ? request.url() : "";

        // 1. Persist to DB. partnerId = root (audience/topic key); branchId = chi nhánh ĐÍCH
        //    (null = cả chuỗi). Từ P4.9 branchId quyết định cả người nhận: push theo danh
        //    sách người của chi nhánh + lọc in-app theo chi nhánh người xem (NotificationScope).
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
                    request.courseId(), request.classId(), branchId);
        });

        return new SendResult(true, url);
    }

    /**
     * Ba audience hợp lệ: {@code teacher}, {@code parent}, {@code staff}. Bất kỳ giá
     * trị nào khác rơi về {@code parent} — hành vi cũ, giữ nguyên cho client cũ chưa
     * gửi field này.
     *
     * <p>WHY một chỗ duy nhất: chuỗi audience đi vào tên topic STOMP, vào filter của
     * mọi query đếm/đọc, và vào lựa chọn app OneSignal. Ba nơi tự chuẩn hoá riêng là
     * ba cơ hội lệch nhau.</p>
     */
    private static String normalizeAudience(String raw) {
        if ("teacher".equalsIgnoreCase(raw)) return "teacher";
        if (STAFF_AUDIENCE.equalsIgnoreCase(raw)) return STAFF_AUDIENCE;
        return "parent";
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
                    // afterCommit chạy khi connection của transaction gốc CHƯA được trả về
                    // pool (Spring chỉ release sau afterCompletion). Chạy action ngay tại đây
                    // thì các action cần transaction mới (REQUIRES_NEW) giữ 2 connection cùng
                    // lúc trên 1 request -> N request song song cạn pool Hikari. Đẩy sang
                    // executor riêng để request thread trả connection trước.
                    dispatchOffRequestThread(action);
                }
            });
        } else {
            action.run();
        }
    }

    // Test profile tắt (app.notifications.after-commit-async=false) để assert đọc được thông báo ngay sau request.
    @Value("${app.notifications.after-commit-async:true}")
    private boolean afterCommitAsync = true;

    private void dispatchOffRequestThread(Runnable action) {
        Runnable safe = () -> {
            try {
                action.run();
            } catch (RuntimeException ex) {
                log.error("Notification side-effect sau commit thất bại: {}", ex.getMessage());
            }
        };
        if (!afterCommitAsync) {
            safe.run();
            return;
        }
        try {
            AFTER_COMMIT_EXECUTOR.execute(safe);
        } catch (java.util.concurrent.RejectedExecutionException ex) {
            // Hàng đợi đầy: thà chạy inline (chậm) còn hơn mất thông báo.
            log.warn("After-commit executor đầy, chạy inline");
            safe.run();
        }
    }

    /** Executor nhỏ, có giới hạn, cho side-effect thông báo sau commit (daemon, không chặn shutdown). */
    private static final java.util.concurrent.ThreadPoolExecutor AFTER_COMMIT_EXECUTOR = newAfterCommitExecutor();

    private static java.util.concurrent.ThreadPoolExecutor newAfterCommitExecutor() {
        java.util.concurrent.atomic.AtomicInteger seq = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.ThreadPoolExecutor ex = new java.util.concurrent.ThreadPoolExecutor(
                4, 4, 30, java.util.concurrent.TimeUnit.SECONDS,
                new java.util.concurrent.LinkedBlockingQueue<>(5000),
                r -> {
                    Thread t = new Thread(r, "notif-after-commit-" + seq.incrementAndGet());
                    t.setDaemon(true);
                    return t;
                });
        ex.allowCoreThreadTimeOut(true);
        return ex;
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
        // Thông báo nhắm LỚP hoặc CHI NHÁNH không lên topic tenant: topic đó mọi người của
        //   root cùng nghe, và event mang nguyên tiêu đề + nội dung — phụ huynh lớp khác /
        //   chi nhánh khác sẽ nhận được. Người đúng đối tượng vẫn có push (theo danh sách
        //   người) và thấy trong danh sách (đã lọc theo NotificationScope) ở lần tải kế tiếp.
        if (notif.getRecipientUserId() == null && (notif.getClassId() != null || notif.getBranchId() != null)) {
            return;
        }
        try {
            NotificationEvent event = new NotificationEvent(
                    notif.getId(), notif.getTitle(), notif.getMessage(),
                    notif.getUrl(), type, notif.getCreatedAt());
            // Nhắm đích một người → topic riêng của người đó. Đẩy lên topic tenant rồi
            // trông chờ client tự bỏ qua là gửi nội dung riêng tư cho mọi subscriber:
            // SimpleBroker không authorize theo destination (xem ghi chú bảo mật trên).
            String destination = notif.getRecipientUserId() != null
                    ? "/topic/notifications/user/" + notif.getRecipientUserId()
                    : "/topic/notifications/" + rootTenantId + "/" + type;
            messagingTemplate.convertAndSend(destination, event);
        } catch (Exception ex) {
            log.error("STOMP notification broadcast failed for rootTenantId={}: {}",
                    rootTenantId, ex.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationSummary> getNotifications(CallerContext ctx, Integer rootTenantId, String type, Integer userId) {
        NotificationScope scope = buildScope(ctx, rootTenantId, userId);
        List<Notification> notifications = notificationRepository.findAll(
                scope.spec(type, null), Sort.by(Sort.Direction.DESC, "createdAt"));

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
     * Dựng {@link NotificationScope} MỘT LẦN cho caller — nguồn duy nhất cho "ai thấy
     * thông báo nào", dùng chung bởi danh sách, đếm-chưa-đọc, đánh dấu-đã-đọc (Lô 2b,
     * ROLE-AUDIT #7 #8 #9: trước đây mỗi nơi tự lọc một kiểu, list lỏng hơn mark).
     *
     * <ul>
     *   <li>{@code requiredType}: TEACHER → "teacher", PARENT → "parent" (theo DANH
     *       TÍNH, không theo tham số client — #8). Staff/root → null (xem mọi
     *       audience, tự thu hẹp qua tham số {@code type} nếu muốn).</li>
     *   <li>{@code classIds}: TEACHER (lớp GV dạy, gồm chủ nhiệm + lịch dạy chéo lớp)
     *       và PARENT (lớp của các con) → giới hạn; staff/root → null (không giới
     *       hạn).</li>
     *   <li>{@code branchId}: {@code ctx.branchId()} — chi nhánh chỉ thấy thông báo
     *       CHÍNH chi nhánh gửi (#9); root thấy cả cây (null).</li>
     * </ul>
     */
    private NotificationScope buildScope(CallerContext ctx, Integer rootTenantId, Integer userId) {
        String requiredType = ctx.isTeacher() ? "teacher" : ctx.isParent() ? "parent" : null;
        Set<Integer> classIds = classIdsFor(ctx);
        return new NotificationScope(rootTenantId, userId, requiredType, classIds, ctx.branchId(),
                audienceBranchIdsFor(ctx, classIds));
    }

    /**
     * Chi nhánh mà TEACHER/PARENT thuộc về — để thấy thông báo "cả chi nhánh" (P4.9).
     * {@code null} = staff/root (không giới hạn, giống {@link #classIdsFor}).
     */
    private Set<Integer> audienceBranchIdsFor(CallerContext ctx, Set<Integer> classIds) {
        if (!ctx.isParent() && !ctx.isTeacher()) return null;
        Set<Integer> branchIds = new HashSet<>();
        if (classIds != null && !classIds.isEmpty()) {
            classRepository.findAllById(classIds).forEach(c -> branchIds.add(c.getPartnerId()));
        }
        if (ctx.isParent() && !ctx.studentIds().isEmpty()) {
            // Chi nhánh nhà của con — con vừa đăng ký, chưa vào lớp nào vẫn nhận tin chi nhánh.
            studentRepository.findAllById(ctx.studentIds()).forEach(st -> {
                if (st.getBranchId() != null) branchIds.add(st.getBranchId());
            });
        }
        if (ctx.isTeacher() && ctx.teacherId() != null) {
            branchIds.addAll(teacherZoneAssignmentRepository.findActiveZoneIds(
                    ctx.teacherId(), com.moovpark.moovparkbackend.models.enums.AssignmentStatus.ACTIVE));
        }
        return branchIds;
    }

    /**
     * Lớp mà caller được phép thấy thông báo nhắm-lớp. {@code null} = không giới hạn
     * (staff/root xem hết); {@code Set} (có thể rỗng) = TEACHER/PARENT, chỉ broadcast
     * (classId null) hoặc trùng lớp trong tập.
     */
    private Set<Integer> classIdsFor(CallerContext ctx) {
        if (ctx.isParent()) {
            List<Integer> studentIds = ctx.studentIds();
            if (studentIds.isEmpty()) return Set.of();
            return new HashSet<>(studentClassRepository.findActiveClassIdsByStudentIdIn(studentIds));
        }
        if (ctx.isTeacher()) {
            Integer teacherId = ctx.teacherId();
            Set<Integer> classIds = new HashSet<>(
                    classRepository.findByTeacherId(teacherId).stream().map(ClassEntity::getId).toList());
            classIds.addAll(classScheduleRepository.findDistinctClassIdsByTeacherId(teacherId));
            return classIds;
        }
        return null; // staff/root → xem het
    }

    @Override
    @Transactional(readOnly = true)
    public Page<NotificationSummary> pageNotifications(CallerContext ctx, Integer rootTenantId, String type, String search, Pageable pageable) {
        // userId=null: danh sách quản trị không cá nhân hoá theo người xem (giữ đúng
        // hành vi cũ của pageByPartner — chỉ broadcast, không hiện notif nhắm-đích-1-người).
        NotificationScope scope = buildScope(ctx, rootTenantId, null);
        String normalizedSearch = (search == null) ? "" : search.trim();
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        // Admin paginated endpoint không quan tâm read state per-user → isRead=false.
        Page<Notification> page = notificationRepository.findAll(scope.spec(type, normalizedSearch), sorted);
        return page.map(n -> toSummary(n, false));
    }

    @Override
    @Transactional(readOnly = true)
    public long countUnread(CallerContext ctx, Integer rootTenantId, Integer userId, String type) {
        NotificationScope scope = buildScope(ctx, rootTenantId, userId);
        List<Integer> ids = notificationRepository.findAll(scope.spec(type, null))
                .stream().map(Notification::getId).toList();
        if (ids.isEmpty()) return 0;
        Set<Integer> readIds = new HashSet<>(notificationReadRepository.findReadIdsByUser(userId, ids));
        return ids.stream().filter(id -> !readIds.contains(id)).count();
    }

    @Override
    @Transactional
    public void markAsRead(CallerContext ctx, Integer notificationId, Integer userId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found: " + notificationId));
        assertNotificationVisible(ctx, notification, userId);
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

    /**
     * ĐÚNG {@link NotificationScope} của danh sách, hỏi qua {@code exists(Specification)}
     * — không giữ logic riêng (Lô 2b): trước đây danh sách và điểm này là hai bộ lọc
     * lệch nhau (ROLE-AUDIT #7 #8 #9); giữ một bản Java song song
     * ({@code NotificationScope.matches}) là đúng cách hai bộ lọc từng lệch nhau lúc
     * đầu, nên bỏ hẳn — quy tắc chỉ còn tồn tại trong {@link NotificationScope#spec}.
     *
     * <p>{@code notifRoot}/root-hợp-lệ KHÔNG phải một phần của quy tắc hiển thị — đó là
     * chọn root nào của CALLER áp cho lượt kiểm này (tenant/TEACHER → {@code ctx.rootId()};
     * PARENT → một trong các root của con, xem {@code CallerContextService.tenantsOfChildren}),
     * cùng cách {@code rootTenantOf} chọn root cho danh sách ở controller.</p>
     */
    private void assertNotificationVisible(CallerContext ctx, Notification notification, Integer userId) {
        Integer notifRoot = notification.getPartnerId();
        boolean rootAllowed = ctx.isParent()
                ? callerContextService.tenantsOfChildren(ctx).contains(notifRoot)
                : notifRoot != null && notifRoot.equals(ctx.rootId());
        if (!rootAllowed) {
            throw new ForbiddenException("Notification is outside your tenant scope.");
        }
        NotificationScope scope = buildScope(ctx, notifRoot, userId);
        if (!notificationRepository.exists(scope.spec(notification.getId()))) {
            throw new ForbiddenException("Notification is outside your audience or class scope.");
        }
    }

    @Override
    @Transactional
    public int markAllAsRead(CallerContext ctx, Integer rootTenantId, Integer userId, String type) {
        NotificationScope scope = buildScope(ctx, rootTenantId, userId);
        List<Integer> ids = notificationRepository.findAll(scope.spec(type, null))
                .stream().map(Notification::getId).toList();
        if (ids.isEmpty()) return 0;
        return notificationReadRepository.markAllAsRead(userId, ids);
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
                    .orElse(LanguageResolver.DEFAULT_LANG);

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
        // Ngôn ngữ lạ/null → tiếng Anh (brand quốc tế), khớp LanguageResolver.DEFAULT_LANG.
        return switch (lang == null ? "" : lang) {
            case "vi" -> "Lớp đang phát trực tiếp";
            case "th" -> "ชั้นเรียนกำลังถ่ายทอดสด";
            case "id", "ms" -> "Kelas sedang siaran langsung";
            case "zh" -> "课堂正在直播";
            case "fr" -> "Le cours est en direct";
            case "es" -> "La clase está en directo";
            default -> "Class is live";
        };
    }

    private static String liveStartedMessage(String lang, String host, String code) {
        return switch (lang == null ? "" : lang) {
            case "vi" -> host + " đang phát trực tiếp. Nhấn để xem. Mã phòng: " + code;
            case "th" -> host + " กำลังถ่ายทอดสด แตะเพื่อรับชม รหัสห้อง: " + code;
            case "id" -> host + " sedang siaran langsung. Ketuk untuk menonton. Kode ruang: " + code;
            case "ms" -> host + " sedang siaran langsung. Ketuk untuk menonton. Kod bilik: " + code;
            case "zh" -> host + " 正在直播，点按观看。房间号：" + code;
            case "fr" -> host + " est en direct. Touchez pour regarder. Code de la salle : " + code;
            case "es" -> host + " está en directo. Toca para verlo. Código de sala: " + code;
            default -> host + " is live now. Tap to watch. Room code: " + code;
        };
    }

    // ──────────────────── OneSignal Integration ────────────────────

    /**
     * WHY: Tách riêng OneSignal call để send() đọc như story.
     * Nếu push fail, vẫn log error nhưng KHÔNG rollback DB persistence.
     */
    private void pushToOneSignal(String title, String message, String url,
                                  String type, Integer partnerId,
                                  Integer courseId, Integer classId, Integer branchId) {
        // staff chỉ tồn tại trên school-web — không có app native, không nằm ở app
        // family. Đường push riêng, nhắm external_id thay vì tag.
        if (STAFF_AUDIENCE.equalsIgnoreCase(type)) {
            if (branchId != null) {
                pushStaffNotice(title, message, url, staffUserIdsOfBranch(branchId));
            } else {
                pushStaffBroadcast(title, message, url, partnerId);
            }
            return;
        }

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
            dispatchPush(target, title, message, url, type, partnerId, courseId, classId, branchId);
        }
    }

    /**
     * Gửi 1 push tới 1 OneSignal app cụ thể. WHY nuốt exception ở từng target:
     * lỗi 1 app (vd. teacher web 400) KHÔNG được chặn target còn lại (teacher
     * native) và KHÔNG rollback DB persistence.
     */
    private void dispatchPush(PushTarget target, String title, String message, String url,
                              String type, Integer partnerId, Integer courseId, Integer classId,
                              Integer branchId) {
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
            //   - không class+không course, có chi nhánh (P4.9) → user của chi nhánh đó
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
                } else if (courseId == null && branchId != null) {
                    useExternal = true;
                    externalIds = "teacher".equalsIgnoreCase(type)
                            ? resolveTeacherExternalIdsByBranch(branchId)
                            : resolveParentExternalIdsByBranch(branchId);
                } else if (courseId == null && partnerId != null) {
                    useExternal = true;
                    externalIds = "teacher".equalsIgnoreCase(type)
                            ? resolveTeacherExternalIdsByPartner(partnerId)
                            : resolveParentExternalIdsByPartner(partnerId);
                }
            }

            // Nhắm LỚP/CHI NHÁNH mà không ra người nhận nào thì bỏ push, KHÔNG rơi xuống tag
            //   filter: filter đó theo root, sẽ gửi cho cả chuỗi (bản cũ làm vậy với lớp rỗng).
            if (externalIds.isEmpty() && (classId != null || (courseId == null && branchId != null))) {
                log.info("No recipients for targeted push (type={}, classId={}, branchId={}) → skip",
                        type, classId, branchId);
                return;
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

    // KHÔNG @Transactional: method này không ghi gì inline. Việc ghi nằm trong
    // transaction riêng, chạy sau khi transaction của caller commit.
    @Override
    public void notifyStaffUser(Integer rootTenantId, Integer recipientUserId,
                                StaffNotice notice, String subject, String url) {
        if (rootTenantId == null || recipientUserId == null || notice == null) return;
        deliverStaffNotice(rootTenantId, List.of(recipientUserId), notice, subject, url);
    }

    @Override
    public void notifyStaffRole(Integer rootTenantId, StaffRole role,
                                StaffNotice notice, String subject, String url) {
        if (rootTenantId == null || role == null || notice == null) return;
        List<Integer> recipients = staffUserIdsWithRole(rootTenantId, role);
        if (recipients.isEmpty()) return;
        deliverStaffNotice(rootTenantId, recipients, notice, subject, url);
    }

    @Override
    public void notifyParentUser(Integer rootTenantId, Integer recipientUserId,
                                 String title, String message, String url) {
        if (rootTenantId == null || recipientUserId == null || title == null || message == null) return;
        // Cùng lý do runAfterCommit + transaction riêng như deliverStaffNotice:
        // caller (vd. RegistrationServiceImpl.createPaymentIntent) đang ở giữa
        // 1 @Transactional nghiệp vụ; lỗi ghi notification không được kéo theo
        // rollback link thanh toán vừa tạo.
        runAfterCommit(() -> {
            try {
                Notification notif = Notification.builder()
                        .partnerId(rootTenantId)
                        .title(title)
                        .message(message)
                        .url(url)
                        .type("parent")
                        .recipientUserId(recipientUserId)
                        .build();
                Notification saved = newTransaction().<Notification>execute(
                        status -> notificationRepository.save(notif));
                if (saved == null) return;
                broadcastInApp(saved, "parent", rootTenantId);
                postParentPush(title, message, url == null ? "" : url, recipientUserId);
            } catch (Exception ex) {
                log.error("Parent notice thất bại (rootTenantId={}, recipientUserId={}): {}",
                        rootTenantId, recipientUserId, ex.getMessage());
            }
        });
    }

    @Override
    public void notifyTeacherUser(Integer rootTenantId, Integer recipientUserId,
                                  String title, String message, String url) {
        if (rootTenantId == null || recipientUserId == null || title == null || message == null) return;
        runAfterCommit(() -> {
            try {
                Notification notif = Notification.builder()
                        .partnerId(rootTenantId)
                        .title(title)
                        .message(message)
                        .url(url)
                        .type("teacher")
                        .recipientUserId(recipientUserId)
                        .build();
                Notification saved = newTransaction().<Notification>execute(
                        status -> notificationRepository.save(notif));
                if (saved == null) return;
                broadcastInApp(saved, "teacher", rootTenantId);
                postTeacherPush(title, message, url == null ? "" : url, recipientUserId);
            } catch (Exception ex) {
                log.error("Teacher notice thất bại (rootTenantId={}, recipientUserId={}): {}",
                        rootTenantId, recipientUserId, ex.getMessage());
            }
        });
    }

    /**
     * Push tới 1 giáo viên cụ thể — CẢ HAI app như {@link #dispatchPush} đã ghi: native
     * (Flutter, app 608ba0bc, có android_channel_id) + teacher-web (app riêng, không
     * gửi native fields kẻo 400).
     */
    private void postTeacherPush(String title, String message, String url, Integer recipientUserId) {
        List<PushTarget> targets = List.of(
                new PushTarget(oneSignalAppId, oneSignalRestKey, true),
                new PushTarget(oneSignalAppIdTeacher, oneSignalRestKeyTeacher, false));
        for (PushTarget target : targets) {
            if (target.appId() == null || target.appId().isBlank()
                    || target.restKey() == null || target.restKey().isBlank()) continue;
            Map<String, Object> payload = new HashMap<>();
            payload.put("app_id", target.appId());
            payload.put("headings", Map.of("en", title));
            payload.put("contents", Map.of("en", message));
            payload.put("data", Map.of("url", url));
            if (target.nativeFields()) {
                if (oneSignalAndroidChannelId != null && !oneSignalAndroidChannelId.isBlank()) {
                    payload.put("android_channel_id", oneSignalAndroidChannelId);
                }
                payload.put("ios_sound", "default");
                payload.put("content_available", true);
            }
            payload.put("include_external_user_ids", List.of(String.valueOf(recipientUserId)));
            payload.put("channel_for_external_user_ids", "push");
            try {
                postOneSignal(target, payload, "teacher");
            } catch (Exception ex) {
                log.error("OneSignal teacher push failed (user={}): {}", recipientUserId, ex.getMessage());
            }
        }
    }

    /**
     * Web/native push tới 1 phụ huynh cụ thể — app family (KHÔNG phải app
     * school như {@link #postStaffPush}). Nhắm theo external_id (= users.id),
     * cùng lý do đã ghi ở {@link #dispatchPush}: tag filter trên web hay
     * rớt/conflict, external_id resolve từ DB thì đáng tin.
     */
    private void postParentPush(String title, String message, String url, Integer recipientUserId) {
        if (oneSignalAppId == null || oneSignalAppId.isBlank()
                || oneSignalRestKey == null || oneSignalRestKey.isBlank()) {
            log.warn("OneSignal config thiếu (appId/restKey trống) — bỏ qua push parent user={}", recipientUserId);
            return;
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("app_id", oneSignalAppId);
        payload.put("headings", Map.of("en", title));
        payload.put("contents", Map.of("en", message));
        payload.put("data", Map.of("url", url));
        if (oneSignalAndroidChannelId != null && !oneSignalAndroidChannelId.isBlank()) {
            payload.put("android_channel_id", oneSignalAndroidChannelId);
        }
        payload.put("ios_sound", "default");
        payload.put("content_available", true);
        payload.put("include_external_user_ids", List.of(String.valueOf(recipientUserId)));
        payload.put("channel_for_external_user_ids", "push");
        postOneSignal(new PushTarget(oneSignalAppId, oneSignalRestKey, true), payload, "parent");
    }

    /**
     * Ghi + phát một thông báo staff cho từng người nhận.
     *
     * <p>TOÀN BỘ việc — kể cả ghi DB — chạy SAU khi transaction nghiệp vụ commit, trong
     * một transaction riêng.</p>
     *
     * <p>WHY không {@code save()} thẳng: caller (tạo lead, gán lead) đang ở trong một
     * {@code @Transactional}. Một lỗi khi ghi {@code notifications} sẽ đánh dấu
     * transaction đó rollback-only, và LEAD VỪA TẠO BIẾN MẤT. Bọc try/catch quanh
     * {@code save()} cũng không cứu được: cờ rollback-only đã bật trước khi ta bắt
     * được exception.</p>
     *
     * <p>WHY không {@code REQUIRES_NEW} ngay lúc gọi: nó commit thông báo TRƯỚC lead.
     * Lead rollback sau đó thì còn lại một thông báo trỏ tới lead không tồn tại.</p>
     *
     * <p>Chạy sau commit thì lead chắc chắn đã nằm trong DB, và mất thông báo là hệ quả
     * tệ nhất có thể xảy ra — đúng như hợp đồng ghi ở interface.</p>
     */
    private void deliverStaffNotice(Integer rootTenantId, List<Integer> recipientUserIds,
                                    StaffNotice notice, String subject, String url) {
        runAfterCommit(() -> {
            try {
                // Ngôn ngữ nguồn của tenant: mọi nhân viên của một trường đọc cùng một
                // thứ tiếng, nên resolve một lần cho cả lô.
                String lang = partnerRepository.findById(rootTenantId)
                        .map(p -> p.getSourceLang())
                        .filter(s -> s != null && !s.isBlank())
                        .orElse(LanguageResolver.DEFAULT_LANG);

                String title = notice.title(lang);
                String message = (subject != null && !subject.isBlank())
                        ? subject
                        : notice.fallbackSubject(lang);

                // `.<Notification>map`: @SuperBuilder trả về một capture-of-? extends
                // Notification, nên nếu không nói rõ thì stream mang kiểu bắt được đó.
                List<Notification> rows = recipientUserIds.stream()
                        .<Notification>map(uid -> Notification.builder()
                                .partnerId(rootTenantId)
                                .title(title)
                                .message(message)
                                .url(url)
                                .type(STAFF_AUDIENCE)
                                .recipientUserId(uid)
                                .build())
                        .toList();

                // Kiểu tường minh: `saveAll` trả `List<S>` và trình biên dịch không suy
                // được S qua TransactionCallback nếu không nói rõ.
                List<Notification> saved = newTransaction().<List<Notification>>execute(
                        status -> notificationRepository.saveAll(rows));
                if (saved == null || saved.isEmpty()) return;

                saved.forEach(n -> broadcastInApp(n, STAFF_AUDIENCE, rootTenantId));
                pushStaffNotice(title, message, url == null ? "" : url, recipientUserIds);
            } catch (Exception ex) {
                log.error("Staff notice thất bại (rootTenantId={}, notice={}): {}",
                        rootTenantId, notice, ex.getMessage());
            }
        });
    }

    /**
     * userId của mọi nhân viên giữ {@code role} trong tenant (root + chi nhánh), cộng
     * chủ node. Chủ trường không có row {@code staffs} — bỏ họ ra là bỏ đúng người
     * chịu trách nhiệm khi trường chưa tuyển ai vào vai trò đó.
     */
    private List<Integer> staffUserIdsWithRole(Integer rootTenantId, StaffRole role) {
        List<Integer> nodeIds = new ArrayList<>();
        nodeIds.add(rootTenantId);
        partnerRepository.findByParentId(rootTenantId).forEach(p -> nodeIds.add(p.getId()));

        Set<Integer> ids = new java.util.LinkedHashSet<>();
        for (Integer nodeId : nodeIds) {
            staffRepository.findWithUserByPartnerIdAndRole(nodeId, role).stream()
                    .map(s -> s.getUserId())
                    .filter(java.util.Objects::nonNull)
                    .forEach(ids::add);
        }
        partnerRepository.findById(rootTenantId)
                .map(p -> p.getUserId())
                .filter(java.util.Objects::nonNull)
                .ifPresent(ids::add);
        return List.copyOf(ids);
    }

    /** Transaction độc lập cho việc ghi thông báo sau commit — xem {@link #deliverStaffNotice}. */
    private TransactionTemplate newTransaction() {
        TransactionTemplate tpl = new TransactionTemplate(transactionManager);
        tpl.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return tpl;
    }

    /**
     * Web push cho school-web. Luôn nhắm theo {@code external_id} (= users.id) chứ
     * không theo tag: tag trên web (OneSignal v16) hay rớt/conflict và filter match 0
     * thiết bị — cùng lý do đã ghi ở {@link #dispatchPush}.
     */
    private void pushStaffBroadcast(String title, String message, String url, Integer rootTenantId) {
        postStaffPush(title, message, url, resolveStaffExternalIds(rootTenantId));
    }

    /** Web push tới một danh sách người nhận đã biết trước (fan-out theo vai trò). */
    private void pushStaffNotice(String title, String message, String url,
                                 List<Integer> recipientUserIds) {
        postStaffPush(title, message, url, recipientUserIds.stream()
                .filter(java.util.Objects::nonNull)
                .map(String::valueOf)
                .distinct()
                .toList());
    }

    private void postStaffPush(String title, String message, String url, List<String> externalIds) {
        if (oneSignalAppIdSchool == null || oneSignalAppIdSchool.isBlank()
                || oneSignalRestKeySchool == null || oneSignalRestKeySchool.isBlank()) {
            log.debug("OneSignal school chưa cấu hình → bỏ qua web push staff");
            return;
        }
        if (externalIds.isEmpty()) return;

        PushTarget target = new PushTarget(oneSignalAppIdSchool, oneSignalRestKeySchool, false);
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("app_id", target.appId());
            payload.put("headings", Map.of("en", title));
            payload.put("contents", Map.of("en", message == null ? "" : message));
            payload.put("data", Map.of("url", url));
            // Đường dẫn tuyệt đối để cú bấm vào banner mở đúng màn, không phải trang chủ.
            String launch = schoolLaunchUrl(url);
            if (launch != null) payload.put("url", launch);
            payload.put("include_external_user_ids", externalIds);
            payload.put("channel_for_external_user_ids", "push");
            postOneSignal(target, payload, STAFF_AUDIENCE);
        } catch (Exception ex) {
            log.error("OneSignal staff push failed ({} recipients): {}", externalIds.size(), ex.getMessage());
        }
    }

    /**
     * URL tuyệt đối cho field {@code url} của payload OneSignal, dựng từ đường dẫn nội
     * bộ ({@code "/pipeline"}, {@code "/leads/12"}).
     *
     * <p>Trên web, {@code notificationclick} do service worker của SDK xử lý — code của
     * mình không chạy ở đó, nên {@code data.url} tương đối (thứ app native đọc được)
     * không ai đọc. Không có field này thì bấm banner mở trang chủ.</p>
     *
     * <p>Trả {@code null} khi chưa cấu hình origin: caller bỏ field, giữ nguyên hành vi cũ.</p>
     */
    private String schoolLaunchUrl(String path) {
        if (schoolWebOrigin == null || schoolWebOrigin.isBlank()) return null;
        // Đường dẫn đã tuyệt đối thì để yên — nối origin vào sẽ ra rác.
        if (path != null && (path.startsWith("http://") || path.startsWith("https://"))) return path;
        String origin = schoolWebOrigin.endsWith("/")
                ? schoolWebOrigin.substring(0, schoolWebOrigin.length() - 1)
                : schoolWebOrigin;
        if (path == null || path.isBlank()) return origin;
        return origin + (path.startsWith("/") ? path : "/" + path);
    }

    /**
     * external_id của mọi nhân viên trong tenant + chủ node.
     *
     * <p>Chủ trường không có row {@code staffs} — chỉ có {@code partners.user_id}. Bỏ
     * họ ra là bỏ đúng người chịu trách nhiệm về những gì nhân viên làm.</p>
     */
    private List<String> resolveStaffExternalIds(Integer rootTenantId) {
        List<Integer> nodeIds = new ArrayList<>();
        nodeIds.add(rootTenantId);
        partnerRepository.findByParentId(rootTenantId).forEach(p -> nodeIds.add(p.getId()));

        Set<String> ids = new HashSet<>();
        staffRepository.findActiveWithUserByPartnerIds(nodeIds).stream()
                .map(s -> s.getUserId())
                .filter(java.util.Objects::nonNull)
                .forEach(uid -> ids.add(String.valueOf(uid)));
        nodeIds.forEach(nodeId -> partnerRepository.findById(nodeId)
                .filter(p -> p.getUserId() != null)
                .ifPresent(p -> ids.add(String.valueOf(p.getUserId()))));
        return List.copyOf(ids);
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

        String title = (senderName == null || senderName.isBlank()) ? "New message" : senderName;
        String body = preview == null ? "" : preview;

        // Recipient chat có thể là teacher (native + web), parent (native + web cùng app
        // family), hoặc NHÂN VIÊN TRƯỜNG: phụ huynh nhắn vào hàng đợi lễ tân và kênh
        // phòng ban đổ về school-web. Bỏ app school ra khỏi danh sách này là nhân viên
        // không bao giờ nhận push tin nhắn, dù chuông lead vẫn chạy — hai đường khác nhau.
        //
        // Gửi CẢ 3 app; external_id không khớp trong 1 app → no-op (userId global, không
        // đụng namespace) nên an toàn.
        List<PushTarget> targets = new ArrayList<>();
        targets.add(new PushTarget(oneSignalAppId, oneSignalRestKey, true));        // family + teacher native
        targets.add(new PushTarget(oneSignalAppIdTeacher, oneSignalRestKeyTeacher, false)); // teacher web
        targets.add(new PushTarget(oneSignalAppIdSchool, oneSignalRestKeySchool, false));   // school web (staff)

        for (PushTarget target : targets) {
            if (target.appId() == null || target.appId().isBlank()
                    || target.restKey() == null || target.restKey().isBlank()) {
                continue;
            }
            // Hộp thư nhân viên nằm ở `/inbox`, của phụ huynh/giáo viên ở `/chat`. Cùng
            // một sự kiện, hai đường dẫn — quyết theo app đang gửi tới.
            boolean isSchool = target.appId().equals(oneSignalAppIdSchool);
            String inboxPath = isSchool ? "/inbox" : "/chat";

            try {
                Map<String, Object> base = new HashMap<>();
                base.put("app_id", target.appId());
                base.put("headings", Map.of("en", title));
                base.put("contents", Map.of("en", body));
                // data.type='chat' + room → client suppress banner khi đang xem đúng
                // room (foregroundWillDisplay) và route khi user chạm.
                base.put("data", Map.of("url", inboxPath, "type", "chat", "room", room == null ? "" : room));
                if (isSchool) {
                    String launch = schoolLaunchUrl(inboxPath);
                    if (launch != null) base.put("url", launch);
                }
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
                    .orElse(LanguageResolver.DEFAULT_LANG);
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
        String l = lang == null ? "" : lang;
        if (reminder) {
            return switch (l) {
                case "vi" -> "Sắp tới giờ họp";
                case "th" -> "ใกล้ถึงเวลาประชุม";
                case "id" -> "Pertemuan akan segera dimulai";
                case "ms" -> "Mesyuarat akan bermula";
                case "zh" -> "会议即将开始";
                case "fr" -> "La réunion commence bientôt";
                case "es" -> "La reunión empieza pronto";
                default -> "Meeting starting soon";
            };
        }
        return switch (l) {
            case "vi" -> "Lịch họp mới";
            case "th" -> "การประชุมใหม่";
            case "id" -> "Pertemuan baru";
            case "ms" -> "Mesyuarat baharu";
            case "zh" -> "新会议";
            case "fr" -> "Nouvelle réunion";
            case "es" -> "Nueva reunión";
            default -> "New meeting";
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

    /** Giáo viên của chi nhánh (P4.9): được phân công ACTIVE vào chi nhánh. */
    private List<String> resolveTeacherExternalIdsByBranch(Integer branchId) {
        List<Integer> teacherIds = teacherZoneAssignmentRepository
                .findByZoneIdAndStatus(branchId, com.moovpark.moovparkbackend.models.enums.AssignmentStatus.ACTIVE)
                .stream().map(a -> a.getTeacherId()).distinct().toList();
        if (teacherIds.isEmpty()) return List.of();
        return teacherRepository.findAllById(teacherIds).stream()
                .map(t -> t.getUserId() != null ? String.valueOf(t.getUserId()) : null)
                .filter(id -> id != null)
                .distinct()
                .toList();
    }

    /** Phụ huynh của chi nhánh (P4.9) — xem {@code StudentRepository.findParentIdsInZone}. */
    private List<String> resolveParentExternalIdsByBranch(Integer branchId) {
        List<Integer> parentIds = studentRepository.findParentIdsInZone(branchId);
        if (parentIds.isEmpty()) return List.of();
        return parentRepository.findAllById(parentIds).stream()
                .map(p -> p.getUserId() != null ? String.valueOf(p.getUserId()) : null)
                .filter(id -> id != null)
                .distinct()
                .toList();
    }

    /** Nhân viên + chủ của MỘT chi nhánh — push audience staff khi nhắm chi nhánh (P4.9). */
    private List<Integer> staffUserIdsOfBranch(Integer branchId) {
        Set<Integer> ids = new java.util.LinkedHashSet<>();
        staffRepository.findActiveWithUserByPartnerIds(List.of(branchId)).stream()
                .map(st -> st.getUserId())
                .filter(java.util.Objects::nonNull)
                .forEach(ids::add);
        partnerRepository.findById(branchId)
                .map(p -> p.getUserId())
                .filter(java.util.Objects::nonNull)
                .ifPresent(ids::add);
        return List.copyOf(ids);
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
