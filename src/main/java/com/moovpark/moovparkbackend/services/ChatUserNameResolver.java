package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Tên hiển thị của một người gửi trong chat — nguồn chân lý duy nhất.
 *
 * <p>WHY tách ra service: {@code ChatController} và {@code SchoolChatService} mỗi nơi
 * tự viết một bản. Bản của controller chỉ tra Teacher rồi Parent, nên MỌI tin do nhân
 * viên hoặc chủ trường gửi vào kênh phòng ban / hàng đợi "Nhà trường" đều hiện tên
 * "Unknown". Room nhóm mới (dept_, desk_) đưa staff vào chat lần đầu, và cái bản đồ
 * hai bảng cũ không còn phủ hết người gửi nữa.</p>
 *
 * <p>Thứ tự tra: Teacher → Parent → User. Staff và chủ trường không có bảng hồ sơ
 * riêng mang tên hiển thị, nhưng ai cũng có một row {@code users} — nên
 * {@code User.fullName} là lưới hứng cuối cùng trước khi rơi về {@code #id}.</p>
 */
@Service
@RequiredArgsConstructor
public class ChatUserNameResolver {

    private final TeacherRepository teacherRepository;
    private final ParentRepository parentRepository;
    private final UserRepository userRepository;
    private final StaffRepository staffRepository;
    private final PartnerRepository partnerRepository;

    /**
     * Tên hiển thị của {@code userId}. Không bao giờ trả null — một bong bóng chat
     * không tên còn khó hiểu hơn một bong bóng mang số hiệu.
     */
    public String resolve(Integer userId) {
        if (userId == null) return "—";
        return teacherRepository.findByUserId(userId).map(Teacher::getFullName)
                .or(() -> parentRepository.findByUserId(userId).map(Parent::getFullName))
                .or(() -> userRepository.findById(userId).map(User::getFullName))
                .orElse("#" + userId);
    }

    /**
     * Bản batch của {@link #resolve}: cùng thứ tự tra Teacher → Parent → User → {@code #id},
     * nhưng 3 câu {@code IN} cho cả danh sách thay vì 1–3 câu cho MỖI người.
     *
     * <p>WHY: lịch sử room nhóm, hộp thư hỗ trợ, hàng đợi lễ tân gọi {@code resolve} cho từng
     * tin / từng room — N+1 trên màn chat (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.1).</p>
     *
     * @return map đủ mọi userId khác null đã truyền vào; null không có trong map
     *         (người gọi tự dùng {@link #resolve} cho null → "—").
     */
    public java.util.Map<Integer, String> resolveAll(java.util.Collection<Integer> userIds) {
        java.util.Set<Integer> pending = new java.util.LinkedHashSet<>();
        for (Integer id : userIds) if (id != null) pending.add(id);
        java.util.Map<Integer, String> names = new java.util.HashMap<>();
        if (pending.isEmpty()) return names;

        // Tên null thì rơi xuống nguồn sau — y như Optional.map(...).or(...) của resolve().
        // putIfAbsent + ORDER BY id: nếu dữ liệu lỡ có 2 hồ sơ cùng user, lấy hồ sơ cũ nhất.
        for (Teacher t : teacherRepository.findByUserIdInOrderByIdAsc(pending)) {
            if (t.getFullName() != null) names.putIfAbsent(t.getUserId(), t.getFullName());
        }
        pending.removeAll(names.keySet());
        if (!pending.isEmpty()) {
            for (Parent p : parentRepository.findByUserIdInOrderByIdAsc(pending)) {
                if (p.getFullName() != null) names.putIfAbsent(p.getUserId(), p.getFullName());
            }
            pending.removeAll(names.keySet());
        }
        if (!pending.isEmpty()) {
            for (User u : userRepository.findAllById(pending)) {
                if (u.getFullName() != null) names.put(u.getId(), u.getFullName());
            }
            pending.removeAll(names.keySet());
        }
        for (Integer id : pending) names.put(id, "#" + id);
        return names;
    }

    /**
     * Hồ sơ của các đối phương trong danh sách hội thoại 1-1, tra theo lô.
     *
     * @param parents     hồ sơ Parent theo userId (hồ sơ id nhỏ nhất nếu lỡ có nhiều)
     * @param teachers    hồ sơ Teacher theo userId (như trên)
     * @param staffIds    staffId của nhân viên ĐANG HOẠT ĐỘNG theo userId — như {@link #staffIdIfStaff}
     * @param partnerOwnerUserIds userId sở hữu một Partner — vế thứ hai của {@link #isSchoolSide}
     */
    public record Peers(java.util.Map<Integer, Parent> parents,
                        java.util.Map<Integer, Teacher> teachers,
                        java.util.Map<Integer, Integer> staffIds,
                        java.util.Set<Integer> partnerOwnerUserIds) {

        public boolean isSchoolSide(Integer userId) {
            return staffIds.containsKey(userId) || partnerOwnerUserIds.contains(userId);
        }
    }

    /**
     * Bản batch của chuỗi tra Parent → Teacher → Staff/Partner mà màn hội thoại làm cho từng
     * đối phương (trước đây: {@code findAll()} toàn bộ parents + teachers của MỌI tenant, rồi
     * 2 câu staff/partner cho mỗi đối phương còn lại).
     */
    public Peers peers(java.util.Collection<Integer> userIds) {
        java.util.Set<Integer> ids = new java.util.LinkedHashSet<>();
        for (Integer id : userIds) if (id != null) ids.add(id);
        java.util.Map<Integer, Parent> parents = new java.util.HashMap<>();
        java.util.Map<Integer, Teacher> teachers = new java.util.HashMap<>();
        java.util.Map<Integer, Integer> staffIds = new java.util.HashMap<>();
        java.util.Set<Integer> owners = new java.util.HashSet<>();
        if (ids.isEmpty()) return new Peers(parents, teachers, staffIds, owners);

        for (Parent p : parentRepository.findByUserIdInOrderByIdAsc(ids)) parents.putIfAbsent(p.getUserId(), p);
        for (Teacher t : teacherRepository.findByUserIdInOrderByIdAsc(ids)) teachers.putIfAbsent(t.getUserId(), t);
        java.util.Set<Integer> rest = new java.util.LinkedHashSet<>(ids);
        rest.removeAll(parents.keySet());
        rest.removeAll(teachers.keySet());
        if (!rest.isEmpty()) {
            for (var s : staffRepository.findActiveByUserIdIn(rest)) staffIds.putIfAbsent(s.getUserId(), s.getId());
            for (var p : partnerRepository.findByUserIdIn(rest)) owners.add(p.getUserId());
        }
        return new Peers(parents, teachers, staffIds, owners);
    }

    /**
     * {@code userId} là nhân viên/chủ trường (không phải Teacher/Parent) — dùng để phân
     * loại "phía trường" trong nhãn hội thoại web (ROLE-AUDIT P1-3, ArchUnit: tra định
     * danh người KHÁC — không phải phạm vi của caller — nên đặt ở đây thay vì
     * {@code CallerContextService}, vốn chỉ dành cho "caller là ai").
     *
     * @return {@code staffId} nếu {@code userId} có row {@code staffs}; rỗng nếu là chủ
     *         trường (Partner, không có row Staff) hoặc không thuộc "phía trường" nào cả.
     */
    public java.util.Optional<Integer> staffIdIfStaff(Integer userId) {
        return staffRepository.findByUserId(userId).map(s -> s.getId());
    }

    /** {@code userId} là nhân viên HOẶC chủ trường (Partner) — "phía trường" nói chung. */
    public boolean isSchoolSide(Integer userId, java.util.Optional<Integer> staffIdIfStaff) {
        return staffIdIfStaff.isPresent() || partnerRepository.findByUserId(userId).isPresent();
    }
}
