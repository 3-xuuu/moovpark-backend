package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.moovpark.moovparkbackend.dto.response.AcademicResponses.AttachmentResponse;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TenantStorageObject;
import com.moovpark.moovparkbackend.repositories.TenantStorageObjectRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.net.URL;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** TC-M-09: authorized delete of tenant uploads, and signed URLs written by the real Spring ObjectMapper. */
class UploadSignedUrlDeleteIT extends RoleAuditTestSupport {
    @MockBean Storage storage;
    @Autowired TenantStorageObjectRepository tracked;
    @Autowired ObjectMapper objectMapper;

    private String track(Partner root, String name) {
        String url = "https://cdn.example.test/uploads/docs/" + name + ".pdf";
        tracked.saveAndFlush(TenantStorageObject.builder().rootTenantId(root.getId()).fileUrl(url)
                .fileSizeBytes(10L).uploadKind("DOCUMENT").build());
        return url;
    }

    @Test
    void ownTenantDeletesObjectAndLedgerRowOthersAndParentsAreRefused() throws Exception {
        var rootA = rootCenter("up-a"); var rootB = rootCenter("up-b");
        String url = track(rootA, "owned");

        mockMvc.perform(delete("/api/upload").param("url", url)).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/upload").param("url", url).header("Authorization", bearer(ownerUserOf(rootB))))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/upload").param("url", url).header("Authorization", bearer(parentOf(rootA))))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/upload").param("url", url + "-missing")
                .header("Authorization", bearer(ownerUserOf(rootA)))).andExpect(status().isNotFound());
        verify(storage, never()).delete(any(BlobId.class));
        assertThat(tracked.findByFileUrl(url)).isPresent();

        mockMvc.perform(delete("/api/upload").param("url", url + "?X-Goog-Signature=abc")
                .header("Authorization", bearer(ownerUserOf(rootA)))).andExpect(status().isNoContent());
        verify(storage).delete(BlobId.of("test-bucket", "uploads/docs/owned.pdf"));
        assertThat(tracked.findByFileUrl(url)).isEmpty();
        mockMvc.perform(delete("/api/upload").param("url", url).header("Authorization", bearer(ownerUserOf(rootA))))
                .andExpect(status().isNotFound());
    }

    @Test
    void springObjectMapperSignsPrivateAttachmentsAndLeavesPublicFilesAlone() throws Exception {
        when(storage.signUrl(any(BlobInfo.class), anyLong(), any(TimeUnit.class), any(Storage.SignUrlOption[].class)))
                .thenReturn(new URL("https://storage.googleapis.com/test-bucket/lesson/attachments/a.png?X-Goog-Signature=abc"));
        String legacyPrivate = objectMapper.writeValueAsString(
                new AttachmentResponse(1, "https://cdn.example.test/lesson/attachments/a.png", "image/png", "d"));
        String publicFile = objectMapper.writeValueAsString(
                new AttachmentResponse(2, "https://cdn.example.test/uploads/logo.png", "image/png", "d"));
        assertThat(legacyPrivate).contains("X-Goog-Signature");
        assertThat(publicFile).contains("\"https://cdn.example.test/uploads/logo.png\"").doesNotContain("X-Goog-Signature");
    }
}
