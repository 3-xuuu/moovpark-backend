package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentDocumentAcceptance;
import com.moovpark.moovparkbackend.repositories.InvestmentDocumentAcceptanceRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.services.portal.ContractTermsService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;

/** Thông tin in vào hợp đồng: còn thiếu gì, bổ sung hai địa chỉ, và xem bản đã điền. */
@RestController
@RequestMapping("/api/portal/contract")
@RequiredArgsConstructor
public class PortalContractTermsController {

    private final InvestmentRepository investments;
    private final InvestmentDocumentAcceptanceRepository acceptances;
    private final ContractTermsService terms;

    public record TermsResponse(boolean ready, List<String> missing, boolean waitingForMoovPark, boolean signed,
                                boolean needsCenterAddress, String registeredAddress, String centerAddress) {}

    public record TermsRequest(@Size(max = 500) String registeredAddress, @Size(max = 500) String centerAddress) {}

    @GetMapping("/terms")
    public TermsResponse get(@RequestParam(defaultValue = "") String locale) {
        return response(current(), locale);
    }

    @PutMapping("/terms")
    public TermsResponse update(@Valid @RequestBody TermsRequest request, @RequestParam(defaultValue = "") String locale) {
        Investment investor = current();
        if (signed(investor)) throw new BusinessException("The contract is already signed");
        String registered = trimmed(request.registeredAddress(), investor.getRegisteredAddress());
        String center = trimmed(request.centerAddress(), investor.getCenterAddress());
        if (!Objects.equals(registered, investor.getRegisteredAddress()) || !Objects.equals(center, investor.getCenterAddress())) {
            investor.setRegisteredAddress(registered);
            investor.setCenterAddress(center);
            // Bản đã gửi ký nhưng chưa ai ký còn mang địa chỉ cũ: bỏ đi để lần ký tới tạo bản mới.
            investor.setContractTerms(null);
            investments.save(investor);
        }
        return response(investor, locale);
    }

    @GetMapping("/preview")
    public ResponseEntity<byte[]> preview(@RequestParam(defaultValue = "") String locale) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).cacheControl(CacheControl.noStore())
                .body(terms.preview(current(), locale));
    }

    private static String trimmed(String sent, String current) {
        return sent == null ? current : sent.trim();
    }

    private TermsResponse response(Investment i, String locale) {
        var readiness = terms.readiness(i, locale);
        boolean franchise = "MOOVOS_FRANCHISE".equalsIgnoreCase(i.getProductLine());
        return new TermsResponse(readiness.ready(), readiness.missing(), readiness.waitingForMoovPark(), signed(i),
                !franchise, i.getRegisteredAddress(), ContractTermsService.centerAddress(i));
    }

    private boolean signed(Investment i) {
        return i.getDocusignInvestorSignedAt() != null || i.getDocusignCompletedAt() != null
                || acceptances.findByInvestmentIdAndDocumentCodeIgnoreCase(i.getId(), "CONTRACT")
                        .map(InvestmentDocumentAcceptance::isAccepted).orElse(false);
    }

    private Investment current() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return investments.findByEmail(email).orElseThrow(() -> new RuntimeException("Investor not found"));
    }
}
