package com.moovpark.moovparkbackend.controllers.admin;

import org.springframework.web.bind.annotation.RequestParam;
import com.moovpark.moovparkbackend.dto.request.SigningRequests;
import com.moovpark.moovparkbackend.services.signing.WebSigningService;
import org.springframework.security.core.Authentication;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.moovpark.moovparkbackend.integration.docusign.ContractSigningService;
import com.moovpark.moovparkbackend.models.ContractKind;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/affiliate/accounts/{id}/contract")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
public class AdminAffiliateContractController {

    private final ContractSigningService signing;
    private final WebSigningService webSigning;

    @GetMapping("/preview")
    public ResponseEntity<byte[]> preview(@PathVariable Long id, @RequestParam String ref) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .body(webSigning.preview(ContractKind.AFFILIATE_CONTRACT, id, ref));
    }

    @PostMapping("/countersign")
    public ContractSigningService.View countersign(@PathVariable Long id, @Valid @RequestBody SigningRequests.Countersign body,
                                                   Authentication admin) {
        webSigning.countersign(ContractKind.AFFILIATE_CONTRACT, id, body.ref(), body.signature(), admin.getName());
        return signing.status(ContractKind.AFFILIATE_CONTRACT, id);
    }

    @GetMapping
    public ContractSigningService.View status(@PathVariable Long id) {
        return signing.status(ContractKind.AFFILIATE_CONTRACT, id);
    }

    @GetMapping("/download")
    public ResponseEntity<byte[]> download(@PathVariable Long id) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("MoovOS_Affiliate_Agreement_" + id + ".pdf").build().toString())
                .body(signing.download(ContractKind.AFFILIATE_CONTRACT, id));
    }

    @PostMapping("/reject")
    public ContractSigningService.View reject(@PathVariable Long id, @Valid @RequestBody SigningRequests.Reject body) {
        webSigning.reject(ContractKind.AFFILIATE_CONTRACT, id, body.ref());
        return signing.status(ContractKind.AFFILIATE_CONTRACT, id);
    }
}
