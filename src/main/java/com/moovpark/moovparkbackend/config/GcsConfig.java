package com.moovpark.moovparkbackend.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageOptions;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

/**
 * GcsConfig — tao bean {@link Storage} noi voi Google Cloud Storage.
 *
 * WHY doc credentials tu JSON string (khong phai file path):
 *   - Deploy qua Docker/CI: nhet service-account JSON vao 1 bien env
 *     (GCS_CREDENTIALS_JSON) tien hon mount file. Cung pattern voi FCM_SERVICE_ACCOUNT_JSON.
 *   - Local dev de rong -> app van boot (bean tao voi Application Default Credentials neu co,
 *     hoac fail ro rang luc upload dau tien thay vi chet luc boot).
 */
@Configuration
@Slf4j
public class GcsConfig {

    @Value("${app.gcs.project-id:}")
    private String projectId;

    @Value("${app.gcs.credentials-json:}")
    private String credentialsJson;

    @Bean
    public Storage storage() throws Exception {
        StorageOptions.Builder builder = StorageOptions.newBuilder();
        if (projectId != null && !projectId.isBlank()) {
            builder.setProjectId(projectId);
        }
        if (credentialsJson != null && !credentialsJson.isBlank()) {
            GoogleCredentials creds = GoogleCredentials.fromStream(
                    new ByteArrayInputStream(credentialsJson.getBytes(StandardCharsets.UTF_8)));
            builder.setCredentials(creds);
        } else {
            // Local/CI khong set env -> dua vao Application Default Credentials (gcloud auth).
            // Chua cau hinh gi -> upload dau tien nem loi ro rang, KHONG chet luc boot.
            log.warn("app.gcs.credentials-json rong -> dung Application Default Credentials.");
        }
        return builder.build().getService();
    }
}
