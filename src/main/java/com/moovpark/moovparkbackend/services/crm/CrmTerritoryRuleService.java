package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmScopeResponses.CountryOverview;
import com.moovpark.moovparkbackend.dto.response.CrmScopeResponses.RuleView;
import com.moovpark.moovparkbackend.dto.response.CrmScopeResponses.SubdivisionView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmTerritoryRule;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmTerritoryRuleRepository;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Quy tắc chia vùng cho sales (nước, tỉnh → người). Admin sửa mọi nước; giám đốc chỉ sửa nước của mình.
 *
 * <p>WHY quy tắc phải trỏ tới người ĐÃ có vùng sales ở nước đó: quy tắc cho người không có vùng sẽ chia khách cho một
 * người mà {@code CrmScopeService} không cho thấy kho chưa gán của nước đó, và khách biến mất khỏi mắt mọi người.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmTerritoryRuleService {

    private static final String SALES = UserRole.SYSTEM_SALES.name();

    private final CrmTerritoryRuleRepository ruleRepository;
    private final StaffTerritoryRepository territoryRepository;
    private final UserRepository userRepository;
    private final CrmContactRepository contactRepository;
    private final CrmSubdivisions subdivisions;

    /** Quy tắc của các nước người xem được quản; lọc thêm theo nước nếu có. */
    @Transactional(readOnly = true)
    public List<RuleView> list(CrmScope scope, String country) {
        String cc = normalizeCountry(country);
        List<CrmTerritoryRule> rules = new ArrayList<>(cc == null ? ruleRepository.findAll() : ruleRepository.findByCountry(cc));
        rules.removeIf(r -> !scope.canReassignIn(r.getCountry()));
        rules.sort((a, b) -> {
            int byCountry = a.getCountry().compareTo(b.getCountry());
            return byCountry != 0 ? byCountry : Integer.compare(a.getId(), b.getId());
        });
        Map<Integer, String> names = names(rules.stream().map(CrmTerritoryRule::getUserId).toList());
        return rules.stream().map(r -> view(r, names)).toList();
    }

    @Transactional
    public RuleView add(User actor, CrmScope scope, String country, String subdivisionCode, String postalPrefix, Integer userId) {
        String cc = normalizeCountry(country);
        if (cc == null) {
            throw new BusinessException("CRM_RULE_COUNTRY_INVALID", "Nước phải là mã ISO-2, ví dụ VN");
        }
        requireManages(scope, cc);
        String sub = blankToNull(subdivisionCode);
        if (sub != null) {
            sub = sub.trim().toUpperCase(Locale.ROOT);
            if (!subdivisions.exists(cc, sub)) {
                throw new BusinessException("CRM_RULE_SUBDIVISION_INVALID", "Mã tỉnh/thành không có trong danh mục của nước " + cc);
            }
        }
        String postal = blankToNull(postalPrefix);
        if (!territoryRepository.existsByUserIdAndCountryAndRole(userId.longValue(), cc, SALES)) {
            throw new BusinessException("CRM_RULE_USER_NO_TERRITORY",
                    "Người này chưa có vùng sales ở nước " + cc + ". Gán vùng ở màn Phân vùng nhân sự trước");
        }
        User assignee = userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng " + userId));
        if (!assignee.isEnabled()) {
            throw new BusinessException("CRM_RULE_USER_LOCKED", "Tài khoản này đã bị khoá");
        }
        String subFinal = sub;
        var duplicate = ruleRepository.findByCountry(cc).stream().filter(r -> Objects.equals(r.getSubdivisionCode(), subFinal)
                && Objects.equals(r.getPostalPrefix(), postal) && r.getUserId().equals(userId)).findFirst();
        CrmTerritoryRule rule = duplicate.orElseGet(() -> ruleRepository.save(CrmTerritoryRule.builder().country(cc)
                .subdivisionCode(subFinal).postalPrefix(postal).userId(userId).createdByUserId(actor.getId())
                .createdAt(LocalDateTime.now()).build()));
        return view(rule, names(List.of(userId)));
    }

    @Transactional
    public void remove(CrmScope scope, Integer ruleId) {
        CrmTerritoryRule rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy quy tắc " + ruleId));
        requireManages(scope, rule.getCountry());
        ruleRepository.delete(rule);
    }

    /** Tình hình từng nước người xem quản: khách chưa gán, số sales, số quy tắc, tỉnh chưa có quy tắc nào. */
    @Transactional(readOnly = true)
    public List<CountryOverview> overview(CrmScope scope) {
        Set<String> countries = new TreeSet<>();
        territoryRepository.findByRole(SALES).forEach(t -> countries.add(t.getCountry()));
        ruleRepository.findAll().forEach(r -> countries.add(r.getCountry()));
        // Nước người xem làm giám đốc luôn hiện, kể cả khi chưa có sales hay quy tắc nào (giám đốc marketing chỉ có dòng marketing).
        countries.addAll(scope.managerCountries());
        countries.removeIf(c -> !scope.canReassignIn(c));

        List<CountryOverview> out = new ArrayList<>();
        for (String cc : countries) {
            Specification<CrmContact> unassigned = (root, q, cb) -> cb.and(cb.equal(root.get("country"), cc), cb.isNull(root.get("ownerUserId")));
            long open = contactRepository.count(unassigned);
            Set<Long> sales = new LinkedHashSet<>();
            territoryRepository.findByCountryAndRole(cc, SALES).forEach(t -> sales.add(t.getUserId()));
            List<CrmTerritoryRule> rules = ruleRepository.findByCountry(cc);
            out.add(new CountryOverview(cc, open, sales.size(), rules.size(), uncovered(cc, rules)));
        }
        return out;
    }

    /** Tỉnh chưa có quy tắc riêng. Rỗng khi nước chưa có quy tắc nào (cả nước chia chung) hoặc có quy tắc cả nước. */
    List<SubdivisionView> uncovered(String country, List<CrmTerritoryRule> rules) {
        if (rules.isEmpty() || rules.stream().anyMatch(r -> r.getSubdivisionCode() == null)) {
            return List.of();
        }
        Set<String> covered = new LinkedHashSet<>();
        for (CrmTerritoryRule r : rules) covered.add(r.getSubdivisionCode());
        return subdivisions.list(country).stream().filter(e -> !covered.contains(e.getKey()))
                .map(e -> new SubdivisionView(e.getKey(), e.getValue())).toList();
    }

    public List<SubdivisionView> subdivisionsOf(String country) {
        String cc = normalizeCountry(country);
        return cc == null ? List.of() : subdivisions.list(cc).stream().map(e -> new SubdivisionView(e.getKey(), e.getValue())).toList();
    }

    private void requireManages(CrmScope scope, String country) {
        if (!scope.canReassignIn(country)) {
            throw new ForbiddenException("Chỉ admin hoặc giám đốc nước " + country + " được sửa quy tắc vùng của nước này");
        }
    }

    private RuleView view(CrmTerritoryRule r, Map<Integer, String> names) {
        String subName = r.getSubdivisionCode() == null ? null : subdivisions.nameOf(r.getCountry(), r.getSubdivisionCode());
        return new RuleView(r.getId(), r.getCountry(), r.getSubdivisionCode(), subName, r.getPostalPrefix(), r.getUserId(),
                names.get(r.getUserId()));
    }

    private Map<Integer, String> names(List<Integer> userIds) {
        Map<Integer, String> out = new HashMap<>();
        userRepository.findAllById(userIds.stream().distinct().toList()).forEach(u -> out.put(u.getId(), u.getFullName()));
        return out;
    }

    private static String normalizeCountry(String country) {
        return CrmMarkets.normalize(country);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
