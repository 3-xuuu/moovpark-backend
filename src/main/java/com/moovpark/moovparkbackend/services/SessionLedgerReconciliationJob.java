package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Đối chiếu hằng ngày số buổi trên thẻ với sổ buổi học (docs/VONG_DOI_HOC_VIEN_PLAN.md L2, §3.5). Lệch nghĩa là có chỗ sửa
 * {@code remaining_sessions} mà không qua sổ. Job chỉ BÁO (log lỗi + thông báo chủ trung tâm) chứ không tự sửa: tự sửa sẽ
 * che mất chỗ gây lệch, và chọn bên nào đúng là quyết định của người.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SessionLedgerReconciliationJob {

    private final SessionLedgerService sessionLedgerService;
    private final MoovPassKeyRepository keyRepository;
    private final PartnerRepository partnerRepository;
    private final NotificationService notificationService;

    @Scheduled(cron = "${app.attendance.reconciliation-cron:0 30 3 * * *}")
    public void run() {
        Map<Integer, Integer> perTenant = reconcile();
        if (!perTenant.isEmpty()) {
            log.error("Session ledger mismatch: {} tenant(s) affected {}", perTenant.size(), perTenant);
        }
    }

    /** @return số thẻ lệch theo trung tâm mẹ (rỗng = khớp hết) */
    public Map<Integer, Integer> reconcile() {
        Map<Integer, Integer> perTenant = new HashMap<>();
        for (Object[] row : sessionLedgerService.findKeysOutOfBalance()) {
            Integer keyId = ((Number) row[0]).intValue();
            log.error("Session ledger mismatch: key={}, onCard={}, ledger={}", keyId, row[1], row[2]);
            MoovPassKey key = keyRepository.findById(keyId).orElse(null);
            if (key == null || key.getPartnerId() == null) continue;
            Integer root = partnerRepository.findById(key.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
            if (root != null) perTenant.merge(root, 1, Integer::sum);
        }
        perTenant.forEach(this::notifyOwner);
        return perTenant;
    }

    private void notifyOwner(Integer rootId, Integer count) {
        try {
            Partner root = partnerRepository.findById(rootId).orElse(null);
            if (root == null || root.getUserId() == null) return;
            notificationService.notifyStaffUser(rootId, root.getUserId(), StaffNotice.SESSION_BALANCE_MISMATCH,
                    String.valueOf(count), "/admin/students");
        } catch (Exception ex) {
            log.warn("Không báo được lệch sổ buổi học cho trung tâm {}: {}", rootId, ex.getMessage());
        }
    }
}
