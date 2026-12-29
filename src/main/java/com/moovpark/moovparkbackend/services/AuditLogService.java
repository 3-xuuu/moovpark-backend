package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.AuditLog;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.AuditLogRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * AuditLogService — ghi 1 dòng audit log, gọi từ
 * {@link com.moovpark.moovparkbackend.security.AuditLogFilter} sau mỗi request GHI hoặc
 * ĐỌC (GET) có JWT hợp lệ.
 *
 * WHY tách khỏi filter?
 * -> Filter không phải Spring-managed proxy target chuẩn cho @Async (self-invocation
 *    trong cùng class không kích hoạt proxy AOP) — tách method @Async ra bean riêng
 *    để Spring proxy hoạt động đúng.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuditLogService {

    private static final com.fasterxml.jackson.databind.ObjectMapper JSON = new com.fasterxml.jackson.databind.ObjectMapper();

    private final AuditLogRepository auditLogRepository;
    private final PartnerRepository partnerRepository;
    private final UserRepository userRepository;
    private final CallerContextService callerContextService;

    @Async("auditLogExecutor")
    public void record(String actorUsername, String actorRole, Integer actorPartnerId,
                        String httpMethod, String path, String queryString, int statusCode, String ipAddress,
                        String changeDetail) {
        try {
            AuditLog entry = AuditLog.builder()
                    .actorUsername(actorUsername)
                    .actorRole(actorRole)
                    .actorPartnerId(actorPartnerId)
                    .rootPartnerId(resolveRootPartnerId(actorPartnerId))
                    .httpMethod(httpMethod)
                    .path(path)
                    .queryString(com.moovpark.moovparkbackend.utils.AuditQueryRedactor.redact(queryString))
                    .statusCode(statusCode)
                    .ipAddress(ipAddress)
                    .changeDetail(changeDetail)
                    .build();
            auditLogRepository.save(entry);
        } catch (Exception ex) {
            // Audit log KHÔNG được làm vỡ request thật (đã trả response rồi) — chỉ log lỗi.
            log.warn("AuditLogService: failed to persist audit log for path={}: {}", path, ex.getMessage());
        }
    }

    /**
     * TC-A-02: a refused sign-in. The tenant is looked up from the account (here, off the request thread, so response
     * time does not reveal whether the account exists); unknown accounts stay visible to system admins only.
     */
    @Async("auditLogExecutor")
    public void recordSignInFailure(String username, String reason, String path, int statusCode, String ipAddress) {
        try {
            String actor = username == null ? "" : username.strip();
            if (actor.length() > 255) actor = actor.substring(0, 255);
            Integer partnerId = tenantOf(actor);
            var change = java.util.Map.of("signIn", java.util.Collections.singletonMap("after", reason));
            auditLogRepository.save(AuditLog.builder()
                    .actorUsername(actor)
                    .actorPartnerId(partnerId)
                    .rootPartnerId(resolveRootPartnerId(partnerId))
                    .httpMethod("POST")
                    .path(path)
                    .statusCode(statusCode)
                    .ipAddress(ipAddress)
                    .changeDetail(JSON.writeValueAsString(change))
                    .build());
        } catch (Exception ex) {
            log.warn("AuditLogService: failed to persist sign-in failure for path={}: {}", path, ex.getMessage());
        }
    }

    private Integer tenantOf(String username) {
        return userRepository.findByUsername(username).map(user -> {
            try {
                return callerContextService.resolve(user).partnerId();
            } catch (RuntimeException noProfile) {
                return null;
            }
        }).orElse(null);
    }

    /** Zone con → resolve lên Center/Complex gốc, mirror PlanQuotaValidator/TrialReadOnlyFilter. */
    private Integer resolveRootPartnerId(Integer actorPartnerId) {
        if (actorPartnerId == null || actorPartnerId == 0) return null;
        Partner caller = partnerRepository.findById(actorPartnerId).orElse(null);
        if (caller == null) return null;
        return caller.getParentId() != null ? caller.getParentId() : caller.getId();
    }
}
