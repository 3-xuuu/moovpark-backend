package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.dto.response.portal.DocumentVersionResponse;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.PortalDocumentVersionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;

/** Lịch sử phiên bản hợp đồng — nhà đầu tư chỉ xem, admin mới upload (mục 5.3). */
@RestController
@RequestMapping("/api/portal/documents/{type}/versions")
@RequiredArgsConstructor
public class PortalDocumentVersionController {

    private final InvestmentRepository investmentRepository;
    private final PortalDocumentVersionRepository versionRepository;

    private static final Set<String> ALLOWED_TYPES = Set.of("nda", "terms", "contract");

    @GetMapping
    public ResponseEntity<?> list(@PathVariable String type) {
        if (!ALLOWED_TYPES.contains(type)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Investment investor = investmentRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("Investor not found"));

        List<DocumentVersionResponse> versions = versionRepository
                .findByInvestmentIdAndDocumentTypeOrderByVersionNoDesc(investor.getId(), type)
                .stream()
                .map(v -> new DocumentVersionResponse(v.getVersionNo(), v.getFileUrl(), v.getChangeNote(), v.getCreatedAt()))
                .toList();
        return ResponseEntity.ok(versions);
    }
}
