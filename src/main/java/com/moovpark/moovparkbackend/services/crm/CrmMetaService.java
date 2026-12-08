package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.config.CrmProperties;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CrmConfigView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CrmLimits;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CrmMeView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CrmUserView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.StageInfo;
import com.moovpark.moovparkbackend.dto.response.CrmScopeResponses;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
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
import java.util.Set;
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
    private final CrmMarkets markets;
    private final CrmScopeService scopeService;
    private final StaffTerritoryRepository territoryRepository;
    private final CrmLeadConfig leadConfig;
    private final CrmViewerZone viewerZone;
    private final CrmFormConfig formConfig;
    private final CrmSequenceConfig sequenceConfig;
    private final CrmCommissionService commissionService;
    private final com.moovpark.moovparkbackend.services.PlatformSettingsService platformSettings;
    @org.springframework.beans.factory.annotation.Value("${app.crm.zalo.enabled:false}")
    private boolean zaloEnabled;
    @org.springframework.beans.factory.annotation.Value("${app.crm.suggestions.enabled:true}")
    private boolean suggestionsEnabled;
    @org.springframework.beans.factory.annotation.Value("${app.crm.notifications.external.enabled:false}")
    private boolean externalNotificationsEnabled;
    @org.springframework.beans.factory.annotation.Value("${app.crm.push.enabled:false}")
    private boolean pushEnabled;
    @org.springframework.beans.factory.annotation.Value("${app.crm.linkedin.enabled:false}")
    private boolean linkedInEnabled;

    @org.springframework.beans.factory.annotation.Value("${app.crm.sla.enabled:true}")
    private boolean slaEnabled;

    public CrmConfigView config() {
        List<StageInfo> stages = Arrays.stream(CrmStage.values())
                .map(s -> new StageInfo(s, s.probability(), s.rottingDays(), s.isClosed())).toList();
        CrmProperties.Meta meta = properties.meta();
        return new CrmConfigView(calendar.zone().getId(), stages, List.copyOf(meta.lostReasons()),
                List.copyOf(meta.callOutcomes()), meta.undoSeconds(),
                new CrmLimits(CrmCampaignService.MAX_RECIPIENTS, revealService.dailyLimit(),
                        CrmRequests.BULK_MAX_IDS, CrmContactService.MAX_PAGE_SIZE),
                features(), markets.defaultCountry(), marketViews(), markets.regions(),
                markets.gdprCountries().stream().sorted().toList());
    }

    private List<CrmScopeResponses.MarketView> marketViews() {
        return markets.configuredMarkets().stream().map(m -> new CrmScopeResponses.MarketView(m.country(),
                m.calendar().zone().getId(), m.calendar().workStart().toString(), m.calendar().workEnd().toString(),
                m.slaHours(), m.locale(), m.gdpr(), m.configured())).toList();
    }

    /**
     * Cờ tính năng. Tính năng của các phase sau để {@code false} cho tới khi backend của nó sẵn sàng; web dùng cờ này để
     * quyết định hiện màn hình mới hay giữ màn hình cũ.
     */
    private Map<String, Boolean> features() {
        Map<String, Boolean> f = new LinkedHashMap<>();
        // Đã có ở backend.
        f.put("consent", true);
        f.put("reveal", true);
        f.put("mergePatch", true);
        f.put("conflictCheck", true);
        f.put("campaignResume", true);
        f.put("campaignHealthLevels", true);
        f.put("territories", true);
        f.put("gdpr", true);
        // Phase B/4: phễu theo deal (Kanban | Bảng), hàng loạt, xuất CSV. Web tắt thì giữ phễu cũ theo khách.
        f.put("deals", true);
        // Phase C: SLA phản hồi, nhãn và bộ lọc quá hạn. Tắt job thì web cũng ẩn.
        f.put("sla", slaEnabled);
        // Phạm vi dữ liệu theo vùng đã bật trên máy chủ này chưa (APP_CRM_SCOPE_ENABLED).
        f.put("scope", scopeService.enabled());
        // Phase L: nhận / từ chối / chuyển lead, Điều phối lead, chuông thông báo (APP_CRM_LEADS_ENABLED).
        f.put("leads", leadConfig.enabled());
        // Phase Z: Zalo OA vào Hộp thư (APP_CRM_ZALO_ENABLED). CHƯA kiểm với Zalo thật.
        f.put("zalo", zaloEnabled);
        // Phase E2: WhatsApp Cloud API vào Hộp thư (APP_CRM_WHATSAPP_ENABLED).
        f.put("whatsapp", properties.whatsapp().enabled());
        // Phase E1: Lead Ads page Moov đổ vào CRM (APP_CRM_META_ENABLED).
        f.put("metaLeads", properties.meta().enabled());
        // Phase 6: đủ 6 endpoint pipeline/funnel/activity/campaigns/response-time/lost-reasons.
        f.put("reports", true);
        // Phase E3: gợi ý up-sell/cross-sell từ dữ liệu MoovOS + quota (APP_CRM_SUGGESTIONS_ENABLED).
        f.put("suggestions", suggestionsEnabled);
        // Phase E4: đẩy thông báo quan trọng ra Slack/Teams (APP_CRM_EXTERNAL_NOTIFICATIONS_ENABLED).
        f.put("externalNotifications", externalNotificationsEnabled);
        // Phase E4: Web Push trên trình duyệt (APP_CRM_PUSH_ENABLED).
        f.put("push", pushEnabled);
        // Phase F: form công khai vào CRM (APP_CRM_FORMS_ENABLED). Web hiện menu "Form" khi bật.
        f.put("forms", formConfig.enabledByConfig());
        // Phase F2: chế độ sự kiện của form (APP_CRM_FORM_EVENTS_ENABLED): số chỗ, vé, thư .ics, nhắc, check-in.
        f.put("formEvents", formConfig.eventsEnabledByConfig());
        // Phase E5: LinkedIn Lead Gen (APP_CRM_LINKEDIN_ENABLED).
        f.put("linkedinLeads", linkedInEnabled);
        // Phase 7: chuỗi MANUAL (7a) và bước tự động gửi thư (7b) bật độc lập; web ẩn phần chưa bật.
        f.put("sequences", sequenceConfig.enabled());
        f.put("sequenceAutoEmail", sequenceConfig.autoEmail());
        // Hoa hồng sales (APP_CRM_COMMISSION_ENABLED): web hiện "Doanh thu của tôi" và bảng % khi bật.
        f.put("commission", commissionService.enabled());
        // Chưa có: bật khi phase tương ứng xong.
        // Phase 2: Hôm nay, log nhanh, Hộp thư, soạn thư (hoàn tác, hẹn giờ, trả lời trong luồng).
        for (String ready : List.of("today", "quickLog", "inbox", "composer")) {
            f.put(ready, true);
        }
        for (String later : List.of("contactRecord", "pipelineV2",
                "contactsTableV2", "templatesV2", "campaignsV2", "export")) {
            f.put(later, false);
        }
        return platformSettings.applyOverrides(f);
    }

    public CrmMeView me(User user) {
        CrmScope scope = scopeService.of(user);
        var view = new CrmScopeResponses.CrmScopeView(scope.level().name(), scope.countries().stream().sorted().toList(),
                scope.manager(), scope.coverage().stream()
                        .map(c -> new CrmScopeResponses.CoverageView(c.country(), c.subdivisionCode())).toList(),
                scopeService.enabled(), scope.managerCountries().stream().sorted().toList());
        return new CrmMeView(user.getId(), user.getFullName(), crmRolesOf(user), CrmAccess.canViewTeam(user),
                CrmAccess.canReveal(user), CrmAccess.canExport(user), CrmAccess.canResume(user),
                CrmAccess.canGrantConsent(user), CrmAccess.canOwn(user), view, viewerZone.zoneOf(user).getId());
    }

    /** Nhân viên CRM đang hoạt động, sắp theo tên. Không trả email hay thông tin liên hệ riêng. */
    @Transactional(readOnly = true)
    public List<CrmUserView> users() {
        return users(null);
    }

    /**
     * @param country chỉ lấy người có vùng ở nước này (và admin, vốn không bị giới hạn nước). Null = mọi nhân viên CRM.
     *                WHY: danh sách chọn người phụ trách chỉ nên hiện người cùng nước với khách.
     */
    @Transactional(readOnly = true)
    public List<CrmUserView> users(String country) {
        Map<Integer, User> byId = new TreeMap<>();
        for (UserRole role : CRM_ROLES) {
            userRepository.findByRole(role).stream().filter(User::isEnabled).forEach(u -> byId.putIfAbsent(u.getId(), u));
        }
        String cc = country == null || country.isBlank() ? null : country.trim().toUpperCase(java.util.Locale.ROOT);
        if (cc != null) {
            Set<Long> inCountry = territoryRepository.findAll().stream().filter(t -> cc.equals(t.getCountry()))
                    .map(t -> t.getUserId()).collect(java.util.stream.Collectors.toSet());
            byId.values().removeIf(u -> !u.getRoles().contains(UserRole.SYSTEM_ADMIN) && !inCountry.contains(u.getId().longValue()));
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
