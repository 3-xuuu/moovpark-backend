package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.config.CrmProperties;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmEmailKind;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.regex.Pattern;

/** Việc quản trị WhatsApp Cloud API: gắn số WhatsApp vào khách và xem trạng thái kết nối. */
@Service
@RequiredArgsConstructor
public class CrmWhatsAppService {

    /** wa_id của Cloud API là số quốc tế không dấu +, thường 8-15 chữ số; cho tối đa 20 để chịu số mở rộng. */
    private static final Pattern WHATSAPP_ID = Pattern.compile("^[0-9]{6,20}$");

    public record Status(boolean enabled, String provider, boolean configured, String phoneNumberId) {
    }

    private final CrmContactService contactService;
    private final CrmContactRepository contactRepository;
    private final CrmAuditService auditService;
    private final CrmAccessGuard guard;
    private final CrmProperties properties;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    public Status status() {
        CrmProperties.WhatsApp cfg = properties.whatsapp();
        boolean configured = cfg.phoneNumberId() != null && !cfg.phoneNumberId().isBlank()
                && cfg.accessToken() != null && !cfg.accessToken().isBlank();
        return new Status(cfg.enabled(), cfg.provider(), configured, cfg.phoneNumberId());
    }

    /**
     * Gắn (hoặc gỡ, khi {@code whatsappUserId} trống) số WhatsApp của khách. Một số chỉ thuộc một khách: đã thuộc khách khác
     * thì 409, kể cả khi người gắn không xem được khách kia (thông báo chung, không lộ ai).
     */
    @Transactional
    public void link(Integer contactId, String whatsappUserId, User actor) {
        CrmContact contact = contactService.require(contactId);
        String id = whatsappUserId == null || whatsappUserId.isBlank() ? null : whatsappUserId.trim();
        if (id != null && !WHATSAPP_ID.matcher(id).matches()) {
            throw new BusinessException("CRM_WHATSAPP_ID_INVALID", "Số WhatsApp gồm 6-20 chữ số, không dấu +");
        }
        if (id != null) {
            var other = contactRepository.findByWhatsAppUserId(id);
            if (other.isPresent() && !other.get().getId().equals(contactId)) {
                CrmContact holder = other.get();
                if (holder.getEmail() == null || !holder.getEmail().endsWith("@whatsapp.invalid")) {
                    throw new ConflictException("CRM_WHATSAPP_ID_TAKEN", "Số WhatsApp này đã được gắn cho một khách khác");
                }
                // Không cho sales lấy lịch sử của khách lạ ngoài vùng mình: họ phải thấy khách giữ số trước khi chuyển.
                try {
                    guard.requireVisible(holder.getId(), actor);
                } catch (ResourceNotFoundException ex) {
                    throw new ConflictException("CRM_WHATSAPP_ID_TAKEN", "Số WhatsApp này đã được gắn cho một khách khác");
                }
                holder.setWhatsAppUserId(null);
                holder.setEmailKind(CrmEmailKind.PLACEHOLDER);
                contactRepository.saveAndFlush(holder);
                jdbc.update("UPDATE crm_messages SET contact_id = ? WHERE contact_id = ? AND channel = 'WHATSAPP'", contactId, holder.getId());
                jdbc.update("UPDATE crm_tasks SET contact_id = ? WHERE contact_id = ? AND source = 'REPLY' AND type = 'WHATSAPP'", contactId, holder.getId());
                auditService.record(CrmAuditService.WHATSAPP_LINK, actor.getId(), holder.getId(), null, Map.of("movedTo", contactId));
            }
        }
        contact.setWhatsAppUserId(id);
        contactRepository.saveAndFlush(contact);
        auditService.record(CrmAuditService.WHATSAPP_LINK, actor.getId(), contactId, null, Map.of("linked", id != null));
    }
}
