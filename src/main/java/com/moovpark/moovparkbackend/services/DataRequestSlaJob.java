package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.DataDeletionRequest;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.DataDeletionRequestStatus;
import com.moovpark.moovparkbackend.repositories.DataDeletionRequestRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Nhắc chủ trung tâm các yêu cầu quyền dữ liệu của phụ huynh sắp (trong 3 ngày) hoặc đã quá hạn xử lý (A13-03). Mỗi yêu cầu
 * chỉ nhắc một lần ({@code sla_reminded_at}); một trung tâm nhận một thông báo gộp theo số yêu cầu.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DataRequestSlaJob {

    static final int WARN_DAYS = 3;

    private final DataDeletionRequestRepository requestRepository;
    private final PartnerRepository partnerRepository;
    private final NotificationService notificationService;

    @Scheduled(cron = "${app.privacy.sla-cron:0 0 8 * * *}")
    public void run() {
        int reminded = remind(LocalDateTime.now());
        if (reminded > 0) log.info("Data request SLA: reminded owners about {} request(s)", reminded);
    }

    /** @return số yêu cầu vừa được nhắc */
    @Transactional
    public int remind(LocalDateTime now) {
        List<DataDeletionRequest> due = requestRepository.findByStatusAndDueAtBeforeAndSlaRemindedAtIsNull(
                DataDeletionRequestStatus.PENDING, now.plusDays(WARN_DAYS));
        Map<Integer, List<DataDeletionRequest>> byRoot = new TreeMap<>();
        for (DataDeletionRequest r : due) {
            if (r.getRootTenantId() != null) byRoot.computeIfAbsent(r.getRootTenantId(), k -> new java.util.ArrayList<>()).add(r);
        }
        int reminded = 0;
        for (var entry : byRoot.entrySet()) {
            Integer ownerUserId = partnerRepository.findById(entry.getKey()).map(Partner::getUserId).orElse(null);
            if (ownerUserId == null) continue;
            try {
                notificationService.notifyStaffUser(entry.getKey(), ownerUserId, StaffNotice.DATA_REQUEST_DUE,
                        String.valueOf(entry.getValue().size()), "/data-requests");
            } catch (Exception ex) {
                log.warn("Could not notify root {} about data requests: {}", entry.getKey(), ex.getMessage());
                continue;
            }
            for (DataDeletionRequest r : entry.getValue()) {
                r.setSlaRemindedAt(now);
                requestRepository.save(r);
                reminded++;
            }
        }
        return reminded;
    }
}
