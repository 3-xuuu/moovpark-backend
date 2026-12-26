package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.SigningRequests;
import com.moovpark.moovparkbackend.services.signing.WebSigningService;
import org.springframework.security.core.Authentication;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.integration.docusign.ContractSigningService;
import com.moovpark.moovparkbackend.models.ContractKind;
import com.moovpark.moovparkbackend.models.MasterFranchise;
import com.moovpark.moovparkbackend.repositories.MasterFranchiseRepository;
import com.moovpark.moovparkbackend.services.signing.AgreementTerms;
import jakarta.validation.constraints.Email;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import java.time.ZoneId;
import java.util.Set;
import com.moovpark.moovparkbackend.services.master.MasterFranchiseService;
import com.moovpark.moovparkbackend.services.master.MasterFranchiseService.View;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin/master-franchise")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
public class AdminMasterFranchiseController {

    private final MasterFranchiseService service;
    private final MasterFranchiseRepository masters;
    private final ContractSigningService signing;
    private final WebSigningService webSigning;

    public record CreateRequest(Integer investmentId, @NotBlank @Size(max = 255) String name,
                                @NotBlank @Size(min = 2, max = 2) String country,
                                @NotBlank @Size(max = 120) String province, @NotNull LocalDate termStart) {}

    public record LocationRequest(@NotNull Integer partnerId, @NotNull LocalDate openedOn, @Positive Integer provinceNumber) {}

    public record FeeRequest(@Positive long amount, @NotBlank @Size(max = 10) String currency,
                             @NotNull LocalDate collectedOn) {}

    public record PaidRequest(@NotNull LocalDate paidOn) {}

    public record AgreementRequest(@NotBlank @Size(max = 255) String name, @NotBlank @Size(max = 50) String taxId,
                                   @NotBlank @Size(max = 300) String address,
                                   @NotBlank @Size(max = 100) String representative,
                                   @Size(max = 120) String representativeTitle,
                                   @NotBlank @Email @Size(max = 255) String email,
                                   @Size(max = 30) String phone, @Size(max = 200) String bankAccount,
                                   @Pattern(regexp = "vi|en") String language) {}

    @GetMapping
    public List<View> list() {
        return service.list();
    }

    @PostMapping
    public View create(@Valid @RequestBody CreateRequest r) {
        return service.create(r.investmentId(), r.name(), r.country(), r.province(), r.termStart());
    }

    @PostMapping("/{id}/renew")
    public View renew(@PathVariable Long id) {
        return service.renew(id);
    }

    @PostMapping("/{id}/end")
    public View end(@PathVariable Long id) {
        View view = service.end(id);
        signing.cancel(ContractKind.MASTER_AGREEMENT, id);
        return view;
    }

    @GetMapping("/agreements")
    public List<ContractSigningService.View> agreements() {
        return signing.known(ContractKind.MASTER_AGREEMENT);
    }

    @GetMapping("/{id}/agreement")
    public ContractSigningService.View agreement(@PathVariable Long id) {
        return signing.status(ContractKind.MASTER_AGREEMENT, id);
    }

    /** Gửi thoả thuận đi ký: Bên B ký trước (email mời), rồi tới MoovPark. */
    @PostMapping("/{id}/agreement")
    public ContractSigningService.View sendAgreement(@PathVariable Long id, @Valid @RequestBody AgreementRequest r) {
        MasterFranchise master = masters.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Master Franchise not found: " + id));
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        if (!MasterFranchise.ACTIVE.equals(master.getStatus()) || master.getTermEnd().isBefore(today)) {
            throw new BusinessException("MASTER_ENDED", "This Master Franchise agreement has ended.");
        }
        if (master.getInvestmentId() == null && signing.signsOnWeb()) {
            throw new BusinessException("MASTER_NO_PORTAL_ACCOUNT",
                    "This Master has no Portal account, so they cannot sign on the web.");
        }
        var terms = AgreementTerms.master(master, new AgreementTerms.Party(r.name(), r.taxId(), r.address(),
                r.representative(), r.representativeTitle(), r.email(), r.phone(), r.bankAccount()), today, r.language());
        var signer = new ContractSigningService.Signer(terms.values().get("signerName"), r.email().trim());
        // Gia hạn (đổi ngày hết hạn) thì được ký bản mới.
        return signing.send(ContractKind.MASTER_AGREEMENT, id, terms, signer, Set.of("termEnd"),
                "Moov Park Center Master Franchise agreement for signature", null);
    }

    @GetMapping("/{id}/agreement/preview")
    public ResponseEntity<byte[]> previewAgreement(@PathVariable Long id, @RequestParam String ref) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .body(webSigning.preview(ContractKind.MASTER_AGREEMENT, id, ref));
    }

    @PostMapping("/{id}/agreement/countersign")
    public ContractSigningService.View countersign(@PathVariable Long id, @Valid @RequestBody SigningRequests.Countersign body,
                                                   Authentication admin) {
        webSigning.countersign(ContractKind.MASTER_AGREEMENT, id, body.ref(), body.signature(), admin.getName());
        return signing.status(ContractKind.MASTER_AGREEMENT, id);
    }

    @PostMapping("/{id}/agreement/reject")
    public ContractSigningService.View rejectAgreement(@PathVariable Long id, @Valid @RequestBody SigningRequests.Reject body) {
        webSigning.reject(ContractKind.MASTER_AGREEMENT, id, body.ref());
        return signing.status(ContractKind.MASTER_AGREEMENT, id);
    }

    @GetMapping("/{id}/agreement/download")
    public ResponseEntity<byte[]> downloadAgreement(@PathVariable Long id) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("Moov_Master_Franchise_Agreement_" + id + ".pdf").build().toString())
                .body(signing.download(ContractKind.MASTER_AGREEMENT, id));
    }

    @PostMapping("/{id}/locations")
    public View addLocation(@PathVariable Long id, @Valid @RequestBody LocationRequest r) {
        return service.addLocation(id, r.partnerId(), r.openedOn(), r.provinceNumber());
    }

    @DeleteMapping("/locations/{locationId}")
    public View removeLocation(@PathVariable Long locationId) {
        return service.removeLocation(locationId);
    }

    @PostMapping("/locations/{locationId}/license-fee")
    public View licenseFee(@PathVariable Long locationId, @Valid @RequestBody FeeRequest r) {
        return service.recordLicenseFee(locationId, r.amount(), r.currency(), r.collectedOn());
    }

    @PostMapping("/earnings/{earningId}/paid")
    public View paid(@PathVariable Long earningId, @Valid @RequestBody PaidRequest r) {
        return service.markPaid(earningId, r.paidOn());
    }
}
