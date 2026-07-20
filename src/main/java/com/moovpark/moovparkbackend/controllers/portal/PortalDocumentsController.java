package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.dto.response.portal.PortalDocumentItemResponse;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Bộ tài liệu pháp lý theo nhánh (mục 4.2/10.2 kế hoạch portal) — thay 5 đường dẫn PDF
 * viết cứng ở FE legal/page.tsx. Danh sách tĩnh trong Java (chưa cần bảng DB — chỉ đổi
 * khi có file mới, không phải dữ liệu người dùng tạo).
 *
 * WHY Franchise chỉ 2 tài liệu (không phải 4 như Licensing): SLA Addendum và DPA
 * (Trang 7 kế hoạch) CHƯA có file PDF thật trong /public/documents. Thà thiếu còn hơn
 * trỏ nhầm sang nội dung SOP của nhánh Licensing — gắn nhãn "Franchise" lên tài liệu sai
 * còn tệ hơn không hiện. Bổ sung khi có file chính thức từ pháp chế.
 */
@RestController
@RequestMapping("/api/portal/documents")
@RequiredArgsConstructor
public class PortalDocumentsController {

    private final InvestmentRepository investmentRepository;

    private static final List<PortalDocumentItemResponse> LICENSING_DOCS = List.of(
            new PortalDocumentItemResponse("licensingAgreement", "/documents/Master_Licensing_Agreement.pdf"),
            new PortalDocumentItemResponse("sopCompliance", "/documents/Moov_SOP_Compliance.pdf"),
            new PortalDocumentItemResponse("legalQa", "/documents/Moov_Legal_QA_EN.pdf"),
            new PortalDocumentItemResponse("feeStructure", "/documents/Moov_Fee_Structure_and_Royalty_Model.pdf"),
            new PortalDocumentItemResponse("trainingRoadmaps", "/documents/Moov_Training_Roadmaps.pdf")
    );

    private static final List<PortalDocumentItemResponse> FRANCHISE_DOCS = List.of(
            new PortalDocumentItemResponse("masterLicenseAgreement", "/documents/Master_Licensing_Agreement.pdf"),
            new PortalDocumentItemResponse("platformFeeStructure", "/documents/Moov_Fee_Structure_and_Royalty_Model.pdf")
    );

    @GetMapping
    public ResponseEntity<List<PortalDocumentItemResponse>> list() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Investment investor = investmentRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("Investor not found"));

        boolean isFranchise = "MOOVOS_FRANCHISE".equals(investor.getProductLine());
        return ResponseEntity.ok(isFranchise ? FRANCHISE_DOCS : LICENSING_DOCS);
    }
}
