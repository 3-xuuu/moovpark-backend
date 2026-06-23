package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.CustomDomainResponses.CustomDomainInfo;
import com.moovpark.moovparkbackend.dto.response.CustomDomainResponses.DnsRecordInstruction;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.integration.domain.DnsTxtVerifier;
import com.moovpark.moovparkbackend.integration.domain.EdgeConfigClient;
import com.moovpark.moovparkbackend.integration.domain.VercelDomainClient;
import com.moovpark.moovparkbackend.integration.domain.VercelDomainClient.DomainStatus;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.CustomDomainStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.CustomDomainService;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.utils.DomainValidator;
import com.moovpark.moovparkbackend.utils.SlugGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

/**
 * CustomDomainServiceImpl — orchestration 3 buoc: verify so huu (DNS TXT) →
 * dang ky Vercel (cap SSL) → ghi Edge Config (routing edge).
 *
 * <p><b>WHY khong gop het vao 1 transaction:</b> goi HTTP toi Vercel/DoH la I/O
 * mang, KHONG duoc nam trong @Transactional dai (giu connection DB cho ca giay).
 * Ta chia: doc/ghi DB ngan trong transaction; goi external client NGOAI transaction
 * (hoac sau khi load entity). Mirror nguyen tac cua RevalidationService.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CustomDomainServiceImpl implements CustomDomainService {

    /** Chi tenant root co trang public moi duoc gan domain — mirror assignSlug guard. */
    private static final Set<PartnerType> ALLOWED_TYPES =
            Set.of(PartnerType.COMPLEX, PartnerType.CENTER);

    private static final SecureRandom RANDOM = new SecureRandom();

    private final PartnerRepository partnerRepository;
    private final PlanQuotaValidator quotaValidator;
    private final DnsTxtVerifier dnsTxtVerifier;
    private final VercelDomainClient vercelClient;
    private final EdgeConfigClient edgeConfigClient;

    @Value("${app.tenant.base-domain:moovpark.com}")
    private String baseDomain;

    /** IP edge cua Vercel cho apex A record. Default = IP Vercel cap cho project MoovPark
     *  (khop voi @ A record cua moovpark.com tren Mat Bao). Override qua APP_VERCEL_EDGE_IP
     *  neu Vercel dashboard hien IP khac cho project. */
    @Value("${app.vercel.edge-ip:216.150.1.1}")
    private String vercelEdgeIp;

    /** Target CNAME cho subdomain (www). */
    @Value("${app.vercel.cname-target:cname.vercel-dns.com}")
    private String vercelCnameTarget;

    // ==========================================
    // READ
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public CustomDomainInfo getInfo(Integer partnerId) {
        return toInfo(loadPartner(partnerId));
    }

    // ==========================================
    // CONNECT — gan domain + sinh token verify
    // ==========================================

    @Override
    @Transactional
    public CustomDomainInfo connect(Integer partnerId, String rawDomain) {
        Partner partner = loadPartner(partnerId);
        assertEligible(partner);

        String domain = DomainValidator.normalize(rawDomain);
        String error = DomainValidator.validate(domain);
        if (error != null) {
            throw new BusinessException(error);
        }

        // Chan 2 tenant claim cung domain. Tru truong hop chinh tenant nay da gan domain do.
        if (!domain.equalsIgnoreCase(partner.getCustomDomain())
                && partnerRepository.existsByCustomDomain(domain)) {
            throw new BusinessException(
                    "This domain is already connected to another account. "
                    + "If you own it, please contact support.");
        }

        // Neu doi sang domain MOI ma domain cu dang ACTIVE → don dep Vercel/Edge cua domain cu.
        cleanupPreviousDomain(partner, domain);

        // Custom domain co the dung DOC LAP voi subdomain: user khong bat buoc activate
        // slug truoc. Nhung slug van la KHOA ROUTING noi bo (Edge Config map domain→slug,
        // middleware rewrite ve /[slug]). Neu chua co slug → tu sinh ngam, khong phinh UI.
        provisionSlugIfMissing(partner);

        partner.setCustomDomain(domain);
        partner.setDomainVerifyToken(generateToken());
        partner.setCustomDomainStatus(CustomDomainStatus.PENDING_VERIFICATION);
        partnerRepository.save(partner);

        log.info("Custom domain connect: partnerId={} domain={}", partnerId, domain);
        return toInfo(partner);
    }

    // ==========================================
    // VERIFY + ACTIVATE
    // ==========================================

    @Override
    @Transactional
    public CustomDomainInfo verifyAndActivate(Integer partnerId) {
        Partner partner = loadPartner(partnerId);
        assertEligible(partner);

        if (partner.getCustomDomain() == null) {
            throw new BusinessException("No domain to verify. Please connect a domain first.");
        }
        String domain = partner.getCustomDomain();

        // Da ACTIVE → idempotent. NHUNG van re-upsert Edge Config truoc khi return.
        // WHY: ghi Edge Config la side-effect ngoai DB (Vercel API). Neu lan activate
        // truoc no fail (BE chua restart env, Vercel 5xx, team scope sai...) thi DB van
        // ACTIVE nhung map domain→slug khong ton tai → middleware tra landing chinh.
        // Re-verify thanh "self-heal": bam lai la ghi lai map. putDomainSlug idempotent
        // (upsert) + tu skip neu chua configured nen goi lai vo hai.
        if (partner.getCustomDomainStatus() == CustomDomainStatus.ACTIVE) {
            edgeConfigClient.putDomainSlug(domain, partner.getSlug());
            log.info("Custom domain re-synced Edge Config: partnerId={} domain={} slug={}",
                    partnerId, domain, partner.getSlug());
            return infoWithMessage(partner, "Your custom domain is live!");
        }

        // BUOC 1: xac minh so huu qua TXT record. Chua co → giu PENDING, bao user.
        boolean owns = dnsTxtVerifier.hasTxtRecord(domain, partner.getDomainVerifyToken());
        if (!owns) {
            partner.setCustomDomainStatus(CustomDomainStatus.PENDING_VERIFICATION);
            partnerRepository.save(partner);
            return infoWithMessage(partner,
                    "We couldn't find the verification TXT record yet. "
                    + "DNS changes can take a few minutes — please try again shortly.");
        }

        // BUOC 2: dang ky domain voi Vercel (cap SSL + routing). Khong configured → fail ro rang.
        if (!vercelClient.isConfigured()) {
            throw new BusinessException(
                    "Custom domain provisioning is not available right now. Please contact support.");
        }
        boolean added = vercelClient.addDomain(domain);
        if (!added) {
            partner.setCustomDomainStatus(CustomDomainStatus.FAILED);
            partnerRepository.save(partner);
            return infoWithMessage(partner,
                    "Failed to register the domain with our hosting provider. Please retry or contact support.");
        }

        // BUOC 3: kiem tra DNS A/CNAME da tro dung + SSL ready chua.
        DomainStatus status = vercelClient.checkStatus(domain);
        if (!status.isReady()) {
            partner.setCustomDomainStatus(CustomDomainStatus.VERIFYING_DNS);
            partnerRepository.save(partner);
            return infoWithMessage(partner,
                    "Ownership verified. Now point your domain's A/CNAME record to our servers. "
                    + "SSL will be issued automatically once DNS propagates.");
        }

        // BUOC 4: ACTIVE → ghi Edge Config de middleware route domain→slug.
        partner.setCustomDomainStatus(CustomDomainStatus.ACTIVE);
        partnerRepository.save(partner);
        edgeConfigClient.putDomainSlug(domain, partner.getSlug());

        log.info("Custom domain ACTIVE: partnerId={} domain={} slug={}",
                partnerId, domain, partner.getSlug());
        return infoWithMessage(partner, "Your custom domain is live!");
    }

    // ==========================================
    // DISCONNECT
    // ==========================================

    @Override
    @Transactional
    public CustomDomainInfo disconnect(Integer partnerId) {
        Partner partner = loadPartner(partnerId);
        String domain = partner.getCustomDomain();

        if (domain != null) {
            // Don dep theo thu tu nguoc voi setup: edge → vercel → DB.
            edgeConfigClient.deleteDomain(domain);
            vercelClient.removeDomain(domain);
        }

        partner.setCustomDomain(null);
        partner.setDomainVerifyToken(null);
        partner.setCustomDomainStatus(CustomDomainStatus.NONE);
        partnerRepository.save(partner);

        log.info("Custom domain disconnected: partnerId={} domain={}", partnerId, domain);
        return toInfo(partner);
    }

    // ==========================================
    // HELPERS
    // ==========================================

    private Partner loadPartner(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));
    }

    /**
     * Guard dieu kien: phai la tenant root (CENTER/COMPLEX) va khong phai trial.
     *
     * <p><b>WHY khong con bat buoc slug:</b> custom domain gio dung DOC LAP voi subdomain
     * — user co the chi xai domain rieng ma khong activate subdomain. Slug van can lam
     * khoa routing nhung duoc {@link #provisionSlugIfMissing} tu sinh ngam khi connect,
     * khong bat user pick truoc.</p>
     */
    private void assertEligible(Partner partner) {
        if (!ALLOWED_TYPES.contains(partner.getType())) {
            throw new BusinessException(
                    "Only Center/Complex accounts with a public page can connect a custom domain.");
        }
        // Plan gate: chỉ Hyper License (Complex Enterprise + Center Hyper License) được
        // gắn domain riêng. Trial/Professional bị chặn qua plan_limits (fail-open cho
        // gói không có row = Hyper License/Enterprise → cho phép). Thay cho check isTrial cũ.
        quotaValidator.assertFeatureAllowed(PlanFeature.CUSTOM_DOMAIN, partner.getId());
    }

    /** Khi user doi sang domain khac, go domain cu khoi Vercel/Edge tranh ro ri ban ghi. */
    private void cleanupPreviousDomain(Partner partner, String newDomain) {
        String old = partner.getCustomDomain();
        if (old != null && !old.equalsIgnoreCase(newDomain)) {
            edgeConfigClient.deleteDomain(old);
            vercelClient.removeDomain(old);
        }
    }

    /**
     * Tu sinh slug ngam neu partner chua co — slug la khoa routing noi bo cho
     * Edge Config (domain→slug). Idempotent: da co slug thi giu nguyen.
     *
     * <p>WHY khong goi TenantService.ensureSlug: ensureSlug gioi han COMPLEX-only,
     * trong khi custom domain cho ca CENTER. Sinh tai cho dung partnerRepository san
     * co, tranh keo phu thuoc + bypass gioi han type khong lien quan o day.</p>
     */
    private void provisionSlugIfMissing(Partner partner) {
        if (partner.getSlug() != null && !partner.getSlug().isBlank()) {
            return;
        }
        String baseSlug = SlugGenerator.toSlug(partner.getName());
        if (baseSlug == null || baseSlug.isBlank()) {
            baseSlug = "tenant-" + partner.getId();
        }
        String slug = resolveUniqueSlug(baseSlug);
        partner.setSlug(slug);
        // save() goi o connect() sau do — nhung set som de cac buoc tiep doc duoc slug.
        partnerRepository.save(partner);
        log.info("Auto-provisioned slug (custom-domain flow) partnerId={}: {}", partner.getId(), slug);
    }

    /** Them suffix so neu base slug da bi chiem. Mirror logic TenantServiceImpl. */
    private String resolveUniqueSlug(String baseSlug) {
        if (!partnerRepository.existsBySlug(baseSlug)) return baseSlug;
        for (int i = 2; i <= 100; i++) {
            String candidate = baseSlug + "-" + i;
            if (!partnerRepository.existsBySlug(candidate)) return candidate;
        }
        throw new IllegalStateException("Cannot generate unique slug for: " + baseSlug);
    }

    /** Token 32 hex char (128-bit) — du chong doan, ngan gon de user copy vao TXT. */
    private String generateToken() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private CustomDomainInfo toInfo(Partner partner) {
        return infoWithMessage(partner, null);
    }

    private CustomDomainInfo infoWithMessage(Partner partner, String message) {
        CustomDomainStatus status = partner.getCustomDomainStatus() == null
                ? CustomDomainStatus.NONE : partner.getCustomDomainStatus();
        String domain = partner.getCustomDomain();

        List<DnsRecordInstruction> records = buildDnsInstructions(partner, status);
        String liveUrl = status == CustomDomainStatus.ACTIVE && domain != null
                ? "https://" + domain : null;

        return new CustomDomainInfo(domain, status.name(), records, liveUrl, message);
    }

    /**
     * Build danh sach record DNS hien o UI tuy theo buoc:
     *   - PENDING_VERIFICATION: chi TXT (xac minh so huu).
     *   - VERIFYING_DNS: them A (apex) + CNAME (www) de tro traffic.
     *   - ACTIVE/NONE: rong.
     */
    private List<DnsRecordInstruction> buildDnsInstructions(Partner partner, CustomDomainStatus status) {
        String domain = partner.getCustomDomain();
        if (domain == null || status == CustomDomainStatus.ACTIVE || status == CustomDomainStatus.NONE) {
            return List.of();
        }

        DnsRecordInstruction txt = new DnsRecordInstruction(
                "TXT",
                DnsTxtVerifier.VERIFY_HOST_PREFIX,
                partner.getDomainVerifyToken(),
                "Proves you own this domain. Keep it after activation.");

        if (status == CustomDomainStatus.PENDING_VERIFICATION) {
            return List.of(txt);
        }

        // VERIFYING_DNS / FAILED → hien ca record tro traffic.
        DnsRecordInstruction apex = new DnsRecordInstruction(
                "A", "@", vercelEdgeIp, "Points your root domain to our servers.");
        DnsRecordInstruction www = new DnsRecordInstruction(
                "CNAME", "www", vercelCnameTarget, "Points www to our servers.");
        return List.of(txt, apex, www);
    }
}
