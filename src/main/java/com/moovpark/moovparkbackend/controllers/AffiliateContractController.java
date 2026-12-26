package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.dto.request.SigningRequests;
import com.moovpark.moovparkbackend.services.signing.WebSigningService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.RequestBody;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.integration.docusign.ContractSigningService;
import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.ContractKind;
import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.services.signing.AgreementTerms;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;

/** Affiliate ký hợp đồng hợp tác ngay trên trang affiliate. */
@RestController
@RequestMapping("/api/affiliate/me/contract")
@RequiredArgsConstructor
public class AffiliateContractController {

    private final AffiliateAccountRepository accounts;
    private final ContractSigningService signing;
    private final WebSigningService webSigning;
    private final ClientIpResolver ips;

    @Value("${app.docusign.affiliate-return-url:https://moovpark.com/affiliate?docusign=return}")
    private String returnUrl;

    @GetMapping
    public ContractSigningService.View status(@AuthenticationPrincipal UserDetails principal) {
        return signing.status(ContractKind.AFFILIATE_CONTRACT, self(principal).getId());
    }

    @PostMapping("/sign")
    public ContractSigningService.View sign(@AuthenticationPrincipal UserDetails principal,
                                            @RequestParam(defaultValue = "vi") String language) {
        AffiliateAccount account = self(principal);
        var terms = AgreementTerms.affiliate(account, LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")), language);
        var signer = new ContractSigningService.Signer(terms.values().get("signerName"), account.getEmail());
        // Hợp đồng tự gia hạn từng 12 tháng: đã ký thì không gửi bản mới.
        return signing.send(ContractKind.AFFILIATE_CONTRACT, account.getId(), terms, signer, Set.of(),
                "MoovOS Affiliate agreement for signature", returnUrl);
    }

    @GetMapping("/download")
    public ResponseEntity<byte[]> download(@AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("MoovOS_Affiliate_Agreement.pdf").build().toString())
                .body(signing.download(ContractKind.AFFILIATE_CONTRACT, self(principal).getId()));
    }

    @GetMapping("/preview")
    public ResponseEntity<byte[]> preview(@AuthenticationPrincipal UserDetails principal, @RequestParam String ref) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .body(webSigning.preview(ContractKind.AFFILIATE_CONTRACT, self(principal).getId(), ref));
    }

    @PostMapping("/code")
    public ResponseEntity<Void> code(@AuthenticationPrincipal UserDetails principal, @RequestParam String ref) {
        webSigning.sendCode(ContractKind.AFFILIATE_CONTRACT, self(principal).getId(), ref);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/sign-web")
    public ContractSigningService.View signWeb(@AuthenticationPrincipal UserDetails principal,
                                               @Valid @RequestBody SigningRequests.Sign body, HttpServletRequest request) {
        long id = self(principal).getId();
        webSigning.sign(ContractKind.AFFILIATE_CONTRACT, id, body.ref(), body.code(), body.signature(),
                ips.resolve(request), ClientIpResolver.userAgent(request));
        return signing.status(ContractKind.AFFILIATE_CONTRACT, id);
    }

    private AffiliateAccount self(UserDetails principal) {
        if (principal == null) throw new ResourceNotFoundException("Could not identify the signed-in account.");
        return accounts.findByEmailIgnoreCase(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Affiliate account not found."));
    }
}
