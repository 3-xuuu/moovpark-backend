package com.moovpark.moovparkbackend.services.portal.catalog;

import com.google.api.gax.paging.Page;
import com.google.cloud.storage.Blob;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.moovpark.moovparkbackend.services.storage.StorageUrlSigner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GcsCatalogFileStoreTest {
    private final Storage storage = mock(Storage.class);
    private final StorageUrlSigner signer = mock(StorageUrlSigner.class);
    private final GcsCatalogFileStore store = new GcsCatalogFileStore(storage, signer);

    @BeforeEach
    void mainBucketOnly() {
        ReflectionTestUtils.setField(store, "mainBucket", "media");
    }

    @Test
    void theNewestObjectOfAKeyIsTheCurrentFile() {
        stored("media", blob("standard-vi", "old", 1, 10), blob("standard-vi", "new", 2, 20),
                blob("policy-en", "only", 1, 30));

        var byKey = store.list().stream()
                .collect(java.util.stream.Collectors.toMap(CatalogFileStore.StoredCatalog::key, file -> file));

        assertEquals(2, byKey.size());
        assertEquals("new", byKey.get("standard-vi").originalName());
        assertEquals(20, byKey.get("standard-vi").size());
    }

    @Test
    void savingWritesTheNewFileToThePrivateBucketBeforeRemovingTheOld() {
        when(signer.hasPrivateBucket()).thenReturn(true);
        when(signer.privateBucketName()).thenReturn("vault");
        Blob old = blob("standard-vi", "old", 1, 10);
        stored("vault");
        stored("media", old);

        store.save("standard-vi", "nest.pdf", "%PDF-".getBytes());

        ArgumentCaptor<BlobInfo> written = ArgumentCaptor.forClass(BlobInfo.class);
        InOrder order = inOrder(storage);
        order.verify(storage).create(written.capture(), any(byte[].class));
        order.verify(storage).delete(old.getBlobId());
        assertEquals("vault", written.getValue().getBucket());
        assertTrue(written.getValue().getName().startsWith("uploads/docs/franchise-catalogs/standard-vi/"));
        assertEquals("private, no-store, max-age=0", written.getValue().getCacheControl());
    }

    @SuppressWarnings("unchecked")
    private void stored(String bucket, Blob... blobs) {
        Page<Blob> page = mock(Page.class);
        when(page.iterateAll()).thenReturn(List.of(blobs));
        when(storage.list(eq(bucket), any(Storage.BlobListOption.class))).thenReturn(page);
    }

    private static Blob blob(String key, String name, int day, long size) {
        Blob blob = mock(Blob.class);
        String object = "uploads/docs/franchise-catalogs/" + key + "/" + name + ".pdf";
        when(blob.getName()).thenReturn(object);
        when(blob.getBlobId()).thenReturn(BlobId.of("media", object));
        when(blob.getMetadata()).thenReturn(Map.of("originalName", name));
        when(blob.getSize()).thenReturn(size);
        when(blob.getCreateTimeOffsetDateTime())
                .thenReturn(OffsetDateTime.parse("2026-12-0" + day + "T00:00:00Z"));
        return blob;
    }
}
