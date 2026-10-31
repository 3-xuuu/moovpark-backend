package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.config.CrmProperties;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CrmConfigView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CrmLimits;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CrmMeView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CrmUserView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.StageInfo;
import com.moovpark.moovparkbackend.dto.request.CrmRequests;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.security.CrmAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Siêu dữ liệu cho web: cấu hình, người đang đăng nhập, danh bạ nhân viên CRM.
 *
 * <p>WHY có endpoint riêng thay vì để web tự chép hằng số: các con số này (xác suất giai đoạn, số ngày nguội, hạn mức,
 * múi giờ) phải GIỐNG HỆT giữa backend và mọi màn hình. Web chép lại thì lệch ngay lần đổi đầu tiên. Và web quyết định
 * hiện nút nào dựa trên {@code /me}, nên người dùng không bấm một nút rồi nhận 403.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmMetaService {

    private static final List<UserRole> CRM_ROLES = List.of(UserRole.SYSTEM_ADMIN, UserRole.SYSTEM_SALES, UserRole.SYSTEM_MARKETING);

    private final CrmProperties properties;
    private final CrmBusinessCalendar calendar;
    private final CrmRevealService revealService;
    private final UserRepository userRepository;

    public CrmConfigView config() {
        List<StageInfo> stages = Arrays.stream(CrmStage.values())
                .map(s -> new StageInfo(s, s.probability(), s.rottingDays(), s.isClosed())).toList();
        CrmProperties.Meta meta = properties.meta();
        return new CrmConfigView(calendar.zone().getId(), stages, List.copyOf(meta.lostReasons()),
                List.copyOf(meta.callOutcomes()), meta.undoSeconds(),
                new CrmLimits(CrmCampaignService.MAX_RECIPIENTS, revealService.dailyLimit(),
                        CrmRequests.BULK_MAX_IDS, CrmContactService.MAX_PAGE_SIZE),
                features());
    }

    /**
     * Cờ tính năng. Tính năng của các phase sau để {@code false} cho tới khi backend của nó sẵn sàng; web dùng cờ này để
     * quyết định hiện màn hình mới hay giữ màn hình cũ.
     */
    private static Map<String, Boolean> features() {
        Map<String, Boolean> f = new LinkedHashMap<>();
        // Đã có ở backend.
        f.put("consent", true);
        f.put("reveal", true);
        f.put("mergePatch", true);
        f.put("conflictCheck", true);
        f.put("campaignResume", true);
        f.put("campaignHealthLevels", true);
        // Chưa có: bật khi phase tương ứng xong.
        for (String later : List.of("today", "inbox", "composer", "quickLog", "contactRecord", "pipelineV2",
                "contactsTableV2", "templatesV2", "campaignsV2", "reports", "sequences", "export")) {
            f.put(later, false);
        }
        return f;
    }

    public CrmMeView me(User user) {
        return new CrmMeView(user.getId(), user.getFullName(), crmRolesOf(user), CrmAccess.canViewTeam(user),
                CrmAccess.canReveal(user), CrmAccess.canExport(user), CrmAccess.canResume(user),
                CrmAccess.canGrantConsent(user), CrmAccess.canOwn(user));
    }

    /** Nhân viên CRM đang hoạt động, sắp theo tên. Không trả email hay thông tin liên hệ riêng. */
    @Transactional(readOnly = true)
    public List<CrmUserView> users() {
        Map<Integer, User> byId = new TreeMap<>();
        for (UserRole role : CRM_ROLES) {
            userRepository.findByRole(role).stream().filter(User::isEnabled).forEach(u -> byId.putIfAbsent(u.getId(), u));
        }
        return byId.values().stream()
                .map(u -> new CrmUserView(u.getId(), u.getFullName(), crmRolesOf(u), CrmAccess.canOwn(u)))
                .sorted(Comparator.comparing(v -> v.fullName() == null ? "" : v.fullName(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static List<String> crmRolesOf(User user) {
        return CRM_ROLES.stream().filter(r -> user.getRoles().contains(r)).map(Enum::name).toList();
    }
}
