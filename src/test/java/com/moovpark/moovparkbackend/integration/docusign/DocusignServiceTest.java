package com.moovpark.moovparkbackend.integration.docusign;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DocusignServiceTest {

    @Test
    @SuppressWarnings("unchecked")
    void investorIdentityTabsAreEditableAndPositionedAboveTemplateLines() throws Exception {
        DocusignService service = new DocusignService(null, null, null, null, null);
        Method signerMethod = DocusignService.class.getDeclaredMethod(
                "signer", String.class, String.class, String.class, String.class,
                String.class, int.class, String.class, boolean.class);
        signerMethod.setAccessible(true);

        Map<String, Object> signer = (Map<String, Object>) signerMethod.invoke(
                service, "1", "1", "Nguyen Van A", "investor@example.com",
                "investment-1", 232, "Dai dien phap luat", true);
        Map<String, Object> tabs = (Map<String, Object>) signer.get("tabs");

        assertFalse(tabs.containsKey("fullNameTabs"));
        List<Map<String, Object>> textTabs = (List<Map<String, Object>>) tabs.get("textTabs");
        assertEquals(2, textTabs.size());
        assertEquals("Investor full name", textTabs.get(0).get("tabLabel"));
        assertEquals("Nguyen Van A", textTabs.get(0).get("value"));
        assertEquals("false", textTabs.get(0).get("locked"));
        assertEquals("243", textTabs.get(0).get("yPosition"));
        assertEquals("Investor title", textTabs.get(1).get("tabLabel"));
        assertEquals("false", textTabs.get(1).get("locked"));
        assertEquals("263", textTabs.get(1).get("yPosition"));

        List<Map<String, Object>> dateTabs = (List<Map<String, Object>>) tabs.get("dateSignedTabs");
        assertEquals("281", dateTabs.get(0).get("yPosition"));
        assertEquals("dd/MM/yyyy", dateTabs.get(0).get("dateFormat"));
    }
}
