package com.moovpark.moovparkbackend.services.impl;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.repositories.TenantStorageObjectRepository;
import com.moovpark.moovparkbackend.services.storage.StorageUrlSigner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** TC-M-09: private kinds go to the private bucket without public cache headers; public kinds do not change. */
class GcsFileServiceImplPrivateStorageTest {

    private static final byte[] PDF = "%PDF-1.4\n%test\n".getBytes();
    private Storage storage;
    private TenantStorageObjectRepository tracked;

    private GcsFileServiceImpl service(String privateBucket) {
        storage = mock(Storage.class);
        tracked = mock(TenantStorageObjectRepository.class);
        var signer = new StorageUrlSigner(storage, "main", privateBucket, "https://cdn.test", 3600);
        var svc = new GcsFileServiceImpl(storage, tracked, signer);
        ReflectionTestUtils.setField(svc, "bucket", "main");
        ReflectionTestUtils.setField(svc, "publicBaseUrl", "https://cdn.test");
        return svc;
    }

    private BlobInfo uploaded() {
        var captor = ArgumentCaptor.forClass(BlobInfo.class);
        verify(storage).create(captor.capture(), any(byte[].class));
        return captor.getValue();
    }

    private static MockMultipartFile pdf() {
        return new MockMultipartFile("file", "a.pdf", "application/pdf", PDF);
    }

    @Test
    void privateDocumentGoesToThePrivateBucketWithNoPublicCache() {
        var svc = service("priv");
        String url = svc.saveDocumentFile(pdf(), "uploads/docs", 1024 * 1024);
        BlobInfo info = uploaded();
        assertThat(info.getBucket()).isEqualTo("priv");
        assertThat(info.getCacheControl()).isEqualTo("private, no-store, max-age=0");
        assertThat(url).startsWith("https://storage.googleapis.com/priv/uploads/docs/").endsWith(".pdf");
    }

    @Test
    void privateKindStaysInTheMainBucketUntilAPrivateBucketIsConfigured() {
        var svc = service("");
        String url = svc.saveDocumentFile(pdf(), "uploads/docs", 1024 * 1024);
        BlobInfo info = uploaded();
        assertThat(info.getBucket()).isEqualTo("main");
        assertThat(info.getCacheControl()).isEqualTo("private, no-store, max-age=0");
        assertThat(url).startsWith("https://cdn.test/uploads/docs/");
    }

    @Test
    void publicFoldersKeepTheCdnUrlAndLongCache() {
        var svc = service("priv");
        String url = svc.saveDocumentFile(pdf(), "course/documents", 1024 * 1024);
        BlobInfo info = uploaded();
        assertThat(info.getBucket()).isEqualTo("main");
        assertThat(info.getCacheControl()).isEqualTo("public, max-age=31536000, immutable");
        assertThat(url).startsWith("https://cdn.test/course/documents/");
    }

    @Test
    void deleteResolvesObjectsInEitherBucketAndIgnoresForeignUrls() {
        var svc = service("priv");
        svc.deleteFile("https://storage.googleapis.com/priv/uploads/docs/x.pdf");
        verify(storage).delete(BlobId.of("priv", "uploads/docs/x.pdf"));
        svc.deleteFile("https://cdn.test/uploads/a.png");
        verify(storage).delete(BlobId.of("main", "uploads/a.png"));
        svc.deleteFile("https://evil.example/uploads/a.png");
        svc.deleteFile("https://storage.googleapis.com/evil/uploads/a.png");
        verifyNoMoreInteractions(storage);
    }

    @Test
    void deletePrivateFileRejectsUnknownLocationsAndRemovesTheTrackedRow() {
        var svc = service("priv");
        String url = "https://storage.googleapis.com/priv/uploads/docs/x.pdf";
        svc.deletePrivateFile(url);
        verify(storage).delete(BlobId.of("priv", "uploads/docs/x.pdf"));
        verify(tracked).deleteByFileUrl(url);
        assertThatThrownBy(() -> svc.deletePrivateFile("https://storage.googleapis.com/evil/x.pdf"))
                .isInstanceOf(BusinessException.class);
    }
}
