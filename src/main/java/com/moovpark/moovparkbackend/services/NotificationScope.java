package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Notification;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * "Ai thấy được thông báo nào" — MỘT rule duy nhất, LUÔN đi qua {@link Specification}
 * (hỏi DB), dùng cho cả danh sách ({@link #spec(String, String)}) lẫn kiểm một bản ghi
 * cụ thể ({@link #spec(Integer)} + {@code notificationRepository.exists(spec)}).
 *
 * <p>Trước Lô 2b, danh sách ({@code getNotifications}/{@code pageNotifications}) và
 * đọc-một-bản-ghi ({@code assertNotificationVisible}) là HAI bộ lọc khác nhau — danh
 * sách chỉ khoá theo tenant, không khoá theo audience/lớp/chi nhánh. Đó là gốc của
 * ROLE-AUDIT #7 #8 #9 (giáo viên/nhân viên chi nhánh thấy thông báo ngoài phạm vi qua
 * danh sách dù không đánh dấu-đã-đọc được). Rule này thay cả hai — KHÔNG giữ một bản
 * Java song song ({@code matches(Notification)}) vì đó chính là cách hai bộ lọc từng
 * lệch nhau lúc đầu.</p>
 *
 * @param rootTenantId  root tenant của caller cho lượt gọi này (PARENT có thể nhiều
 *                      root — controller/service chọn MỘT root hiệu lực trước khi
 *                      dựng scope, xem {@code CallerContextService.tenantsOfChildren}).
 * @param userId        {@code users.id} của caller — khoá {@code recipientUserId}.
 * @param requiredType  {@code null} = staff/root xem MỌI audience (teacher + parent +
 *                      staff), client có thể tự thu hẹp qua tham số {@code type}
 *                      (xem {@link #spec}). Khác null = TEACHER/PARENT — audience suy
 *                      từ DANH TÍNH caller, tham số client bị bỏ qua.
 * @param classIds      {@code null} = không giới hạn lớp (staff/root). Khác null (có
 *                      thể rỗng) = TEACHER/PARENT — chỉ thấy broadcast (classId null)
 *                      hoặc thông báo nhắm một lớp trong tập này.
 * @param branchId      khác null = chỉ thông báo của ĐÚNG chi nhánh này (chủ/nhân viên
 *                      chi nhánh) — root (null) thấy cả chi nhánh con.
 * @param audienceBranchIds {@code null} = không giới hạn (staff/root). Khác null = TEACHER/
 *                      PARENT: chi nhánh người xem thuộc về (lớp đang học/dạy, chi nhánh nhà
 *                      của con, chi nhánh được phân công). Thông báo "cả chi nhánh" (P4.9:
 *                      {@code classId} null + {@code branchId} khác null) chỉ hiện khi chi
 *                      nhánh đó nằm trong tập này — nếu không, broadcast của chi nhánh Hà Nội
 *                      sẽ hiện với phụ huynh TP.HCM.
 */
public record NotificationScope(
        Integer rootTenantId,
        Integer userId,
        String requiredType,
        Set<Integer> classIds,
        Integer branchId,
        Set<Integer> audienceBranchIds
) {

    /**
     * Điều kiện DB cho danh sách — root + recipient + audience (danh tính, tham số
     * {@code type} client chỉ thu hẹp thêm khi được phép) + lớp + chi nhánh + tìm kiếm.
     *
     * @param explicitType tham số {@code type} client gửi — CHỈ áp dụng khi
     *                     {@link #requiredType} null (staff tự thu hẹp theo audience);
     *                     TEACHER/PARENT luôn dùng {@link #requiredType}, bỏ qua giá trị
     *                     này (ROLE-AUDIT #8: audience không được suy từ tham số client).
     * @param search       lọc theo tiêu đề/nội dung (rỗng/null = không lọc).
     */
    public Specification<Notification> spec(String explicitType, String search) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("partnerId"), rootTenantId));
            // userId == null (danh sách quản trị không cá nhân hoá, xem pageNotifications):
            // chỉ broadcast. userId != null: broadcast HOẶC nhắm đúng người. Tránh cb.equal
            // với literal null — một số bản Hibernate không tự dịch thành "IS NULL".
            predicates.add(userId != null
                    ? cb.or(cb.isNull(root.get("recipientUserId")), cb.equal(root.get("recipientUserId"), userId))
                    : cb.isNull(root.get("recipientUserId")));

            String effectiveType = requiredType != null
                    ? requiredType
                    : (explicitType != null && !explicitType.isBlank() ? explicitType : null);
            if (effectiveType != null) {
                predicates.add(cb.equal(root.get("type"), effectiveType));
            }

            if (classIds != null) {
                // Không gắn lớp: broadcast của root (branchId null) hoặc "cả chi nhánh" mà người
                //   xem thuộc chi nhánh đó. Gắn lớp: lớp người xem học/dạy.
                Predicate wholeTenant = cb.isNull(root.get("branchId"));
                Predicate ownBranch = audienceBranchIds == null || audienceBranchIds.isEmpty()
                        ? cb.disjunction()
                        : root.get("branchId").in(audienceBranchIds);
                Predicate ownClass = classIds.isEmpty()
                        ? cb.disjunction()
                        : root.get("classId").in(classIds);
                predicates.add(cb.or(
                        cb.and(cb.isNull(root.get("classId")), cb.or(wholeTenant, ownBranch)),
                        ownClass));
            }

            if (branchId != null) {
                predicates.add(cb.equal(root.get("branchId"), branchId));
            }

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), pattern),
                        cb.like(cb.lower(root.get("message")), pattern)));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    /**
     * Cùng {@link #spec(String, String)} (không thu hẹp type/search thêm), cộng điều
     * kiện đúng {@code id} — dùng cho kiểm một bản ghi ({@code assertNotificationVisible}
     * qua {@code notificationRepository.exists(spec)}), thay vì giữ một bản
     * {@code matches(Notification)} riêng có thể lệch với bản dùng cho danh sách.
     */
    public Specification<Notification> spec(Integer notificationId) {
        return spec(null, null).and((root, query, cb) -> cb.equal(root.get("id"), notificationId));
    }
}
