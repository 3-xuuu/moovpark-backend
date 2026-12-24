package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.integration.docusign.DocusignService;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentDocumentAcceptance;
import com.moovpark.moovparkbackend.repositories.InvestmentDocumentAcceptanceRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.services.portal.ContractTermsService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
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
    private final DocusignService docusign;

    public record TermsResponse(boolean ready, List<String> missing, boolean waitingForMoovPark, boolean signed,
                                boolean needsCenterAddress, String registeredAddress, String centerAddress, String centerModel,
                                String version, boolean read) {}

    public record ReadRequest(@NotBlank @Size(max = 64) String version) {}

    public record TermsRequest(@Size(max = 500) String registeredAddress, @Size(max = 500) String centerAddress,
                               @Pattern(regexp = "RESORT|STANDARD|FLAGSHIP") String centerModel) {}

    @GetMapping("/terms")
    public TermsResponse get(@RequestParam(defaultValue = "") String locale) {
        return response(current(), locale);
    }

    /** Khách xác nhận đã đọc đúng bản {@code version}. Nội dung đổi sau đó thì phải đọc lại. */
    @PostMapping("/terms/read")
    public TermsResponse read(@Valid @RequestBody ReadRequest request, @RequestParam(defaultValue = "") String locale) {
        Investment investor = current();
        investor.setContractReadVersion(request.version());
        investments.save(investor);
        return response(investor, locale);
    }

    @PutMapping("/terms")
    @Transactional(noRollbackFor = BusinessException.class)
    public TermsResponse update(@Valid @RequestBody TermsRequest request, @RequestParam(defaultValue = "") String locale) {
        Investment investor = current();
        if (signed(investor)) throw new BusinessException("The contract is already signed");
        String registered = trimmed(request.registeredAddress(), investor.getRegisteredAddress());
        String center = trimmed(request.centerAddress(), investor.getCenterAddress());
        String model = request.centerModel() == null ? investor.getCenterModel() : request.centerModel();
        if (!Objects.equals(registered, investor.getRegisteredAddress()) || !Objects.equals(center, investor.getCenterAddress())
                || !Objects.equals(model, investor.getCenterModel())) {
            docusign.withdraw(investor);
            investor.setRegisteredAddress(registered);
            investor.setCenterAddress(center);
            investor.setCenterModel(model);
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
        return sent == null ? current : ContractTermsService.clean(sent);
    }

    private TermsResponse response(Investment i, String locale) {
        var readiness = terms.readiness(i, locale);
        boolean franchise = "MOOVOS_FRANCHISE".equalsIgnoreCase(i.getProductLine());
        String version = terms.version(i, locale);
        return new TermsResponse(readiness.ready(), readiness.missing(), readiness.waitingForMoovPark(), signed(i),
                !franchise, i.getRegisteredAddress(), ContractTermsService.centerAddress(i), i.getCenterModel(),
                version, version.equals(i.getContractReadVersion()));
    }

    private boolean signed(Investment i) {
        return i.getDocusignCompletedAt() != null
                || (i.getDocusignInvestorSignedAt() != null && ContractTermsService.envelopeOpen(i))
                || acceptances.findByInvestmentIdAndDocumentCodeIgnoreCase(i.getId(), "CONTRACT")
                        .map(InvestmentDocumentAcceptance::isAccepted).orElse(false);
    }

    private Investment current() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return investments.findByEmail(email).orElseThrow(() -> new RuntimeException("Investor not found"));
    }
}
