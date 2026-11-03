package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmLeadAssignment;
import com.moovpark.moovparkbackend.repositories.CrmUserSettingsRepository;
import com.moovpark.moovparkbackend.models.CrmTerritoryRule;
import com.moovpark.moovparkbackend.models.StaffTerritory;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactSpecs;
import com.moovpark.moovparkbackend.repositories.CrmTerritoryRuleRepository;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.security.CrmAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Chia khách mới (chưa có người phụ trách) cho sales theo vùng.
 *
 * <ol>
 *   <li>Khớp quy tắc theo tỉnh thì chọn trong các sales của quy tắc đó (rồi quy tắc cả nước).</li>
 *   <li>Không khớp thì chọn trong các sales có vùng ở nước của khách.</li>
 *   <li>Trong nhóm đã chọn lấy người ÍT KHÁCH ĐANG MỞ nhất; bằng nhau thì id nhỏ hơn (kết quả tái lập được).</li>
 *   <li>Không có ai: để trống, khách vào hàng chờ của giám đốc.</li>
 * </ol>
 *
 * <p>WHY chỉ khách chưa gán: khách đã có người phụ trách giữ nguyên, nếu không một lần đồng bộ hay nhập file lại sẽ giật
 * khách khỏi tay sales đang chăm. Chỉ chạy khi {@code APP_CRM_SCOPE_ENABLED} bật: tắt thì hành vi cũ (khách để trống, ai
 * cũng thấy) được giữ nguyên.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmRoutingService {

    /** Trần một lần "chia lại" cho giám đốc, để một lần bấm không khoá bảng khách. */
    public static final int REROUTE_MAX = 1000;

    private static final String SALES = UserRole.SYSTEM_SALES.name();

    public record RouteResult(int routed, int stillUnassigned) {
    }

    private final CrmContactRepository contactRepository;
    private final CrmTerritoryRuleRepository ruleRepository;
    private final StaffTerritoryRepository territoryRepository;
    private final UserRepository userRepository;
    private final CrmAuditService auditService;
    private final CrmScopeService scopeService;
    private final CrmLeadConfig leadConfig;
    private final CrmUserSettingsRepository settingsRepository;
    private final CrmSlaService slaService;
    // ObjectProvider thay vì tiêm thẳng: CrmAssignmentService cũng gọi pick() ở đây, tiêm thẳng tạo vòng phụ thuộc.
    private final ObjectProvider<CrmAssignmentService> assignmentService;

    /**
     * Chia một khách vừa tạo. Gọi trong transaction tạo khách; sửa thẳng entity đang được quản lý nên không cần save lại.
     *
     * @return true nếu đã gán người
     */
    @Transactional
    public boolean routeNew(CrmContact contact) {
        if (!scopeService.enabled() || contact.getOwnerUserId() != null) {
            return false;
        }
        Integer owner = pick(contact.getCountry(), contact.getSubdivisionCode(), new HashMap<>());
        if (owner == null) {
            return false;
        }
        assign(contact, owner, null);
        return true;
    }

    /** Số khách duyệt tối đa trong một lần chia lại, kể cả khách không chia được: chặn lần bấm quét cả bảng. */
    static final int REROUTE_SCAN_MAX = 20_000;
    private static final int REROUTE_PAGE = 500;

    /**
     * Giám đốc chia lại khách chưa gán trong các nước mình quản (admin: mọi nước), tối đa {@link #REROUTE_MAX} khách ĐƯỢC
     * chia. Chạy được cả khi chưa bật {@code APP_CRM_SCOPE_ENABLED}: đó là thao tác chủ động của giám đốc, không phải chia
     * tự động.
     *
     * <p>WHY duyệt tiếp qua khách không chia được thay vì lấy 1.000 khách đầu rồi dừng: khách của nước chưa có sales nằm
     * ở đầu danh sách (id nhỏ) sẽ chặn mọi lần bấm sau, kể cả khi nước khác đã có sales. Kết quả "không chia được" của một
     * (nước, tỉnh) được nhớ trong lượt chạy nên các khách cùng nơi bị bỏ qua rất nhanh.</p>
     */
    @Transactional
    public RouteResult rerouteUnassigned(User actor, CrmScope scope) {
        if (!scope.admin() && !scope.manager()) {
            throw new ForbiddenException("Chỉ giám đốc nước hoặc admin được chia lại khách chưa gán");
        }
        Specification<CrmContact> unassigned = (root, query, cb) -> cb.isNull(root.get("ownerUserId"));
        // Phạm vi chia lại = nước mình quản, không phải nước mình "thấy": khi cờ phạm vi tắt, ai cũng thấy hết.
        Specification<CrmContact> managed = scope.admin() ? (root, query, cb) -> cb.conjunction()
                : (root, query, cb) -> root.get("country").in(scope.managerCountries());
        Map<Integer, Long> loads = new HashMap<>();
        Map<String, Set<Integer>> candidates = new HashMap<>();
        int routed = 0;
        int scanned = 0;
        int stillUnassigned = 0;
        int lastId = 0;
        while (routed < REROUTE_MAX && scanned < REROUTE_SCAN_MAX) {
            int after = lastId;
            List<CrmContact> page = contactRepository.findAll(
                    unassigned.and(managed).and((root, query, cb) -> cb.greaterThan(root.get("id"), after)),
                    PageRequest.of(0, REROUTE_PAGE, Sort.by("id"))).getContent();
            if (page.isEmpty()) {
                break;
            }
            for (CrmContact c : page) {
                lastId = c.getId();
                scanned++;
                Integer owner = routed < REROUTE_MAX ? pick(c.getCountry(), c.getSubdivisionCode(), loads, candidates) : null;
                if (owner != null) {
                    assign(c, owner, actor.getId());
                    routed++;
                } else {
                    stillUnassigned++;
                }
            }
        }
        return new RouteResult(routed, stillUnassigned);
    }

    private void assign(CrmContact contact, Integer owner, Integer actorUserId) {
        if (leadConfig.enabled()) {
            // Phase L: người được chia phải bấm Nhận trong hạn; CrmAssignmentService ghi PENDING, hạn và nhật ký ASSIGNED.
            String via = actorUserId == null ? CrmLeadAssignment.VIA_ROUTING : CrmLeadAssignment.VIA_MANAGER;
            assignmentService.getObject().offer(contact, owner, via, actorUserId, 1);
            return;
        }
        contact.setOwnerUserId(owner);
        contact.setOwnerAssignedAt(LocalDateTime.now());
        // Tắt Phase L: gán là có chủ ngay. Ghi ACCEPTED để bật cờ sau này không thấy khách "chưa nhận" ma.
        contact.setAssignmentStatus(CrmLeadAssignment.ACCEPTED);
        slaService.startOn(contact, contact.getOwnerAssignedAt());
        auditService.record(CrmAuditService.ROUTED, actorUserId, contact.getId(), null,
                Map.of("toUserId", owner, "country", String.valueOf(contact.getCountry())));
        contactRepository.save(contact);
    }

    /**
     * Chọn người cho (nước, tỉnh).
     *
     * @param loads số khách đang mở đã biết của từng người, được cập nhật tại chỗ: một lượt chia hàng loạt vì thế tản đều
     *              thay vì dồn hết vào người ít việc nhất lúc bắt đầu
     * @return id người được chọn, hoặc null nếu không có ai đủ điều kiện
     */
    Integer pick(String country, String subdivisionCode, Map<Integer, Long> loads) {
        return pick(country, subdivisionCode, loads, new HashMap<>());
    }

    /**
     * @param candidateCache người đủ điều kiện theo (nước, tỉnh), dùng chung trong một lượt chia hàng loạt: không có cache
     *                       thì mỗi khách tốn 3-4 truy vấn (quy tắc, vùng, tài khoản)
     */
    Integer pick(String country, String subdivisionCode, Map<Integer, Long> loads, Map<String, Set<Integer>> candidateCache) {
        return pick(country, subdivisionCode, loads, candidateCache, Set.of());
    }

    /**
     * @param excluded người không được chọn (đã từ chối hoặc để quá hạn lead này trong chuỗi tự chia lại)
     *
     * <p>Khi Phase L bật còn bỏ người đang vắng mặt và người đã đạt trần khách mở. WHY lọc sau bộ nhớ đệm ứng viên: vắng
     * mặt và tải thay đổi từng phút, còn tập ứng viên theo vùng thì ổn định nên mới đáng nhớ đệm.</p>
     */
    Integer pick(String country, String subdivisionCode, Map<Integer, Long> loads, Map<String, Set<Integer>> candidateCache,
                 Set<Integer> excluded) {
        if (country == null) {
            return null;
        }
        Set<Integer> candidates = candidateCache.computeIfAbsent(country + "|" + subdivisionCode, k -> {
            // Lọc tài khoản khoá TRƯỚC khi quyết định có rơi xuống bước 2 không: quy tắc trỏ toàn tới người đã khoá thì phải
            // chia theo sales của nước, không để khách chờ vô thời hạn.
            Set<Integer> byRule = activeOwners(candidatesFromRules(country, subdivisionCode));
            return byRule.isEmpty() ? activeOwners(salesOfCountry(country)) : byRule;
        });
        Set<Integer> pool = new LinkedHashSet<>(candidates);
        pool.removeAll(excluded);
        if (leadConfig.enabled() && !pool.isEmpty()) {
            // Người vắng mặt: một truy vấn cho cả lượt chia (nhớ trong cùng bộ nhớ đệm với ứng viên), không một truy vấn mỗi khách.
            pool.removeAll(awayCache(candidateCache));
        }
        if (pool.isEmpty()) {
            return null;
        }
        Set<Integer> unknown = new LinkedHashSet<>(pool);
        unknown.removeAll(loads.keySet());
        if (!unknown.isEmpty()) {
            unknown.forEach(id -> loads.put(id, 0L));
            contactRepository.openLoadByOwner(unknown).forEach(l -> loads.put(l.getOwnerUserId(), l.getOpen()));
        }
        int cap = leadConfig.maxOpenPerRep();
        if (leadConfig.enabled() && cap > 0) {
            pool.removeIf(id -> loads.get(id) >= cap);
            if (pool.isEmpty()) {
                return null;
            }
        }
        Integer chosen = pool.stream()
                .min((a, b) -> {
                    int byLoad = Long.compare(loads.get(a), loads.get(b));
                    return byLoad != 0 ? byLoad : Integer.compare(a, b);
                }).orElse(null);
        if (chosen != null) {
            loads.merge(chosen, 1L, Long::sum);
        }
        return chosen;
    }

    private static final String AWAY_KEY = "__away__";

    private Set<Integer> awayCache(Map<String, Set<Integer>> cache) {
        return cache.computeIfAbsent(AWAY_KEY, k -> new LinkedHashSet<>(settingsRepository.awayUserIds(LocalDateTime.now())));
    }

    private Set<Integer> candidatesFromRules(String country, String subdivisionCode) {
        List<CrmTerritoryRule> rules = ruleRepository.findByCountry(country);
        Set<Integer> matched = new LinkedHashSet<>();
        if (subdivisionCode != null) {
            rules.stream().filter(r -> subdivisionCode.equals(r.getSubdivisionCode())).forEach(r -> matched.add(r.getUserId()));
        }
        if (matched.isEmpty()) {
            rules.stream().filter(r -> r.getSubdivisionCode() == null).forEach(r -> matched.add(r.getUserId()));
        }
        return matched;
    }

    private Set<Integer> salesOfCountry(String country) {
        Set<Integer> ids = new LinkedHashSet<>();
        for (StaffTerritory t : territoryRepository.findByCountryAndRole(country, SALES)) {
            ids.add(Math.toIntExact(t.getUserId()));
        }
        return ids;
    }

    /** Bỏ tài khoản đã khoá hoặc không còn được làm người phụ trách. */
    private Set<Integer> activeOwners(Set<Integer> ids) {
        if (ids.isEmpty()) {
            return Set.of();
        }
        Set<Integer> ok = new LinkedHashSet<>();
        userRepository.findAllById(ids).stream().filter(CrmAccess::canOwn).forEach(u -> ok.add(u.getId()));
        return ok;
    }
}
