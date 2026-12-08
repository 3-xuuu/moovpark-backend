package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.CrmAuditEvent;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * Nhật ký thao tác nhạy cảm của CRM: hiện thông tin liên hệ, đổi đồng ý, xuất file, thao tác hàng loạt, mở lại cầu dao,
 * gửi thử.
 *
 * <p>WHY {@code MANDATORY}: nhật ký phải nằm trong CÙNG transaction với thao tác nó mô tả. Gọi ngoài transaction thì
 * lỗi ngay thay vì ghi riêng: nếu ghi riêng, thao tác có thể thành công mà nhật ký mất (hoặc ngược lại), và nhật ký
 * không còn đáng tin để trả lời "ai đã xem số điện thoại này". {@code AuditLogService} của app không thay được vì nó
 * chỉ ghi request HTTP, bất đồng bộ và được phép rơi bản ghi khi hàng đợi đầy.</p>
 *
 * <p>{@code detail} KHÔNG được chứa email/SĐT; chỉ lý do, số lượng, giá trị cũ/mới của trường không nhạy cảm.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmAuditService {

    public static final String GUARD_RESUME = "GUARD_RESUME";
    public static final String CONTACT_REVEAL = "CONTACT_REVEAL";
    public static final String CONSENT_CHANGE = "CONSENT_CHANGE";
    /** Đã gửi email xác nhận đồng ý nhận bản tin cho khách tick ô đồng ý ở form web (chưa phải đồng ý). */
    public static final String CONSENT_REQUESTED = "CONSENT_REQUESTED";
    public static final String CONTACTS_EXPORT = "CONTACTS_EXPORT";
    public static final String BULK_ACTION = "BULK_ACTION";
    /** Phase 4: xuất danh sách khách che email/SĐT (mọi nhân viên CRM); bản đầy đủ dùng {@link #CONTACTS_EXPORT}. */
    public static final String CONTACTS_EXPORT_MASKED = "CONTACTS_EXPORT_MASKED";
    public static final String TEST_SEND = "TEST_SEND";
    /** Nhân bản mẫu thư: mẫu mới độc lập, bản gốc không đổi. */
    public static final String TEMPLATE_DUPLICATED = "TEMPLATE_DUPLICATED";
    /** Gửi thử thất bại: không tính vào quota TEST_SEND thành công, giữ dấu vết lỗi. */
    public static final String TEST_SEND_FAILED = "TEST_SEND_FAILED";
    /** Thao tác trên chiến dịch nháp (sửa/xoá/hẹn giờ/gửi) để truy vết ai đã đổi nội dung. */
    public static final String CAMPAIGN_DRAFT_UPDATED = "CAMPAIGN_DRAFT_UPDATED";
    public static final String CAMPAIGN_DRAFT_DELETED = "CAMPAIGN_DRAFT_DELETED";
    public static final String CAMPAIGN_SCHEDULED = "CAMPAIGN_SCHEDULED";
    public static final String CAMPAIGN_SCHEDULE_STALE = "CAMPAIGN_SCHEDULE_STALE";
    public static final String CAMPAIGN_SENT = "CAMPAIGN_SENT";
    public static final String CAMPAIGN_CANCELLED = "CAMPAIGN_CANCELLED";
    /** Khách mới (hoặc chưa gán) được hệ thống chia cho một sales theo quy tắc vùng. */
    public static final String ROUTED = "ROUTED";
    /** Xoá dữ liệu cá nhân theo yêu cầu GDPR (Điều 17). */
    public static final String ERASED = "ERASED";
    /** Xuất toàn bộ dữ liệu của một khách theo yêu cầu GDPR (Điều 15, 20). */
    public static final String DATA_EXPORTED = "DATA_EXPORTED";

    /** Phase B: tạo deal, đổi vòng đời của khách, chạy backfill account/deal. */
    public static final String DEAL_CREATED = "DEAL_CREATED";
    public static final String LIFECYCLE_CHANGE = "LIFECYCLE_CHANGE";
    public static final String ACCOUNT_BACKFILL = "ACCOUNT_BACKFILL";

    /** Phase Z: gắn hoặc gỡ id Zalo của khách (id không đưa vào nhật ký). */
    public static final String ZALO_LINK = "ZALO_LINK";
    /** Phase Z: admin thay token của Zalo OA. */
    public static final String ZALO_TOKEN_SET = "ZALO_TOKEN_SET";
    /** Phase E2: gắn hoặc gỡ số WhatsApp của khách (số không đưa vào nhật ký). */
    public static final String WHATSAPP_LINK = "WHATSAPP_LINK";

    /** Phase E1: admin đăng ký webhook leadgen cho page Moov. Không ghi token. */
    public static final String META_PAGE_SUBSCRIBED = "META_PAGE_SUBSCRIBED";
    /** Phase E1: lead Meta nâng email giữ chỗ thành email thật (đổi danh tính liên hệ). */
    public static final String META_LEAD_EMAIL_UPGRADED = "META_LEAD_EMAIL_UPGRADED";

    /** Phase L: nhật ký vòng đời một lần gán lead. */
    public static final String ASSIGNED = "ASSIGNED";
    public static final String ACCEPTED = "ACCEPTED";
    public static final String DECLINED = "DECLINED";
    public static final String EXPIRED = "EXPIRED";
    public static final String TRANSFERRED = "TRANSFERRED";
    public static final String ESCALATED = "ESCALATED";
    public static final String RECLAIMED = "RECLAIMED";

    /** Phase D: mọi bước của báo giá và thay đổi khung chiết khấu. */
    public static final String QUOTE_CREATED = "QUOTE_CREATED";
    public static final String QUOTE_UPDATED = "QUOTE_UPDATED";
    public static final String QUOTE_SUBMITTED = "QUOTE_SUBMITTED";
    public static final String QUOTE_APPROVED_AUTO = "QUOTE_APPROVED_AUTO";
    public static final String QUOTE_APPROVED_L1 = "QUOTE_APPROVED_L1";
    public static final String QUOTE_APPROVED_L2 = "QUOTE_APPROVED_L2";
    public static final String QUOTE_REJECTED = "QUOTE_REJECTED";
    public static final String QUOTE_SENT = "QUOTE_SENT";
    public static final String QUOTE_ACCEPTED = "QUOTE_ACCEPTED";
    public static final String QUOTE_CUSTOMER_REJECTED = "QUOTE_CUSTOMER_REJECTED";
    public static final String QUOTE_EXPIRED = "QUOTE_EXPIRED";
    public static final String DISCOUNT_POLICY_CHANGED = "DISCOUNT_POLICY_CHANGED";
    /** Admin sửa hoặc xoá thị trường (lịch làm việc, SLA, người gửi, pháp nhân) ở màn Thị trường. */
    public static final String MARKET_CHANGED = "MARKET_CHANGED";
    /** Marketing hoặc admin tạo, sửa, xuất bản, đóng, nhân bản hoặc lưu trữ một form công khai. */
    public static final String FORM_CHANGED = "FORM_CHANGED";

    /** Phase 7a: vòng đời chuỗi và lượt đăng ký. */
    public static final String SEQUENCE_CREATED = "SEQUENCE_CREATED";
    public static final String SEQUENCE_UPDATED = "SEQUENCE_UPDATED";
    public static final String SEQUENCE_ARCHIVED = "SEQUENCE_ARCHIVED";
    public static final String SEQUENCE_ENROLLED = "SEQUENCE_ENROLLED";
    public static final String SEQUENCE_PAUSED = "SEQUENCE_PAUSED";
    public static final String SEQUENCE_RESUMED = "SEQUENCE_RESUMED";
    public static final String SEQUENCE_STOPPED = "SEQUENCE_STOPPED";

    private final CrmAuditEventRepository repository;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.MANDATORY)
    public CrmAuditEvent record(String action, Integer actorUserId, Integer contactId, Integer campaignId,
                                Map<String, ?> detail) {
        return repository.save(CrmAuditEvent.builder()
                .action(action).actorUserId(actorUserId).contactId(contactId).campaignId(campaignId)
                .detail(toJson(detail)).build());
    }

    private String toJson(Map<String, ?> detail) {
        if (detail == null || detail.isEmpty()) return null;
        try {
            return objectMapper.writeValueAsString(detail);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không ghi được chi tiết nhật ký CRM", e);
        }
    }
}
