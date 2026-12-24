package com.moovpark.moovparkbackend.services.portal.catalog;

import com.google.cloud.storage.Blob;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.moovpark.moovparkbackend.services.storage.StorageUrlSigner;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.InputStreamResource;
import org.springframework.stereotype.Component;

import java.nio.channels.Channels;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Objects are {@code uploads/docs/franchise-catalogs/<key>/<uuid>.pdf}: the private bucket when one is
 * configured, otherwise the main bucket under a name nobody can guess. The bucket listing is the only
 * record of what exists, so there is no table to keep in step with it.
 */
@Component
@ConditionalOnProperty(name = "app.file-service.mode", havingValue = "gcs", matchIfMissing = true)
@RequiredArgsConstructor
public class GcsCatalogFileStore implements CatalogFileStore {

    static final String PREFIX = "uploads/docs/franchise-catalogs/";
    private static final String ORIGINAL_NAME = "originalName";

    private final Storage storage;
    private final StorageUrlSigner urlSigner;

    @Value("${app.gcs.bucket-name}")
    private String mainBucket;

    @Override
    public List<StoredCatalog> list() {
        return newest(PREFIX).entrySet().stream()
                .map(entry -> {
                    Blob blob = entry.getValue();
                    Map<String, String> metadata = blob.getMetadata();
                    String name = metadata == null ? null : metadata.get(ORIGINAL_NAME);
                    return new StoredCatalog(entry.getKey(), name, blob.getSize(), createdAt(blob));
                })
                .toList();
    }

    @Override
    public Optional<CatalogContent> open(String key) {
        Blob blob = newest(PREFIX + key + "/").get(key);
        if (blob == null) return Optional.empty();
        // Streamed: these PDFs run to tens of megabytes.
        var stream = Channels.newInputStream(storage.reader(blob.getBlobId()));
        return Optional.of(new CatalogContent(new InputStreamResource(stream), blob.getSize()));
    }

    @Override
    public void save(String key, String originalName, byte[] pdf) {
        List<Blob> previous = objects(PREFIX + key + "/");
        BlobInfo info = BlobInfo.newBuilder(BlobId.of(buckets().get(0), PREFIX + key + "/" + UUID.randomUUID() + ".pdf"))
                .setContentType("application/pdf")
                .setCacheControl("private, no-store, max-age=0")
                .setContentDisposition("attachment")
                .setMetadata(Map.of(ORIGINAL_NAME, originalName == null ? "" : originalName))
                .build();
        storage.create(info, pdf);
        // The new object is written first: a failure above leaves the old file in place.
        previous.forEach(blob -> storage.delete(blob.getBlobId()));
    }

    @Override
    public void delete(String key) {
        objects(PREFIX + key + "/").forEach(blob -> storage.delete(blob.getBlobId()));
    }

    /** Where to write first; files uploaded before a private bucket existed are still read and removed. */
    private List<String> buckets() {
        return urlSigner.hasPrivateBucket()
                ? List.of(urlSigner.privateBucketName(), mainBucket)
                : List.of(mainBucket);
    }

    private List<Blob> objects(String prefix) {
        List<Blob> found = new ArrayList<>();
        for (String bucket : buckets()) {
            storage.list(bucket, Storage.BlobListOption.prefix(prefix)).iterateAll().forEach(found::add);
        }
        return found;
    }

    private Map<String, Blob> newest(String prefix) {
        Map<String, Blob> byKey = new HashMap<>();
        objects(prefix).stream()
                .sorted(Comparator.comparing(GcsCatalogFileStore::createdAt))
                .forEach(blob -> {
                    String rest = blob.getName().substring(PREFIX.length());
                    int slash = rest.indexOf('/');
                    if (slash > 0) byKey.put(rest.substring(0, slash), blob);
                });
        return byKey;
    }

    private static Instant createdAt(Blob blob) {
        var time = blob.getCreateTimeOffsetDateTime();
        return time == null ? Instant.EPOCH : time.toInstant();
    }
}
