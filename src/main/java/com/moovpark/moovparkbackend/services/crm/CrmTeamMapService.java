package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmScopeResponses.SalesRef;
import com.moovpark.moovparkbackend.dto.response.CrmScopeResponses.StaffRef;
import com.moovpark.moovparkbackend.dto.response.CrmScopeResponses.TeamCountry;
import com.moovpark.moovparkbackend.dto.response.CrmScopeResponses.TeamMap;
import com.moovpark.moovparkbackend.dto.response.CrmScopeResponses.TeamRegion;
import com.moovpark.moovparkbackend.models.CrmTerritoryRule;
import com.moovpark.moovparkbackend.models.StaffTerritory;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmTerritoryRuleRepository;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Sơ đồ đội ngũ: khu vực → nước → giám đốc → sales (kèm tỉnh), marketing, kế toán, và cảnh báo chỗ trống để admin biết nơi
 * khách sẽ không có người nhận: nước chưa có giám đốc, nước chưa có sales, tỉnh chưa có quy tắc, sales chưa có vùng.
 */
@Service
@RequiredArgsConstructor
public class CrmTeamMapService {

    public static final String NO_MANAGER = "NO_MANAGER";
    public static final String NO_SALES = "NO_SALES";
    public static final String SUBDIVISIONS_UNCOVERED = "SUBDIVISIONS_UNCOVERED";
    private static final String OTHER_REGION = "OTHER";

    private final StaffTerritoryRepository territoryRepository;
    private final CrmTerritoryRuleRepository ruleRepository;
    private final UserRepository userRepository;
    private final CrmMarkets markets;
    private final CrmTerritoryRuleService ruleService;

    @Transactional(readOnly = true)
    public TeamMap build() {
        List<StaffTerritory> territories = territoryRepository.findAll();
        List<CrmTerritoryRule> rules = ruleRepository.findAll();

        Set<Integer> userIds = new LinkedHashSet<>();
        territories.forEach(t -> userIds.add(Math.toIntExact(t.getUserId())));
        rules.forEach(r -> userIds.add(r.getUserId()));
        Map<Integer, User> users = new HashMap<>();
        userRepository.findAllById(userIds).forEach(u -> users.put(u.getId(), u));

        // Nước: mọi nước có thị trường, nằm trong một khu vực, hoặc có người được gán vùng.
        Set<String> countries = new TreeSet<>();
        markets.configuredMarkets().forEach(m -> countries.add(m.country()));
        markets.regions().values().forEach(countries::addAll);
        territories.forEach(t -> countries.add(t.getCountry()));

        Map<String, TeamCountry> byCountry = new LinkedHashMap<>();
        Map<String, Integer> warningCounts = new TreeMap<>();
        for (String cc : countries) {
            TeamCountry tc = country(cc, territories, rules, users);
            byCountry.put(cc, tc);
            tc.warnings().forEach(w -> warningCounts.merge(w, 1, Integer::sum));
        }

        List<TeamRegion> regions = new ArrayList<>();
        Set<String> placed = new LinkedHashSet<>();
        new TreeMap<>(markets.regions()).forEach((region, ccs) -> {
            List<TeamCountry> list = ccs.stream().filter(byCountry::containsKey).map(byCountry::get).toList();
            placed.addAll(ccs);
            regions.add(new TeamRegion(region, list));
        });
        List<TeamCountry> rest = byCountry.entrySet().stream().filter(e -> !placed.contains(e.getKey())).map(Map.Entry::getValue).toList();
        if (!rest.isEmpty()) regions.add(new TeamRegion(OTHER_REGION, rest));

        // Sales còn hoạt động mà không có vùng sales nào: không nhận được khách chưa gán và chỉ thấy khách của mình.
        Set<Long> salesWithTerritory = new LinkedHashSet<>();
        territories.stream().filter(t -> UserRole.SYSTEM_SALES.name().equals(t.getRole())).forEach(t -> salesWithTerritory.add(t.getUserId()));
        List<StaffRef> orphan = userRepository.findByRole(UserRole.SYSTEM_SALES).stream()
                .filter(User::isEnabled).filter(u -> !salesWithTerritory.contains(u.getId().longValue()))
                .map(u -> new StaffRef(u.getId(), u.getFullName()))
                .sorted(Comparator.comparing(r -> r.fullName() == null ? "" : r.fullName(), String.CASE_INSENSITIVE_ORDER)).toList();
        if (!orphan.isEmpty()) warningCounts.put("SALES_WITHOUT_TERRITORY", orphan.size());
        return new TeamMap(regions, orphan, warningCounts);
    }

    private TeamCountry country(String cc, List<StaffTerritory> territories, List<CrmTerritoryRule> rules, Map<Integer, User> users) {
        List<StaffRef> managers = new ArrayList<>();
        List<StaffRef> marketing = new ArrayList<>();
        List<StaffRef> accountants = new ArrayList<>();
        List<SalesRef> sales = new ArrayList<>();
        List<CrmTerritoryRule> countryRules = rules.stream().filter(r -> cc.equals(r.getCountry())).toList();

        for (StaffTerritory t : territories) {
            if (!cc.equals(t.getCountry())) continue;
            User u = users.get(Math.toIntExact(t.getUserId()));
            if (u == null || !u.isEnabled()) continue;
            StaffRef ref = new StaffRef(u.getId(), u.getFullName());
            if (t.isManager()) managers.add(ref);
            switch (t.getRole()) {
                case "SYSTEM_MARKETING" -> marketing.add(ref);
                case "SYSTEM_ACCOUNTANT" -> accountants.add(ref);
                case "SYSTEM_SALES" -> {
                    List<String> subs = countryRules.stream().filter(r -> r.getUserId().equals(u.getId()) && r.getSubdivisionCode() != null)
                            .map(CrmTerritoryRule::getSubdivisionCode).distinct().sorted().toList();
                    boolean whole = countryRules.stream().anyMatch(r -> r.getUserId().equals(u.getId()) && r.getSubdivisionCode() == null)
                            || countryRules.isEmpty();
                    sales.add(new SalesRef(u.getId(), u.getFullName(), subs, whole));
                }
                default -> { }
            }
        }
        List<String> warnings = new ArrayList<>();
        if (managers.isEmpty()) warnings.add(NO_MANAGER);
        if (sales.isEmpty()) warnings.add(NO_SALES);
        if (!ruleService.uncovered(cc, countryRules).isEmpty()) warnings.add(SUBDIVISIONS_UNCOVERED);
        return new TeamCountry(cc, dedupe(managers), sales, dedupe(marketing), dedupe(accountants), warnings);
    }

    private static List<StaffRef> dedupe(List<StaffRef> refs) {
        return refs.stream().collect(java.util.stream.Collectors.toMap(StaffRef::id, r -> r, (a, b) -> a, LinkedHashMap::new))
                .values().stream().toList();
    }
}
