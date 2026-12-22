package com.moovpark.moovparkbackend.services;

import com.google.cloud.storage.Blob;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.Storage;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.services.talent.TalentAlertTokens;
import com.moovpark.moovparkbackend.services.talent.TalentFileLinks;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.URI;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** B10: link CV / chứng chỉ có chữ ký, hết hạn, chỉ đúng hai thư mục talent, không đọc được đường dẫn khác. */
class TalentFileLinksTest {

    private static final String CDN = "https://cdn.test";

    private Storage storage;
    private TalentFileLinks links;
    private TalentAlertTokens signer;

    @BeforeEach
    void setUp() {
        signer = new TalentAlertTokens();
        ReflectionTestUtils.setField(signer, "indexKeyBase64", Base64.getEncoder().encodeToString(new byte[32]));
        ReflectionTestUtils.invokeMethod(signer, "init");
        storage = mock(Storage.class);
        links = new TalentFileLinks(signer, storage);
        ReflectionTestUtils.setField(links, "bucket", "bkt");
        ReflectionTestUtils.setField(links, "publicBaseUrl", CDN);
        ReflectionTestUtils.setField(links, "backendUrl", "https://api.test");
    }

    private static Map<String, String> query(String url) {
        return Arrays.stream(URI.create(url).getRawQuery().split("&")).map(p -> p.split("=", 2))
                .collect(Collectors.toMap(a -> a[0], a -> java.net.URLDecoder.decode(a[1], java.nio.charset.StandardCharsets.UTF_8)));
    }

    private String cvUrl() {
        return CDN + "/talent-cv/" + UUID.randomUUID() + ".pdf";
    }

    @Test
    @DisplayName("CV của talent thành link ký có hạn; dùng link đó mở được file")
    void signedLinkOpensFile() {
        String stored = cvUrl();
        String link = links.link(stored);
        assertThat(link).startsWith("https://api.test/api/public/talent/files?o=talent-cv%2F").doesNotContain(CDN);
        Map<String, String> q = query(link);
        Blob blob = mock(Blob.class);
        when(blob.getContent()).thenReturn(new byte[]{1, 2, 3});
        when(blob.getContentType()).thenReturn("application/pdf");
        when(storage.get(any(BlobId.class))).thenReturn(blob);
        var content = links.open(q.get("o"), Long.parseLong(q.get("e")), q.get("s"));
        assertThat(content.bytes()).containsExactly(1, 2, 3);
        assertThat(Long.parseLong(q.get("e"))).isBetween(Instant.now().getEpochSecond() + 800, Instant.now().getEpochSecond() + 1000);
    }

    @Test
    @DisplayName("Sửa tên file, sửa hạn hoặc hết hạn thì 403")
    void tamperedOrExpiredIsRejected() {
        Map<String, String> q = query(links.link(cvUrl()));
        long exp = Long.parseLong(q.get("e"));
        assertThatThrownBy(() -> links.open(q.get("o"), exp + 3600, q.get("s"))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> links.open("talent-cv/" + UUID.randomUUID() + ".pdf", exp, q.get("s"))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> links.open(q.get("o"), exp, "x")).isInstanceOf(ForbiddenException.class);
        long past = Instant.now().getEpochSecond() - 1;
        String object = q.get("o");
        String sig = signer.signature("talent-file", object + "|" + past);
        assertThatThrownBy(() -> links.open(object, past, sig)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("Chỉ talent-cv, talent-certificates, job-applications với tên UUID; đường dẫn khác hoặc ../ không ký, không mở")
    void onlyTalentFolders() {
        String avatar = CDN + "/avatars/" + UUID.randomUUID() + ".png";
        assertThat(links.link(avatar)).isEqualTo(avatar);
        String cert = CDN + "/talent-certificates/" + UUID.randomUUID() + ".jpg";
        assertThat(links.link(cert)).contains("/api/public/talent/files?o=");
        String oldApplyCv = CDN + "/job-applications/" + UUID.randomUUID() + ".pdf";
        assertThat(links.link(oldApplyCv)).contains("/api/public/talent/files?o=job-applications%2F").doesNotContain(CDN);
        String traversal = "talent-cv/../private/secret.pdf";
        long exp = Instant.now().getEpochSecond() + 100;
        String sig = signer.signature("talent-file", traversal + "|" + exp);
        assertThatThrownBy(() -> links.open(traversal, exp, sig)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("Rỗng thì null; URL ngoài kho của mình giữ nguyên; thiếu khoá ký thì không trả link")
    void edgeCases() {
        assertThat(links.link(null)).isNull();
        assertThat(links.link("  ")).isNull();
        assertThat(links.link("https://other.example/cv.pdf")).isEqualTo("https://other.example/cv.pdf");
        TalentAlertTokens noKey = new TalentAlertTokens();
        ReflectionTestUtils.invokeMethod(noKey, "init");
        TalentFileLinks locked = new TalentFileLinks(noKey, storage);
        ReflectionTestUtils.setField(locked, "publicBaseUrl", CDN);
        ReflectionTestUtils.setField(locked, "backendUrl", "https://api.test");
        assertThat(locked.link(cvUrl())).isNull();
    }
}
