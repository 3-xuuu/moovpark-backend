package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.integration.docusign.ContractSigningService;
import com.moovpark.moovparkbackend.models.ContractKind;
import com.moovpark.moovparkbackend.services.signing.SignedDocumentService;
import com.moovpark.moovparkbackend.integration.docusign.DocusignService;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/portal/docusign")
@RequiredArgsConstructor
public class PortalDocusignController {
    private final DocusignService service;
    private final ContractSigningService signing;
    private final SignedDocumentService signedDocuments;
    private final InvestmentRepository investments;

    @GetMapping("/status") public DocusignService.Status status() { return service.status(current()); }
    @PostMapping("/start")
    public DocusignService.Status start(@RequestParam(value = "locale", defaultValue = "en") String locale) {
        return service.start(current(), locale);
    }

    @GetMapping("/download")
    public ResponseEntity<byte[]> download() {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("MoovPark_DocuSign_Agreement.pdf").build().toString())
                .body(signedCopy(current()));
    }

    @PostMapping("/webhook")
    public ResponseEntity<Void> webhook(@RequestBody String rawBody,
                                        @RequestHeader(value = "X-DocuSign-Signature-1", required = false) String signature) {
        try {
            service.webhook(rawBody, signature).ifPresent(signing::applyEvent);
            return ResponseEntity.ok().build();
        } catch (SecurityException rejected) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
    }

    /** Đã ký xong thì trả bản lưu trên hệ thống; chưa thì bản đang ký bên DocuSign. */
    private byte[] signedCopy(Investment i) {
        if (i.getDocusignCompletedAt() == null || i.getDocusignEnvelopeId() == null) return service.download(i);
        return signedDocuments.envelopeCopy(ContractKind.INVESTOR_CONTRACT, i.getId(), i.getDocusignEnvelopeId());
    }

    private Investment current() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return investments.findByEmail(email).orElseThrow(() -> new IllegalStateException("Investor not found"));
    }
}
