package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.ContactFilter;
import com.moovpark.moovparkbackend.dto.response.CrmBulkResponses.AuditEventView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.PageResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.CrmAuditEvent;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactSpecs;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.utils.CsvCells;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Xuất danh sách khách ra CSV theo bộ lọc, và đọc nhật ký kiểm toán.
 *
 * <p>Mặc định email và SĐT bị CHE như màn danh sách. Bản đầy đủ chỉ admin, phải ghi lý do, tối đa 3 lần mỗi ngày. Mọi lần xuất
 * ghi nhật ký CÙNG transaction với việc đọc dữ liệu: không ghi được nhật ký thì không có file. Khách đã xoá dữ liệu (GDPR) không
 * bao giờ có trong file.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmExportService {

    static final int MAX_ROWS = 5000;
    static final int FULL_EXPORTS_PER_DAY = 3;
    static final int MIN_REASON = 10;
    private static final int PAGE = 500;

    private final CrmContactRepository contactRepository;
    private final CrmAuditEventRepository auditRepository;
    private final CrmAuditService auditService;
    private final CrmBusinessCalendar calendar;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final jakarta.persistence.EntityManager em;

    /** Không gian khoá advisory của việc xuất đầy đủ ("CRMX"); phần thứ hai của khoá là id người dùng. */
    private static final int EXPORT_LOCK_NAMESPACE = 0x43524D58;

    /** Có BOM để Excel đọc đúng tiếng Việt; xuống dòng CRLF theo RFC 4180. */
    @Transactional
    public String exportContacts(ContactFilter filter, boolean full, String reason, User user, CrmScope scope) {
        String why = reason == null ? "" : reason.trim();
        if (full) {
            if (!CrmAccess.canExport(user)) throw new ForbiddenException("Chỉ admin được xuất bản đầy đủ (không che email/SĐT)");
            if (why.length() < MIN_REASON) {
                throw new BusinessException("CRM_EXPORT_REASON_REQUIRED", "Xuất bản đầy đủ cần ghi lý do, ít nhất " + MIN_REASON + " ký tự");
            }
            // Khoá theo người gọi tới hết transaction: đếm rồi mới ghi là hai bước, chạy song song thì mọi request cùng thấy "còn
            // lượt" và vượt hạn mức. "Hôm nay" theo múi giờ CRM (cùng cách với nút Hiện), không theo giờ máy chủ.
            jdbc.query("SELECT pg_advisory_xact_lock(?, ?)", rs -> { }, EXPORT_LOCK_NAMESPACE, user.getId());
            long today = auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(user.getId(),
                    CrmAuditService.CONTACTS_EXPORT, calendar.startOfDay(calendar.today()));
            if (today >= FULL_EXPORTS_PER_DAY) {
                throw new BusinessException("CRM_EXPORT_LIMIT", "Mỗi ngày xuất đầy đủ tối đa " + FULL_EXPORTS_PER_DAY + " lần");
            }
        }
        Specification<CrmContact> spec = CrmContactSpecs.fromFilter(filter, user.getId(), scope)
                .and((root, q, cb) -> cb.isNull(root.get("erasedAt")));
        long count = contactRepository.count(spec);
        if (count > MAX_ROWS) {
            throw new BusinessException("CRM_EXPORT_TOO_MANY", "Tối đa " + MAX_ROWS + " dòng mỗi file; bộ lọc này có " + count + ". Hãy lọc hẹp hơn");
        }

        StringBuilder sb = new StringBuilder("﻿");
        sb.append("id,center,contact,email,phone,province,country,source,stage,lifecycle,owner_user_id,score,tags,created_at\r\n");
        // Đọc theo khoá id (id > id cuối của lô trước), không OFFSET và không câu COUNT mỗi lô như `findAll(spec, Pageable)`.
        int lastId = 0;
        while (true) {
            final int after = lastId;
            List<CrmContact> batch = nextBatch(spec.and((root, q, cb) -> cb.greaterThan(root.<Integer>get("id"), after)));
            for (CrmContact c : batch) {
                lastId = c.getId();
                sb.append(CsvCells.number(c.getId())).append(',')
                        .append(CsvCells.text(c.getCenterName())).append(',')
                        .append(CsvCells.text(c.getContactName())).append(',')
                        .append(CsvCells.text(full ? c.getEmail() : CrmContactService.maskEmail(c.getEmail()))).append(',')
                        .append(CsvCells.text(full ? c.getPhone() : CrmContactService.maskPhone(c.getPhone()))).append(',')
                        .append(CsvCells.text(c.getProvince())).append(',')
                        .append(CsvCells.text(c.getCountry())).append(',')
                        .append(CsvCells.text(c.getSource().name())).append(',')
                        .append(CsvCells.text(c.getStage().name())).append(',')
                        .append(CsvCells.text(c.getLifecycle().name())).append(',')
                        .append(CsvCells.number(c.getOwnerUserId())).append(',')
                        .append(CsvCells.number(c.getScore())).append(',')
                        .append(CsvCells.text(String.join(";", c.getTags().stream().sorted().toList()))).append(',')
                        .append(CsvCells.text(c.getCreatedAt().toString())).append("\r\n");
            }
            if (batch.size() < PAGE) break;
        }
        auditService.record(full ? CrmAuditService.CONTACTS_EXPORT : CrmAuditService.CONTACTS_EXPORT_MASKED, user.getId(), null, null,
                full ? Map.of("rows", count, "scope", "contacts", "reason", why) : Map.of("rows", count, "scope", "contacts"));
        return sb.toString();
    }

    private List<CrmContact> nextBatch(Specification<CrmContact> spec) {
        var cb = em.getCriteriaBuilder();
        var query = cb.createQuery(CrmContact.class);
        var root = query.from(CrmContact.class);
        query.select(root).where(spec.toPredicate(root, query, cb)).orderBy(cb.asc(root.get("id")));
        return em.createQuery(query).setMaxResults(PAGE).getResultList();
    }

    /** Nhật ký kiểm toán (admin), mới nhất trước, lọc theo thao tác / người làm / khách / khoảng thời gian. */
    @Transactional(readOnly = true)
    public PageResult<AuditEventView> audit(String action, Integer actorUserId, Integer contactId, LocalDateTime from, LocalDateTime to,
                                            int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        Specification<CrmAuditEvent> spec = (root, q, cb) -> cb.conjunction();
        if (action != null && !action.isBlank()) spec = spec.and((r, q, cb) -> cb.equal(r.get("action"), action.trim()));
        if (actorUserId != null) spec = spec.and((r, q, cb) -> cb.equal(r.get("actorUserId"), actorUserId));
        if (contactId != null) spec = spec.and((r, q, cb) -> cb.equal(r.get("contactId"), contactId));
        if (from != null) spec = spec.and((r, q, cb) -> cb.greaterThanOrEqualTo(r.get("createdAt"), from));
        if (to != null) spec = spec.and((r, q, cb) -> cb.lessThan(r.get("createdAt"), to));
        var result = auditRepository.findAll(spec, PageRequest.of(safePage, safeSize,
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"))));
        return new PageResult<>(result.getContent().stream().map(e -> new AuditEventView(e.getId(), e.getAction(), e.getActorUserId(),
                e.getContactId(), e.getCampaignId(), e.getDetail(), e.getCreatedAt())).toList(), safePage, safeSize, result.getTotalElements());
    }
}
