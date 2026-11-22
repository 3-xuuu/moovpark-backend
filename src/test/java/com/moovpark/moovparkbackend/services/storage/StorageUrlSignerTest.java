package com.moovpark.moovparkbackend.services.storage;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.net.URL;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** TC-M-09: private objects are served through short-lived signed URLs, public ones are untouched. */
class StorageUrlSignerTest {

    private static final String MAIN = "moovpark-media";
    private static final String PRIVATE = "moovpark-private";
    private static final String CDN = "https://cdn.moovpark.com";

    private Storage storage;
    private StorageUrlSigner signer;

    @BeforeEach
    void setUp() throws Exception {
        storage = mock(Storage.class);
        when(storage.signUrl(any(BlobInfo.class), anyLong(), any(TimeUnit.class), any(Storage.SignUrlOption[].class)))
                .thenAnswer(inv -> new URL("https://storage.googleapis.com/" + ((BlobInfo) inv.getArgument(0)).getBucket()
                        + "/" + ((BlobInfo) inv.getArgument(0)).getName() + "?X-Goog-Signature=abc"));
        signer = new StorageUrlSigner(storage, MAIN, PRIVATE, CDN, 3600);
    }

    @Test
    void publicObjectsAndForeignUrlsAreReturnedUnchanged() {
        for (String url : new String[]{
                CDN + "/uploads/logo.png",
                "https://storage.googleapis.com/" + MAIN + "/partner/avatars/a.jpg",
                "https://storage.googleapis.com/other-bucket/lesson/attachments/a.png",
                "https://example.com/lesson/attachments/a.png", "", "  "}) {
            assertThat(signer.sign(url)).isEqualTo(url);
        }
        assertThat(signer.sign(null)).isNull();
        verifyNoInteractions(storage);
    }

    @Test
    void legacyPublicUrlOfPrivateKindIsSignedAgainstTheMainBucketWithDefaultTtl() {
        String legacy = "https://storage.googleapis.com/" + MAIN + "/lesson/attachments/a.png";
        assertThat(signer.sign(legacy)).contains("X-Goog-Signature").contains("/" + MAIN + "/lesson/attachments/a.png");
        var info = ArgumentCaptor.forClass(BlobInfo.class);
        verify(storage).signUrl(info.capture(), eq(3600L), eq(TimeUnit.SECONDS), any(Storage.SignUrlOption[].class));
        assertThat(info.getValue().getBlobId()).isEqualTo(BlobId.of(MAIN, "lesson/attachments/a.png"));

        assertThat(signer.sign(CDN + "/uploads/docs/x.pdf")).contains("X-Goog-Signature");
        assertThat(signer.sign(CDN + "/reports/r.pdf")).contains("X-Goog-Signature");
        assertThat(signer.sign(CDN + "/leave-requests/l.png")).contains("X-Goog-Signature");
    }

    @Test
    void anyObjectInThePrivateBucketIsSignedWhateverItsFolder() {
        String url = "https://storage.googleapis.com/" + PRIVATE + "/whatever/a.bin";
        assertThat(signer.sign(url)).contains("/" + PRIVATE + "/whatever/a.bin").contains("X-Goog-Signature");
    }

    @Test
    void ttlIsConfigurable() {
        var short60 = new StorageUrlSigner(storage, MAIN, "", CDN, 60);
        short60.sign(CDN + "/uploads/docs/x.pdf");
        verify(storage).signUrl(any(BlobInfo.class), eq(60L), eq(TimeUnit.SECONDS), any(Storage.SignUrlOption[].class));
    }

    @Test
    void signingFailureKeepsTheStoredUrlInsteadOfBreakingTheResponse() {
        when(storage.signUrl(any(BlobInfo.class), anyLong(), any(TimeUnit.class), any(Storage.SignUrlOption[].class)))
                .thenThrow(new IllegalStateException("no signer"));
        String url = CDN + "/uploads/docs/x.pdf";
        assertThat(signer.sign(url)).isEqualTo(url);
    }

    @Test
    void locateOnlyResolvesTheTwoConfiguredBuckets() {
        assertThat(signer.locate(CDN + "/uploads/a.png")).contains(BlobId.of(MAIN, "uploads/a.png"));
        assertThat(signer.locate("https://storage.googleapis.com/" + PRIVATE + "/x/y.pdf"))
                .contains(BlobId.of(PRIVATE, "x/y.pdf"));
        assertThat(signer.locate("https://storage.googleapis.com/evil/x/y.pdf")).isEmpty();
        assertThat(signer.locate(CDN + "/../etc/passwd")).isEmpty();
        assertThat(signer.locate(CDN + "/a.png?x=1")).isEmpty();
        assertThat(signer.locate(null)).isEmpty();
    }

    @Test
    void jacksonAnnotationSignsOnlyAnnotatedFields() throws Exception {
        StorageUrlSigner.install(signer);
        try {
            record Dto(@SignedFileUrl String fileUrl, String plain) {}
            String legacy = CDN + "/uploads/docs/x.pdf";
            var json = new ObjectMapper().readTree(new ObjectMapper().writeValueAsString(new Dto(legacy, legacy)));
            assertThat(json.get("fileUrl").asText()).contains("X-Goog-Signature");
            assertThat(json.get("plain").asText()).isEqualTo(legacy);
            assertThat(new ObjectMapper().writeValueAsString(new Dto(null, null))).isEqualTo("{\"fileUrl\":null,\"plain\":null}");
        } finally {
            StorageUrlSigner.install(null);
        }
    }

    @Test
    void jacksonAnnotationIsHarmlessWhenNoSignerIsInstalled() throws Exception {
        StorageUrlSigner.install(null);
        record Dto(@SignedFileUrl String fileUrl) {}
        String url = CDN + "/uploads/docs/x.pdf";
        assertThat(new ObjectMapper().readTree(new ObjectMapper().writeValueAsString(new Dto(url))).get("fileUrl").asText())
                .isEqualTo(url);
    }
}
