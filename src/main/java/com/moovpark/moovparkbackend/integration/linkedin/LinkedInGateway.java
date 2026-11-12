package com.moovpark.moovparkbackend.integration.linkedin;

import com.fasterxml.jackson.databind.JsonNode;

/** Lấy nội dung một lead LinkedIn theo leadId/formId. */
public interface LinkedInGateway {

    /** Đã có token và URL lấy lead chưa. */
    boolean configured();

    JsonNode fetchLead(String leadId, String formId);
}
