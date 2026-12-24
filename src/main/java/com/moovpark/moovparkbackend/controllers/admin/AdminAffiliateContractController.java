package com.moovpark.moovparkbackend.controllers.admin;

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
}
