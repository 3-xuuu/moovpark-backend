package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.SendNotificationRequest;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.*;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface NotificationService {

    /**
     * Send push notification via OneSignal and persist to DB.
     *
     * @param partnerId LUÔN = root_tenant_id (topic/audience key theo root).
     * @param branchId  null = root gửi (broadcast); zoneId = zone gửi (P7, đã
     *                  validate class ∈ zone ở controller). Chỉ để cô lập list.
     */
    SendResult send(SendNotificationRequest request, Integer partnerId, Integer branchId);

    /**
     * Danh sách thông báo (không phân trang) — [WEB-LEGACY]/[APP]. {@code ctx} quyết định
     * audience/lớp/chi nhánh caller được thấy (xem {@link NotificationScope}); {@code type}
     * là tham số client, chỉ áp dụng thu hẹp thêm khi {@code ctx} không tự khoá audience
     * (staff/root) — TEACHER/PARENT luôn khoá theo danh tính, bỏ qua {@code type} client gửi.
     *
     * @param rootTenantId root tenant hiệu lực cho lượt gọi này (PARENT có thể nhiều root,
     *                     controller chọn một qua {@code CallerContextService.tenantsOfChildren}).
     */
    List<NotificationSummary> getNotifications(CallerContext ctx, Integer rootTenantId, String type, Integer userId);

    /**
     * Paginated + searchable notification list — cùng {@link NotificationScope} với
     * {@link #getNotifications}, lọc ở DB (đúng cho phân trang).
     */
    Page<NotificationSummary> pageNotifications(CallerContext ctx, Integer rootTenantId, String type, String search, Pageable pageable);

    /** Count notifications mà user chưa đọc, trong đúng phạm vi {@link NotificationScope} của ctx. */
    long countUnread(CallerContext ctx, Integer rootTenantId, Integer userId, String type);

    /**
     * Đánh dấu 1 notification là đã đọc cho user. Idempotent — gọi 2 lần
     * cùng cặp (notificationId, userId) không tạo duplicate (composite PK).
     * Kiểm quyền bằng đúng {@link NotificationScope} của danh sách (không phải logic riêng).
     */
    void markAsRead(CallerContext ctx, Integer notificationId, Integer userId);

    /**
     * Đánh dấu TẤT CẢ notification trong phạm vi {@link NotificationScope} của ctx
     * (+ type filter) là đã đọc cho user. Trả về số row mới insert (existing reads
     * không count).
     */
    int markAllAsRead(CallerContext ctx, Integer rootTenantId, Integer userId, String type);

    /**
     * Đẩy push "cuộc gọi đến" tới ĐÚNG 1 callee qua OneSignal (directed theo
     * external_id = User.id). Dùng để đánh thức app callee khi đang đóng/nền cho
     * tính năng gọi 1-1 HybeLive. KHÔNG persist DB (không phải notification
     * thường) và nuốt lỗi — gọi nhỡ không được làm sập luồng caller.
     *
     * @param calleeUserId   external_id (= User.id) người nhận, KHÔNG kèm prefix "moovpark:".
     * @param calleeIsTeacher true → device callee ở OneSignal app teacher (ed90e53f);
     *                        false → app family (608ba0bc). Route credential đúng app.
     * @param callerName     tên người gọi (hiển thị trên notification).
     * @param callId         id cuộc gọi (để app đối chiếu/accept).
     * @param roomName       room LiveKit (đi kèm để app dùng nếu cần).
     */
    void sendIncomingCallPush(String calleeUserId, boolean calleeIsTeacher,
                              String callerName, String callId, String roomName);

    /**
     * Như {@link #sendIncomingCallPush} nhưng CHỈ nhắm subscription WEB của callee
     * (filter tag platform='web' AND uid=calleeUserId). Dùng khi callee ĐÃ có mobile
     * nhận chuông qua device-token (CallKit) nhưng vẫn cần banner ở web tab nền/đóng
     * — tránh push external_id đụng cả mobile (gây 2 lớp chuông trên mobile).
     */
    void sendIncomingCallWebPush(String calleeUserId, boolean calleeIsTeacher,
                                 String callerName, String callId, String roomName);

    /**
     * Đẩy push "lớp đang phát trực tiếp" tới TẤT CẢ phụ huynh của 1 lớp (qua
     * resolveParentExternalIds). Dùng khi giáo viên mở phòng live HybeLive để phụ
     * huynh join 1 chạm. KHÔNG persist DB, nuốt lỗi.
     *
     * @param classId   lớp đang phát (resolve ra phụ huynh).
     * @param partnerId root_tenant_id để scope đúng tenant.
     * @param code      mã phòng live (app dùng để JoinSession).
     * @param hostName  tên giáo viên (hiển thị trên notification).
     */
    void sendLiveStartedPush(Integer classId, Integer partnerId, String code, String hostName);

    /**
     * Đẩy push "tin nhắn mới" tới các recipient (1-1 hoặc group lớp) qua OneSignal,
     * nhắm theo external_id (= User.id đã login). Dùng để báo khi app đóng/nền —
     * realtime STOMP chỉ tới khi app đang mở. KHÔNG persist DB (chat có store riêng),
     * nuốt lỗi (gửi tin không được vì push lỗi là vô lý).
     *
     * <p>Gửi tới CẢ app chính (parent + teacher native) lẫn app teacher web; id
     * không tồn tại trong 1 app → no-op (userId là global, không đụng namespace).</p>
     *
     * @param senderName       tên người gửi (heading notification).
     * @param preview          nội dung tin (content, nên truncate phía gọi).
     * @param room             room name (data.room — client route/suppress khi đang xem).
     * @param recipientUserIds external_id người nhận (đã loại người gửi).
     */
    void pushChatMessage(String senderName, String preview, String room, List<Integer> recipientUserIds);

    /**
     * Thông báo hệ thống cho nhân viên trường (audience {@code staff}).
     *
     * <p>Khác {@code send()}: đây không phải bản tin do người quản trị soạn, mà là hệ
     * quả của một sự kiện nghiệp vụ ("lead vừa giao cho bạn"). Persist DB → chuông
     * school-web đọc như mọi notification khác, cộng STOMP + OneSignal.</p>
     *
     * <p>Nuốt mọi lỗi: hỏng thông báo không được làm hỏng nghiệp vụ đã xảy ra. Gán
     * lead xong rồi rollback vì OneSignal trả 500 là một đánh đổi sai.</p>
     *
     * @param rootTenantId    node root của tenant — khoá của audience và của topic.
     * @param recipientUserId {@code users.id} người nhận. Bắt buộc.
     * @param subject         phần thay đổi theo sự kiện (vd. tên phụ huynh). Không dịch.
     * @param url             đường dẫn tương đối client mở khi bấm (có thể null).
     */
    void notifyStaffUser(Integer rootTenantId, Integer recipientUserId,
                         StaffNotice notice, String subject, String url);

    /**
     * Cùng thông báo đó, gửi cho MỌI nhân viên giữ một vai trò trong tenant, cộng chủ
     * trường.
     *
     * <p>WHY fan-out từng người thay vì một row broadcast: lễ tân, học vụ và kế toán
     * không cần biết có lead mới, mà một row broadcast thì không có cách nào loại họ
     * ra — audience của notification chỉ có một trục duy nhất là {@code type}. Fan-out
     * còn khiến mỗi row mang {@code recipient_user_id}, nên chúng tự động không lọt
     * vào danh sách "thông báo trường đã gửi" phía quản trị.</p>
     *
     * <p>Chủ trường luôn nhận: một trường chưa tuyển SALES nào vẫn phải biết có lead
     * đang nằm chờ.</p>
     */
    void notifyStaffRole(Integer rootTenantId, StaffRole role,
                         StaffNotice notice, String subject, String url);

    /**
     * Thông báo NHẮM ĐÍCH 1 phụ huynh cụ thể — persist (type=parent,
     * recipientUserId=parent's userId) + STOMP topic riêng của user +
     * OneSignal push tới app family. Mirror {@link #notifyStaffUser} nhưng
     * dùng credential OneSignal của app family (không phải app school), vì
     * phụ huynh không đăng nhập school-web.
     *
     * <p>WHY cần method riêng thay vì tái dùng {@link #send}: {@code send()}
     * là entry cho staff TỰ SOẠN broadcast (feature-gated bởi
     * PlanFeature.NOTIFICATIONS, luôn đi kèm {@code SendNotificationRequest}
     * từ form admin) — không nhắm được 1 user cụ thể và không nên tính vào
     * quota "thông báo" của center khi hệ thống tự sinh (vd. link thanh toán
     * học phí vừa tạo).</p>
     *
     * @param rootTenantId    node root của tenant — khoá của topic STOMP.
     * @param recipientUserId {@code users.id} của phụ huynh. Bắt buộc.
     * @param title           tiêu đề push + bell.
     * @param message         nội dung push + bell.
     * @param url             đường dẫn client mở khi bấm (có thể null).
     */
    void notifyParentUser(Integer rootTenantId, Integer recipientUserId,
                          String title, String message, String url);

    /**
     * Thông báo NHẮM ĐÍCH 1 giáo viên — mirror {@link #notifyParentUser} với audience
     * "teacher" (push tới cả app native lẫn teacher-web). Dùng cho phiếu lương giáo viên.
     */
    void notifyTeacherUser(Integer rootTenantId, Integer recipientUserId,
                           String title, String message, String url);

    /**
     * Thông báo lịch họp lớp tới phụ huynh của lớp: persist bell (type=parent,
     * classId → audience filter cho đúng PH lớp) + STOMP realtime + OneSignal
     * push (đánh thức app đóng). Dùng cho 2 mốc:
     * <ul>
     *   <li>{@code isReminder=false}: GV vừa tạo lịch ("Lịch họp mới").</li>
     *   <li>{@code isReminder=true}: nhắc 30' trước giờ họp ("Sắp tới giờ họp").</li>
     * </ul>
     * Nuốt lỗi — không chặn luồng tạo lịch / job.
     *
     * @param partnerId partner của lớp (class.partnerId); impl tự leo lên root tenant.
     * @param meetingAt thời điểm họp (đưa vào nội dung).
     * @param hostName  tên GV tạo lịch (có thể null).
     */
    void sendMeetingNotification(Integer classId, Integer partnerId, String meetingTitle,
                                 java.time.LocalDateTime meetingAt, String hostName, boolean isReminder);
}
