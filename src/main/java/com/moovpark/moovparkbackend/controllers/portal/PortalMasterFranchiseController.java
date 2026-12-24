package com.moovpark.moovparkbackend.controllers.portal;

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

    private MasterFranchiseService.View current() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        Investment investor = investments.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Investor not found"));
        return service.forInvestor(investor.getId());
    }
}
