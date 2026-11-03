package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.response.CrmPipelineResponses.DealRow;
import com.moovpark.moovparkbackend.dto.response.CrmPipelineResponses.PipelineSummary;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.PageResult;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmAccessGuard;
import com.moovpark.moovparkbackend.services.crm.CrmPipelineService;
import com.moovpark.moovparkbackend.services.crm.CrmPipelineService.DealFilter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

/** Phễu deal (Phase 4): tóm tắt theo giai đoạn và bảng deal. Chỉ đọc; đổi giai đoạn ở {@code AdminCrmAccountController}. */
@RestController
@RequestMapping("/api/admin/crm")
@RequiredArgsConstructor
@Tag(name = "CRM pipeline", description = "Phễu deal: tóm tắt và bảng — nội bộ Moov")
public class AdminCrmPipelineController {

    private final CrmPipelineService pipelineService;
    private final CrmAccessGuard guard;

    private static DealFilter filterOf(Set<CrmStage> stages, Integer ownerId, boolean mine, boolean unassigned, Set<String> countries,
                                       boolean rotting, boolean noNextStep, String q, boolean slaBreached) {
        return new DealFilter(stages, ownerId, mine, unassigned, com.moovpark.moovparkbackend.services.crm.CrmCountries.parseFilter(countries),
                rotting, noNextStep, q, slaBreached);
    }

    @Operation(summary = "Tóm tắt phễu: số deal, tiền theo loại tiền, trọng số, nguội, chưa có bước tiếp theo — theo giai đoạn")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/pipeline/summary")
    public ResponseEntity<PipelineSummary> summary(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer ownerId,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(defaultValue = "false") boolean unassigned,
            @RequestParam(required = false) Set<String> country,
            @RequestParam(defaultValue = "false") boolean rotting,
            @RequestParam(defaultValue = "false") boolean noNextStep,
            @RequestParam(defaultValue = "false") boolean slaBreached,
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(pipelineService.summary(
                filterOf(null, ownerId, mine, unassigned, country, rotting, noNextStep, q, slaBreached), guard.scopeOf(user)));
    }

    @Operation(summary = "Bảng deal có lọc theo giai đoạn, phụ trách, nước, nguội, chưa có bước tiếp theo; sắp xếp và phân trang")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/deals")
    public ResponseEntity<PageResult<DealRow>> deals(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Set<CrmStage> stage,
            @RequestParam(required = false) Integer ownerId,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(defaultValue = "false") boolean unassigned,
            @RequestParam(required = false) Set<String> country,
            @RequestParam(defaultValue = "false") boolean rotting,
            @RequestParam(defaultValue = "false") boolean noNextStep,
            @RequestParam(defaultValue = "false") boolean slaBreached,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "UPDATED") String sort,
            @RequestParam(defaultValue = "DESC") Sort.Direction dir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return ResponseEntity.ok(pipelineService.list(
                filterOf(stage, ownerId, mine, unassigned, country, rotting, noNextStep, q, slaBreached), guard.scopeOf(user),
                page, size, CrmPipelineService.parseSort(sort), dir));
    }
}
