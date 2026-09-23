package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.AcademyCourse;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AcademyAccessMode;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Nguồn chân lý DUY NHẤT cho câu hỏi "người học này mang vai trò gì trên Academy".
 *
 * <p>WHY gom vào một chỗ? Cùng một câu hỏi trước đây được trả lời ở ba nơi theo ba
 * cách khác nhau: controller lấy {@code user.getRoles().stream().findFirst()} để
 * lọc danh sách, service tự dò hồ sơ để chặn phụ huynh, còn lúc cấp chứng chỉ thì
 * không hỏi gì cả. Ba bản lệch nhau thì bản lỏng nhất chính là lỗ hổng, và người
 * sửa lại thường chỉ nhớ sửa bản mình đang đọc.</p>
 *
 * <p>WHY suy vai trò từ HỒ SƠ (Partner/Staff/Teacher/Parent) chứ không từ
 * {@code user.getRoles()}?</p>
 * <ul>
 *   <li>{@code getRoles()} là {@code Set} không thứ tự — {@code findFirst()} trả
 *   về vai trò tuỳ ý với người kiêm nhiệm. Danh sách khoá của cùng một người có
 *   thể khác nhau giữa hai lần tải trang.</li>
 *   <li>Nhân viên tạo theo luồng "staff không cần tài khoản" (V20260804_03) có
 *   {@code Staff.role} nhưng chưa chắc có bản ghi {@code user_roles} tương ứng.
 *   Dựa vào {@code user_roles} sẽ trả về tập rỗng cho đúng những người cần học.</li>
 *   <li>Hồ sơ là dữ liệu nghiệp vụ đang được các module khác dùng để phân quyền;
 *   bám theo nó thì Academy không tự tạo ra một mô hình vai trò thứ hai.</li>
 * </ul>
 *
 * <p>Vai trò trả về là HỢP của mọi hồ sơ đang có: giáo viên có con học tại trung
 * tâm mang cả {@code TEACHER} lẫn {@code PARENT}, thấy được khoá của cả hai phía.
 * Khớp một vai trò là đủ để vào khoá.</p>
 */
@Component
@RequiredArgsConstructor
public class AcademyAudienceResolver {

    /** Vai trò đánh dấu người học NGOÀI tổ chức (khách hàng, không phải nhân sự). */
    public static final String ROLE_PARENT = "PARENT";

    private final UserRepository userRepository;
    private final PartnerRepository partnerRepository;
    private final StaffRepository staffRepository;
    private final TeacherRepository teacherRepository;
    private final ParentRepository parentRepository;
    private final FlexibleAddonService flexibleAddonService;

    /**
     * Chân dung người học, dựng bằng ĐÚNG một lượt dò hồ sơ.
     *
     * <p>WHY gộp {@code roles} và {@code rootTenantId} vào một record thay vì hai
     * hàm rời? → Cả hai suy ra từ cùng bộ 4 truy vấn hồ sơ. Tách rời thì mỗi lần
     * kiểm quyền một khoá phải chạy bộ truy vấn đó hai lần, và {@code listMyCourses}
     * cần cả hai.</p>
     *
     * @param roles         hợp mọi vai trò suy từ hồ sơ, viết HOA
     * @param rootTenantId  trung tâm gốc của người học; null nếu không thuộc tenant nào
     * @param internal      true nếu là nhân sự trong tổ chức (có hồ sơ khác Parent)
     * @param systemAdmin   true nếu là quản trị viên MoovPark — bỏ qua mọi rào vai trò
     */
    public record LearnerAudience(Set<String> roles, Integer rootTenantId,
                                  PartnerType rootType, PlanType planType,
                                  Set<DelegatedCapability> delegatedCapabilities,
                                  Set<FlexibleAddonCode> flexibleAddons,
                                  boolean internal, boolean systemAdmin) {

        /** Người NGOÀI tổ chức = có hồ sơ phụ huynh và không có hồ sơ nội bộ nào. */
        public boolean external() {
            return !internal && roles.contains(ROLE_PARENT);
        }
    }

    /**
     * Dò hồ sơ của người học.
     *
     * <p>WHY dò CẢ BỐN loại hồ sơ chứ không dừng ở loại đầu tiên khớp? → Kiêm
     * nhiệm là chuyện bình thường (giáo viên kiêm học vụ, chủ trung tâm có con
     * theo học). Dừng sớm sẽ giấu mất phần vai trò còn lại và chặn nhầm người
     * đúng.</p>
     */
    public LearnerAudience resolve(Integer userId) {
        Set<String> roles = new LinkedHashSet<>();
        Integer rootTenantId = null;
        PartnerType rootType = null;
        PlanType planType = null;
        Set<DelegatedCapability> delegatedCapabilities = new LinkedHashSet<>();
        Set<FlexibleAddonCode> flexibleAddons = new LinkedHashSet<>();
        boolean internal = false;

        var partner = partnerRepository.findByUserId(userId);
        if (partner.isPresent()) {
            Partner p = partner.get();
            internal = true;
            rootTenantId = p.resolveTenantRootId();
            // PartnerType (CENTER/COMPLEX/PARTNER) trùng tên với UserRole tương ứng
            // nên dùng thẳng làm nhãn vai trò, không cần bảng ánh xạ.
            if (p.getType() != null) roles.add(p.getType().name());
            Partner root = p.getParentId() == null ? p
                    : partnerRepository.findById(p.getParentId()).orElse(null);
            if (root != null) {
                rootType = root.getType();
                planType = PlanType.fromDisplayName(root.getPlanName());
            }
            if (p.getDelegatedCapabilities() != null) {
                delegatedCapabilities.addAll(p.getDelegatedCapabilities());
            }
        }

        var staff = staffRepository.findByUserId(userId);
        if (staff.isPresent()) {
            internal = true;
            if (staff.get().getRole() != null) roles.add(staff.get().getRole().name());
            if (rootTenantId == null && staff.get().getPartnerId() != null) {
                Partner node = partnerRepository.findById(staff.get().getPartnerId()).orElse(null);
                if (node != null) {
                    rootTenantId = node.resolveTenantRootId();
                    Partner root = node.getParentId() == null ? node
                            : partnerRepository.findById(node.getParentId()).orElse(null);
                    if (root != null) {
                        rootType = root.getType();
                        planType = PlanType.fromDisplayName(root.getPlanName());
                    }
                    if (node.getDelegatedCapabilities() != null) {
                        delegatedCapabilities.addAll(node.getDelegatedCapabilities());
                    }
                }
            }
        }

        var teacher = teacherRepository.findByUserId(userId);
        if (teacher.isPresent()) {
            internal = true;
            roles.add(UserRole.TEACHER.name());
            if (rootTenantId == null) {
                rootTenantId = teacher.get().getRootTenantId();
                Partner root = rootTenantId == null ? null : partnerRepository.findById(rootTenantId).orElse(null);
                if (root != null) {
                    rootType = root.getType();
                    planType = PlanType.fromDisplayName(root.getPlanName());
                }
            }
        }

        if (parentRepository.findByUserId(userId).isPresent()) {
            roles.add(ROLE_PARENT);
        }

        if (rootTenantId != null && flexibleAddonService.hasEntitlement(
                rootTenantId, FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN)) {
            flexibleAddons.add(FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN);
        }

        return new LearnerAudience(roles, rootTenantId, rootType, planType,
                delegatedCapabilities, flexibleAddons, internal, isSystemAdmin(userId));
    }

    /**
     * Người học có được vào khoá này không (chỉ xét vai trò — cách ly tenant và
     * cờ publish do phía gọi kiểm).
     *
     * <p>Ba nhánh, theo thứ tự:</p>
     * <ol>
     *   <li>Quản trị viên MoovPark đi thẳng — họ là người biên soạn, phải xem
     *   trước được khoá của mọi vai trò, kể cả khi bản thân không có hồ sơ nào.</li>
     *   <li>{@code ROLE_LOCKED} → phải khớp ít nhất một vai trò trong
     *   {@code audienceRoles}. Khoá khai rỗng thì không ai vào được: đó là lỗi
     *   biên soạn, và chặn ở đây an toàn hơn mở toang.</li>
     *   <li>{@code OPEN} → vẫn giữ nguyên rào cũ với người ngoài tổ chức: phụ
     *   huynh chỉ vào được khoá có khai {@code PARENT}. Tài liệu vận hành nội bộ
     *   (giá, tài chính, phễu tuyển sinh) không phải thứ để khách hàng đọc, và
     *   một khoá quên bật ROLE_LOCKED không được phép biến thành lỗ hổng.</li>
     * </ol>
     */
    public boolean canAccess(AcademyCourse course, LearnerAudience audience) {
        if (audience.systemAdmin()) return true;

        if (course.getAccessMode() == AcademyAccessMode.ROLE_LOCKED) {
            return matchesAny(course.getAudienceRoles(), audience.roles());
        }
        return !audience.external() || declares(course.getAudienceRoles(), ROLE_PARENT);
    }

    /**
     * Chặn ở ĐƯỜNG GHI: khoá {@code ROLE_LOCKED} mà không khai vai trò nào thì
     * không một ai học được.
     *
     * <p>WHY chặn lúc lưu chứ không "tự hiểu là mở"? → Suy diễn kiểu đó biến một
     * lỗi biên soạn thành khoá mở toang đúng vào lúc người biên soạn tin rằng
     * mình vừa khoá nó lại. Báo lỗi ngay ở form là chỗ duy nhất sửa được rẻ.</p>
     *
     * <p>Static vì đây là luật về CẶP {@code (accessMode, audienceRoles)}, không
     * cần biết người học là ai — cả nhánh admin lẫn nhánh tenant gọi chung.</p>
     */
    public static void validateAuthoring(AcademyAccessMode mode, String audienceRoles) {
        if (mode == AcademyAccessMode.ROLE_LOCKED && (audienceRoles == null || audienceRoles.isBlank())) {
            throw new BusinessException(
                    "Khoá giới hạn theo vai trò phải chọn ít nhất một vai trò được phép học.");
        }
    }

    /** true nếu CSV rỗng/null (khoá không kén ai) hoặc giao với {@code roles}. */
    private boolean matchesAny(String csv, Set<String> roles) {
        if (csv == null || csv.isBlank()) return false; // ROLE_LOCKED mà không khai ai → không ai vào
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(r -> !r.isEmpty())
                .anyMatch(r -> roles.stream().anyMatch(r::equalsIgnoreCase));
    }

    private boolean declares(String csv, String role) {
        if (csv == null || csv.isBlank()) return true; // không khai vai trò = dành cho tất cả
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .anyMatch(role::equalsIgnoreCase);
    }

    /**
     * WHY chỗ này được phép đọc {@code user.getRoles()} trong khi phần trên thì
     * không? → SYSTEM_ADMIN không có hồ sơ Partner/Staff/Teacher/Parent nào để
     * suy ra, và đây là phép kiểm "có chứa" trên cả tập chứ không phải
     * {@code findFirst()} trên tập không thứ tự, nên không dính bẫy tuỳ ý.
     */
    private boolean isSystemAdmin(Integer userId) {
        return userRepository.findById(userId)
                .map(User::getRoles)
                .map(roles -> roles.contains(UserRole.SYSTEM_ADMIN))
                .orElse(false);
    }
}
