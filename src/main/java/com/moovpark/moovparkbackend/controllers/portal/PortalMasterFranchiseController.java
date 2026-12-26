package com.moovpark.moovparkbackend.controllers.portal;

import org.springframework.web.bind.annotation.RequestParam;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.dto.request.SigningRequests;
import com.moovpark.moovparkbackend.services.signing.WebSigningService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.integration.docusign.ContractSigningService;
import com.moovpark.moovparkbackend.models.ContractKind;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.services.master.MasterFranchiseService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Master xem khu vực, điểm và khoản được chia của chính mình. 204 nếu tài khoản không phải Master. */
@RestController
@RequestMapping("/api/portal/master-franchise")
@RequiredArgsConstructor
public class PortalMasterFranchiseController {

    private final InvestmentRepository investments;
    private final MasterFranchiseService service;
    private final ContractSigningService signing;
    private final WebSigningService webSigning;
    private final ClientIpResolver ips;

    @GetMapping
    public ResponseEntity<MasterFranchiseService.View> mine() {
        MasterFranchiseService.View view = current();
        return view == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(view);
    }

    @GetMapping("/agreement")
    public ResponseEntity<ContractSigningService.View> agreement() {
        MasterFranchiseService.View view = current();
        return view == null ? ResponseEntity.noContent().build()
                : ResponseEntity.ok(signing.status(ContractKind.MASTER_AGREEMENT, view.id()));
    }

    @GetMapping("/agreement/download")
    public ResponseEntity<byte[]> downloadAgreement() {
        MasterFranchiseService.View view = current();
        if (view == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("Moov_Master_Franchise_Agreement.pdf").build().toString())
                .body(signing.download(ContractKind.MASTER_AGREEMENT, view.id()));
    }

    @GetMapping("/agreement/preview")
    public ResponseEntity<byte[]> previewAgreement(@RequestParam String ref) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .body(webSigning.preview(ContractKind.MASTER_AGREEMENT, mineId(), ref));
    }

    @PostMapping("/agreement/code")
    public ResponseEntity<Void> agreementCode(@RequestParam String ref) {
        webSigning.sendCode(ContractKind.MASTER_AGREEMENT, mineId(), ref);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/agreement/sign-web")
    public ContractSigningService.View signAgreement(@Valid @RequestBody SigningRequests.Sign body,
                                                     HttpServletRequest request) {
        long id = mineId();
        webSigning.sign(ContractKind.MASTER_AGREEMENT, id, body.ref(), body.code(), body.signature(),
                ips.resolve(request), ClientIpResolver.userAgent(request));
        return signing.status(ContractKind.MASTER_AGREEMENT, id);
    }

    private long mineId() {
        MasterFranchiseService.View view = current();
        if (view == null) throw new ResourceNotFoundException("This account is not a Master Franchise.");
        return view.id();
    }

    private MasterFranchiseService.View current() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        Investment investor = investments.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Investor not found"));
        return service.forInvestor(investor.getId());
    }
}
