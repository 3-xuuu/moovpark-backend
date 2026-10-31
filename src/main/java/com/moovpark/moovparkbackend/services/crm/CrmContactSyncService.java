package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmResponses.SyncResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.EmployerInquiry;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.EmployerInquiryRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.crm.CrmContactService.UpsertCommand;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.EnumSet;

/**
 * Kéo khách vào CRM từ dữ liệu đã có sẵn: trung tâm trên hệ thống và người đăng ký đăng tin tuyển trên Talent.
 * Chạy lại bao nhiêu lần cũng không tạo trùng (upsert theo email).
 *
 * <p>Không dùng {@code @Transactional} bao cả lượt: mỗi khách tự có transaction trong
 * {@link CrmContactService#upsert}, nên một email hỏng không làm mất cả lô và lô lớn không giữ transaction dài.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmContactSyncService {

    private static final int BATCH = 500;
    /** Chỉ lấy tài khoản gốc của trung tâm; chi nhánh (PARTNER) dùng chung liên hệ với trung tâm mẹ. */
    private static final EnumSet<PartnerType> SYNCED_TYPES = EnumSet.of(PartnerType.CENTER, PartnerType.COMPLEX);

    private final PartnerRepository partnerRepository;
    private final EmployerInquiryRepository employerInquiryRepository;
    private final CrmContactService contactService;

    public SyncResult syncAll() {
        SyncResult partners = syncPartners();
        SyncResult inquiries = syncEmployerInquiries();
        return new SyncResult(partners.created() + inquiries.created(),
                partners.existing() + inquiries.existing(),
                partners.skippedNoEmail() + inquiries.skippedNoEmail());
    }

    public SyncResult syncPartners() {
        int created = 0, existing = 0, skipped = 0;
        int page = 0;
        Page<Partner> batch;
        do {
            batch = partnerRepository.findByTypeIn(SYNCED_TYPES, PageRequest.of(page++, BATCH, Sort.by("id")));
            for (Partner p : batch) {
                if (p.getStatus() == PartnerStatus.REJECTED || isBlank(p.getEmail())) {
                    skipped++;
                    continue;
                }
                Boolean wasCreated = upsert(new UpsertCommand(p.getEmail(), p.getName(), null, p.getPhone(),
                        p.getProvince(), p.getCountry(), CrmSource.PARTNER, p.getId(), p.getId(),
                        "Trung tâm đã đăng ký trên hệ thống MoovPark"));
                if (wasCreated == null) skipped++;
                else if (wasCreated) created++;
                else existing++;
            }
        } while (batch.hasNext());
        log.info("[CRM-SYNC] partners: created={} existing={} skipped={}", created, existing, skipped);
        return new SyncResult(created, existing, skipped);
    }

    public SyncResult syncEmployerInquiries() {
        int created = 0, existing = 0, skipped = 0;
        for (EmployerInquiry q : employerInquiryRepository.findAllByOrderByCreatedAtDesc()) {
            if (isBlank(q.getEmail())) {
                skipped++;
                continue;
            }
            Boolean wasCreated = upsert(new UpsertCommand(q.getEmail(), q.getCenterName(), q.getName(), q.getPhone(),
                    null, null, CrmSource.EMPLOYER_INQUIRY, q.getId(), null,
                    "Tự đăng ký đăng tin tuyển gia sư trên Talent"));
            if (wasCreated == null) skipped++;
            else if (wasCreated) created++;
            else existing++;
        }
        log.info("[CRM-SYNC] employer inquiries: created={} existing={} skipped={}", created, existing, skipped);
        return new SyncResult(created, existing, skipped);
    }

    /** @return true nếu tạo mới, false nếu khách đã có, null nếu email của bản ghi gốc hỏng (bỏ qua, không dừng cả lô). */
    private Boolean upsert(UpsertCommand cmd) {
        try {
            return contactService.upsert(cmd).created();
        } catch (BusinessException invalidEmail) {
            // Không ghi email vào log (PII), chỉ ghi nguồn và id bản ghi gốc.
            log.warn("[CRM-SYNC] bỏ qua {} #{}: {}", cmd.source(), cmd.sourceRefId(),
                    "CRM_CONTACT_ERASED".equals(invalidEmail.getErrorCode()) ? "địa chỉ đã xoá theo GDPR" : "email không hợp lệ");
            return null;
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
