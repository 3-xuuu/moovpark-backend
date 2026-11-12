package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.AccountDetail;
import com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.InquiryBrief;
import com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.InvoiceBrief;
import com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.MoovOsBlock;
import com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.TalentBlock;
import com.moovpark.moovparkbackend.models.CrmAccount;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactSpecs;
import com.moovpark.moovparkbackend.repositories.EmployerInquiryRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentPlacementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Hồ sơ trung tâm: người liên hệ, deal và khối 360° bước 1 (MoovOS, Talent). Chỉ đọc. */
@Service
@RequiredArgsConstructor
public class CrmAccountDetailService {

    /** Số hoá đơn gần nhất đưa vào khối MoovOS: đủ để sales thấy tình trạng trả tiền, không biến hồ sơ thành sổ kế toán. */
    private static final int RECENT_INVOICES = 5;

    private final CrmContactRepository contactRepository;
    private final PartnerRepository partnerRepository;
    private final InvoiceSubscriptionRepository invoiceRepository;
    private final EmployerInquiryRepository inquiryRepository;
    private final TalentPlacementRepository placementRepository;
    private final CrmContactService contactService;
    private final CrmDealService dealService;
    private final CrmSuggestionService suggestionService;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    /**
     * Hồ sơ trung tâm: người liên hệ, deal và khối 360° bước 1. Người gọi đã qua {@code CrmAccessGuard#requireAccount}.
     *
     * <p>Chỉ liệt kê người liên hệ mà {@code scope} thấy được: rep thấy trung tâm nhờ một khách của mình không được kéo
     * theo danh sách khách của đồng nghiệp ở cùng trung tâm.</p>
     */
    @Transactional(readOnly = true)
    public AccountDetail detail(CrmAccount account, CrmScope scope) {
        List<CrmContact> contacts = contactRepository.findAll(CrmContactSpecs.visibleTo(scope)
                .and((root, query, cb) -> cb.equal(root.get("accountId"), account.getId())));
        // Deal theo cùng luật: deal ngoài phạm vi không lộ giá trị cho người không được thấy.
        var deals = dealService.visibleDealsOf(account.getId(), scope);
        var moovos = moovOs(account);
        var talent = talent(account, scope);
        return new AccountDetail(account.getId(), account.getName(), account.getCountry(), account.getSubdivisionCode(),
                account.getPartnerId(), account.getOwnerUserId(), account.getCreatedAt(),
                contacts.stream().map(contactService::toSummary).toList(), deals,
                moovos, talent, suggestionService.suggest(account, moovos, talent));
    }

    private com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.UsageBrief usage(Integer accountId, Integer partnerId) {
        // Khớp cả partner_id: account vừa nối sang tenant khác thì số liệu tính cho tenant cũ không được hiện (chờ lần tính đêm sau).
        var rows = jdbc.query("SELECT active_students, open_classes, last_activity_at, computed_at FROM crm_account_usage WHERE account_id = ? AND partner_id = ?",
                (rs, i) -> new com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.UsageBrief(rs.getInt(1), rs.getInt(2),
                        rs.getTimestamp(3) == null ? null : rs.getTimestamp(3).toLocalDateTime(), rs.getTimestamp(4).toLocalDateTime()),
                accountId, partnerId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private MoovOsBlock moovOs(CrmAccount account) {
        if (account.getPartnerId() == null) return null;
        Partner partner = partnerRepository.findById(account.getPartnerId()).orElse(null);
        if (partner == null) return null;
        var invoices = invoiceRepository.findByPartnerIdOrderByCreatedAtDesc(partner.getId()).stream()
                .limit(RECENT_INVOICES)
                .map(i -> new InvoiceBrief(i.getOrderId(), i.getPlanName(), i.getTotalAmount(), i.getCurrency(),
                        i.getPaymentStatus(), i.getPaymentDate()))
                .toList();
        return new MoovOsBlock(partner.getId(), partner.getName(), partner.getPlanName(),
                partner.getSubscriptionExpiry(), invoices, usage(account.getId(), partner.getId()));
    }

    /**
     * Yêu cầu tuyển dụng không gắn partner_id (xem {@code EmployerInquiry}); nối qua người liên hệ có nguồn
     * EMPLOYER_INQUIRY của chính trung tâm này. Placement đi theo partner nên chỉ có khi account đã nối tenant.
     */
    private TalentBlock talent(CrmAccount account, CrmScope scope) {
        List<Integer> inquiryIds = contactRepository.findAll(CrmContactSpecs.visibleTo(scope).and((root, query, cb) -> cb.and(
                        cb.equal(root.get("accountId"), account.getId()),
                        cb.equal(root.get("source"), CrmSource.EMPLOYER_INQUIRY),
                        cb.isNotNull(root.get("sourceRefId")))))
                .stream().map(CrmContact::getSourceRefId).distinct().toList();
        var inquiries = inquiryRepository.findAllById(inquiryIds).stream()
                .map(q -> new InquiryBrief(q.getId(), String.valueOf(q.getStatus()), q.getCreatedAt()))
                .toList();
        long placements = account.getPartnerId() == null ? 0
                : placementRepository.findByRootPartnerIdAndEndedAtIsNull(account.getPartnerId()).size();
        if (inquiries.isEmpty() && placements == 0) return null;
        return new TalentBlock(inquiries, placements);
    }
}
