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
