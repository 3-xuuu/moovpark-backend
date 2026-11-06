package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.response.CrmScopeResponses.CountryOverview;
import com.moovpark.moovparkbackend.dto.response.CrmScopeResponses.RuleView;
import com.moovpark.moovparkbackend.dto.response.CrmScopeResponses.SubdivisionView;
import com.moovpark.moovparkbackend.dto.response.CrmScopeResponses.TeamMap;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmAccessGuard;
import com.moovpark.moovparkbackend.services.crm.CrmTeamMapService;
import com.moovpark.moovparkbackend.services.crm.CrmTerritoryRuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Quy tắc chia vùng, danh mục tỉnh/thành và sơ đồ đội ngũ. Quy tắc: admin sửa mọi nước, giám đốc sửa nước mình (kiểm ở
 * service theo {@code CrmScope}); sơ đồ đội ngũ chỉ admin.
 */
@RestController
@RequestMapping("/api/admin/crm")
@RequiredArgsConstructor
@Tag(name = "CRM email", description = "Quy tắc chia vùng và sơ đồ đội ngũ")
public class AdminCrmTerritoryController {

    private final CrmTerritoryRuleService ruleService;
    private final CrmTeamMapService teamMapService;
    private final CrmAccessGuard guard;

    public record AddRuleRequest(@NotBlank String country, String subdivisionCode, String postalPrefix, @NotNull Integer userId) {
    }

    @Operation(summary = "[GĐ] Quy tắc chia vùng của các nước tôi quản")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/territory-rules")
    public List<RuleView> rules(@AuthenticationPrincipal User user, @RequestParam(required = false) String country) {
        return ruleService.list(guard.scopeOf(user), country);
    }

    @Operation(summary = "[GĐ] Thêm quy tắc: khách ở (nước, tỉnh) chia cho sales này")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/territory-rules")
    public ResponseEntity<RuleView> addRule(@AuthenticationPrincipal User user, @Valid @RequestBody AddRuleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ruleService.add(user, guard.scopeOf(user), request.country(),
                request.subdivisionCode(), request.postalPrefix(), request.userId()));
    }

    @Operation(summary = "[GĐ] Xoá một quy tắc chia vùng")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @DeleteMapping("/territory-rules/{id}")
    public ResponseEntity<Void> removeRule(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        ruleService.remove(guard.scopeOf(user), id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[GĐ] Từng nước tôi quản: khách chưa gán, số sales, số quy tắc, tỉnh chưa có quy tắc")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/territory-rules/overview")
    public List<CountryOverview> overview(@AuthenticationPrincipal User user) {
        return ruleService.overview(guard.scopeOf(user));
    }

    @Operation(summary = "[CRM] Danh mục tỉnh/thành của một nước (để chọn trong quy tắc vùng)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/subdivisions")
    public List<SubdivisionView> subdivisions(@RequestParam String country) {
        return ruleService.subdivisionsOf(country);
    }

    @Operation(summary = "[ADMIN] Sơ đồ đội ngũ: khu vực → nước → giám đốc → sales (kèm tỉnh), marketing, kế toán, kèm cảnh báo chỗ trống")
    @PreAuthorize(CrmAccess.ADMIN)
    @GetMapping("/team-map")
    public TeamMap teamMap() {
        return teamMapService.build();
    }
}
