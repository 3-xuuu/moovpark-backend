package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.dto.request.portal.PartnerRegistrationRequest;
import com.moovpark.moovparkbackend.dto.response.portal.PartnerRegistrationResponse;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.enums.AffiliateAttributionSource;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferredType;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateService;
import com.moovpark.moovparkbackend.services.portal.FranchiseCatalogService;
import com.moovpark.moovparkbackend.services.portal.PortalNotificationEvent;
import com.moovpark.moovparkbackend.services.portal.PortalNotificationType;
import com.moovpark.moovparkbackend.services.portal.SalesAssignmentService;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.RequestOrigin;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import com.moovpark.moovparkbackend.services.EmailService;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/portal")
@RequiredArgsConstructor
@Slf4j
public class PortalRegistrationController {

    /** Turnstile action of the partner forms on /moovpark-licensing and /moovos-franchise. */
    static final String BOT_ACTION = "partner_registration";

    private final InvestmentRepository investmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final ApplicationEventPublisher eventPublisher;
    private final SalesAssignmentService salesAssignmentService;
    private final AffiliateService affiliateService;
    private final BotVerificationService botVerification;
    private final ClientIpResolver ipResolver;
    private final FranchiseCatalogService catalogs;
    private final com.moovpark.moovparkbackend.services.PasswordGeneratorService passwordGenerator;

    /** 14 ký tự ngẫu nhiên: mật khẩu tạm không được đoán ra trong thời gian chờ người dùng đổi. */
    private static final int TEMP_PASSWORD_LENGTH = 14;

    /** Token subject for a known email: the caller has not proved who they are, so no real id goes out. */
    private static final int RETURNING_VISITOR = 0;

    @PostMapping("/registration")
    public ResponseEntity<PartnerRegistrationResponse> register(@Valid @RequestBody PartnerRegistrationRequest request,
                                                                HttpServletRequest http) {
        // Ngoài try/catch: BotVerificationFailed/Unavailable phải tới GlobalExceptionHandler (400/503 có mã lỗi
        // cho FE), không bị catch bên dưới đổi thành 500. Mode theo action (BOT_PROTECTION_ACTION_MODES).
        botVerification.verify(request.botToken(), BOT_ACTION, RequestOrigin.hostname(http), ipResolver.resolve(http));

        try {
            // Chuẩn hoá email về lowercase: login lookup (findByEmail) phân biệt hoa
            // thường ở DB → lưu lệch case sẽ khiến đăng nhập sau này không khớp.
            String email = request.email() != null ? request.email().trim().toLowerCase() : null;

            // Whitelist: giá trị lạ từ client không được ghi thẳng vào cột lái menu/journey.
            String productLine = "MOOVOS_FRANCHISE".equalsIgnoreCase(request.productLine())
                    ? "MOOVOS_FRANCHISE"
                    : "MOOVPARK_LICENSING";

            if (investmentRepository.existsByEmail(email)) {
                // Download links last an hour. A visitor who comes back later gets new ones here,
                // because they cannot register the same email twice.
                return ResponseEntity.badRequest().body(new PartnerRegistrationResponse(
                        false,
                        "Email is already registered.",
                        null,
                        issueDownloads(RETURNING_VISITOR, productLine, http)
                ));
            }

            // Mật khẩu tạm ngẫu nhiên, gửi qua email.
            String rawPassword = passwordGenerator.generate(TEMP_PASSWORD_LENGTH);
            String encodedPassword = passwordEncoder.encode(rawPassword);

            String premisesStatus = "HAS_SITE".equalsIgnoreCase(request.premisesStatus())
                    ? "HAS_SITE"
                    : "SEEKING_SITE".equalsIgnoreCase(request.premisesStatus()) ? "SEEKING_SITE" : null;

            String country = request.country() != null ? request.country().trim().toUpperCase() : null;

            Investment investment = Investment.builder()
                    .fullName(request.fullName())
                    .email(email)
                    .phone(request.phone())
                    .availableCapital("TBD")
                    .specialRequirements(request.message())
                    .password(encodedPassword)
                    .hasPassword("true")
                    .proposedLocation("TBD")
                    .status("DRAFT")
                    .currentStage(1)
                    .productLine(productLine)
                    .premisesStatus(premisesStatus)
                    .country(country)
                    .assignedSalesId(salesAssignmentService.assignFor(country))
                    // Snapshot raw — AdminInvestmentController#initializeCenter resolve lại
                    // khi Partner thật ra đời (royalty key theo partnerId, không phải investmentId).
                    .referralCode(request.referralCode() != null ? request.referralCode().trim().toUpperCase() : null)
                    .createdAt(LocalDateTime.now())
                    .build();

            investment = investmentRepository.save(investment);

            // Affiliate Luồng 2: gắn SỚM (referredType=INVESTMENT) để lead hiện ngay lên
            // dashboard đối tác — no-op an toàn nếu mã trống/sai (xem AffiliateService.attribute).
            // "LINK" nếu FE xác nhận mã còn khớp cookie click link, ngược lại MANUAL —
            // source này được initializeCenter mượn lại khi retarget sang PARTNER thật.
            AffiliateAttributionSource source = "LINK".equalsIgnoreCase(request.referralSource())
                    ? AffiliateAttributionSource.LINK : AffiliateAttributionSource.MANUAL;
            affiliateService.attribute(AffiliateReferredType.INVESTMENT, investment.getId(),
                    request.referralCode(), source, email, request.phone(), request.landingPage(), null);

            log.info("New partner registration submitted: {} ({})", request.fullName(), email);
            emailService.sendNewAccountEmail(email, email, rawPassword, "INVESTOR");

            // Báo admin/sales có lead mới (chưa gán sales → resolver về admin/hộp chung).
            eventPublisher.publishEvent(new PortalNotificationEvent(
                    investment.getId(), PortalNotificationType.NEW_REGISTRATION));

            return ResponseEntity.ok(new PartnerRegistrationResponse(
                    true,
                    "Registration successful. Please check your email for login credentials.",
                    investment.getId(),
                    issueDownloads(investment.getId(), productLine, http)
            ));

        } catch (Exception ex) {
            log.error("Error during registration", ex);
            return ResponseEntity.internalServerError().body(new PartnerRegistrationResponse(
                    false,
                    "An error occurred during registration. Please try again later.",
                    null
            ));
        }
    }

    /** A storage problem must not fail the registration itself. */
    private List<PartnerRegistrationResponse.CatalogDownload> issueDownloads(Integer registrationId, String productLine,
                                                                             HttpServletRequest http) {
        try {
            return catalogs.issueDownloads(registrationId, productLine, http.getParameter("catalogLang"));
        } catch (RuntimeException e) {
            log.warn("Could not issue catalogue downloads for registration {}", registrationId, e);
            return List.of();
        }
    }

    @GetMapping("/catalogs/available")
    public List<String> availableCatalogs(@RequestParam String productLine,
                                          @RequestParam String lang) {
        return catalogs.availableCatalogs(productLine, lang);
    }

    @GetMapping("/catalogs/{id}")
    public ResponseEntity<Resource> downloadCatalog(@PathVariable String id,
                                                     @RequestParam(required = false) String token) {
        var file = catalogs.resolveDownload(id, token);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(file.size())
                .cacheControl(CacheControl.noStore().cachePrivate())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.fileName()).build().toString())
                .header("X-Robots-Tag", "noindex")
                .body(file.resource());
    }

}
