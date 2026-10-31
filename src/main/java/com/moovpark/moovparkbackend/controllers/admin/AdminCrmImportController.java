package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.response.CrmResponses.ImportReport;
import com.moovpark.moovparkbackend.services.crm.CrmImportService;
import com.moovpark.moovparkbackend.security.CrmAccess;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Nhập khách từ Excel. Chỉ marketing và admin (nhập danh sách là việc của MKT). */
@RestController
@RequestMapping("/api/admin/crm/import")
@RequiredArgsConstructor
@PreAuthorize(CrmAccess.MARKETING)
@Tag(name = "CRM email", description = "Nhập khách từ file Excel")
public class AdminCrmImportController {

    private final CrmImportService importService;

    /**
     * {@code dryRun} mặc định true: gọi nhầm không ghi gì; muốn ghi thật phải gửi {@code dryRun=false} một cách chủ động.
     */
    @Operation(summary = "[MKT] Nhập khách từ .xlsx (mặc định chỉ xem trước)")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportReport> importXlsx(
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "true") boolean dryRun,
            @RequestParam(required = false) String consentNote) {
        return ResponseEntity.ok(importService.importXlsx(file, dryRun, consentNote));
    }
}
