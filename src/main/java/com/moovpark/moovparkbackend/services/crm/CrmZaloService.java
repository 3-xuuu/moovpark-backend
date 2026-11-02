package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.regex.Pattern;

/** Việc quản trị Zalo OA: gắn id Zalo vào khách, xem trạng thái kết nối, thay token. */
@Service
@RequiredArgsConstructor
public class CrmZaloService {

    private static final Pattern ZALO_ID = Pattern.compile("^[0-9A-Za-z_-]{3,40}$");

    public record Status(boolean enabled, String provider, ZaloTokenService.Status token) {
    }

    private final CrmContactService contactService;
    private final CrmContactRepository contactRepository;
    private final CrmAuditService auditService;
    private final ZaloTokenService tokenService;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Value("${app.crm.zalo.enabled:false}")
    private boolean enabled;
    @Value("${app.crm.zalo.provider:log}")
    private String provider;

    public Status status() {
        return new Status(enabled, provider, tokenService.status());
    }

    /**
     * Gắn (hoặc gỡ, khi {@code zaloUserId} trống) id Zalo của khách. Một id chỉ thuộc một khách: đã thuộc khách khác thì 409,
     * kể cả khi người gắn không xem được khách kia (thông báo chung, không lộ ai).
     */
    @Transactional
    public void link(Integer contactId, String zaloUserId, Integer actorUserId) {
        CrmContact contact = contactService.require(contactId);
        String id = zaloUserId == null || zaloUserId.isBlank() ? null : zaloUserId.trim();
        if (id != null && !ZALO_ID.matcher(id).matches()) {
            throw new BusinessException("CRM_ZALO_ID_INVALID", "Id Zalo gồm 3-40 ký tự chữ, số, gạch");
        }
        if (id != null) {
            var other = contactRepository.findByZaloUserId(id);
            if (other.isPresent() && !other.get().getId().equals(contactId)) {
                CrmContact holder = other.get();
                if (holder.getEmail() == null || !holder.getEmail().endsWith("@zalo.invalid")) {
                    throw new ConflictException("CRM_ZALO_ID_TAKEN", "Id Zalo này đã được gắn cho một khách khác");
                }
                // Người nhắn Zalo trước khi được liên kết đã thành "khách lạ" giữ id. Sales biết khách thật là ai: chuyển id, tin
                // và việc trả lời của khách lạ sang khách thật (không có đường nào khác để nối, id là duy nhất).
                holder.setZaloUserId(null);
                contactRepository.saveAndFlush(holder);
                jdbc.update("UPDATE crm_messages SET contact_id = ? WHERE contact_id = ? AND channel = 'ZALO'", contactId, holder.getId());
                jdbc.update("UPDATE crm_tasks SET contact_id = ? WHERE contact_id = ? AND source = 'REPLY' AND type = 'ZALO'", contactId, holder.getId());
                auditService.record(CrmAuditService.ZALO_LINK, actorUserId, holder.getId(), null, Map.of("movedTo", contactId));
            }
        }
        contact.setZaloUserId(id);
        contactRepository.saveAndFlush(contact);
        auditService.record(CrmAuditService.ZALO_LINK, actorUserId, contactId, null, Map.of("linked", id != null));
    }

    @Transactional
    public ZaloTokenService.Status setTokens(String accessToken, String refreshToken, long expiresInSeconds, Integer actorUserId) {
        if (expiresInSeconds < 60 || expiresInSeconds > 31_536_000L) {
            throw new BusinessException("CRM_ZALO_TOKEN_EXPIRY_INVALID", "expiresInSeconds từ 60 đến 31.536.000");
        }
        ZaloTokenService.Status status = tokenService.store(accessToken, refreshToken, expiresInSeconds, actorUserId);
        // Nhật ký không chứa token.
        auditService.record(CrmAuditService.ZALO_TOKEN_SET, actorUserId, null, null, Map.of("expiresInSeconds", expiresInSeconds));
        return status;
    }
}
