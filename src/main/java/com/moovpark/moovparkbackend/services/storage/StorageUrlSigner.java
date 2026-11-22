package com.moovpark.moovparkbackend.services.storage;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URL;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * TC-M-09: turns the canonical stored object URL into what a browser may use.
 *
 * <p>The DB keeps one canonical URL per file (never a signed one, so it does not expire and
 * {@code deleteByFileUrl} keeps matching). Private files are signed only when a response is
 * serialized ({@link SignedFileUrl}). Public files (avatars, logos, banners, site images) are
 * returned untouched.</p>
 *
 * <p>Migration path: a file counts as private when it lives in the private bucket OR sits under a
 * private folder prefix of the main bucket. So files uploaded before this change (still in the
 * public bucket, URL already stored) are signed on read and the old unsigned URL keeps working
 * until the data step moves them to the private bucket.</p>
 */
@Service
@Slf4j
public class StorageUrlSigner {

    /** Object prefixes served through signed URLs. Everything else stays public. */
    public static final List<String> PRIVATE_PREFIXES = List.of(
            "uploads/docs/", "lesson/attachments/", "reports/", "leave-requests/");

    private static final String GCS_HOST = "https://storage.googleapis.com/";

    private static volatile StorageUrlSigner current;

    private final Storage storage;
    private final String mainBucket;
    private final String privateBucket;
    private final String publicBaseUrl;
    private final long ttlSeconds;

    public StorageUrlSigner(Storage storage,
                            @Value("${app.gcs.bucket-name}") String mainBucket,
                            @Value("${app.gcs.private-bucket-name:}") String privateBucket,
                            @Value("${app.gcs.public-base-url}") String publicBaseUrl,
                            @Value("${app.gcs.signed-url-ttl-seconds:3600}") long ttlSeconds) {
        this.storage = storage;
        this.mainBucket = mainBucket;
        this.privateBucket = privateBucket == null ? "" : privateBucket.trim();
        this.publicBaseUrl = publicBaseUrl == null ? "" : publicBaseUrl.replaceAll("/+$", "");
        this.ttlSeconds = Math.max(1, ttlSeconds);
    }

    @PostConstruct
    void register() {
        install(this);
    }

    /** Jackson serializers are built without Spring; they reach the signer through this holder. */
    public static void install(StorageUrlSigner signer) {
        current = signer;
    }

    public static StorageUrlSigner current() {
        return current;
    }

    public boolean hasPrivateBucket() {
        return !privateBucket.isEmpty();
    }

    public String privateBucketName() {
        return privateBucket;
    }

    public static boolean isPrivateFolder(String folder) {
        if (folder == null) return false;
        String withSlash = folder.endsWith("/") ? folder : folder + "/";
        return PRIVATE_PREFIXES.stream().anyMatch(withSlash::startsWith);
    }

    /** Canonical URL for a freshly written object. */
    public String canonicalUrl(BlobId id) {
        if (id.getBucket().equals(mainBucket)) return publicBaseUrl + "/" + id.getName();
        return GCS_HOST + id.getBucket() + "/" + id.getName();
    }

    /** Resolves a stored URL to its object, but only inside the two configured buckets. */
    public Optional<BlobId> locate(String url) {
        if (url == null || url.isBlank()) return Optional.empty();
        if (url.contains("?") || url.contains("#") || url.contains("..") || url.contains("\\")) return Optional.empty();
        String bucket;
        String object;
        if (!publicBaseUrl.isEmpty() && url.startsWith(publicBaseUrl + "/")) {
            bucket = mainBucket;
            object = url.substring(publicBaseUrl.length() + 1);
        } else if (url.startsWith(GCS_HOST)) {
            String rest = url.substring(GCS_HOST.length());
            int slash = rest.indexOf('/');
            if (slash <= 0) return Optional.empty();
            bucket = rest.substring(0, slash);
            object = rest.substring(slash + 1);
            if (!bucket.equals(mainBucket) && !(hasPrivateBucket() && bucket.equals(privateBucket))) {
                return Optional.empty();
            }
        } else {
            return Optional.empty();
        }
        if (object.isBlank()) return Optional.empty();
        return Optional.of(BlobId.of(bucket, object));
    }

    public boolean isPrivate(BlobId id) {
        if (hasPrivateBucket() && id.getBucket().equals(privateBucket)) return true;
        return PRIVATE_PREFIXES.stream().anyMatch(id.getName()::startsWith);
    }

    /** Signed short-lived URL for private files; any other value is returned as it is. */
    public String sign(String storedUrl) {
        Optional<BlobId> id = locate(storedUrl);
        if (id.isEmpty() || !isPrivate(id.get())) return storedUrl;
        try {
            URL signed = storage.signUrl(BlobInfo.newBuilder(id.get()).build(), ttlSeconds, TimeUnit.SECONDS,
                    Storage.SignUrlOption.withV4Signature());
            return signed.toString();
        } catch (Exception e) {
            // No signing key (local dev / ADC): keep the stored URL rather than failing the whole response.
            log.warn("Could not sign storage URL for [{}]: {}", id.get().getName(), e.getMessage());
            return storedUrl;
        }
    }
}
