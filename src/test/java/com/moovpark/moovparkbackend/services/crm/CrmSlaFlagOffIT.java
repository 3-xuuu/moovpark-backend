package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmSlaStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Cờ `app.crm.sla.enabled=false`: không tạo lần đo mới và web nhận `features.sla=false`. */
@SpringBootTest(properties = {"app.crm.scope-enabled=true", "app.crm.leads.enabled=false", "app.crm.sla.enabled=false",
        "app.crm.sla.delay-ms=86400000", "app.crm.sla.initial-delay-ms=86400000"})
@ActiveProfiles("test")
class CrmSlaFlagOffIT extends CrmScopeTestSupport {

    @Autowired CrmMetaService metaService;

    @Test
    @DisplayName("Tắt cờ SLA: không bắt đầu đo và config trả features.sla=false")
    void disabledFlagDoesNotStartSla() {
        String cc = "AS";
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        territory(rep, cc, UserRole.SYSTEM_SALES, false);

        Integer id = contactService.create(new CreateContact("sla-off-" + uid() + "@example.com", "TT " + uid(), "Lan", null,
                null, cc, "test")).id();

        CrmContact c = contactRepository.findById(id).orElseThrow();
        assertEquals(rep.getId(), c.getOwnerUserId());
        assertEquals(CrmSlaStatus.NONE, c.getSlaStatus());
        assertNull(c.getSlaDueAt());
        assertFalse(metaService.config().features().get("sla"));
    }
}
