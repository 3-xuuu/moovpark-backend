package com.moovpark.moovparkbackend.services.impl;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.storage.StorageUrlSigner;
import com.moovpark.moovparkbackend.repositories.TenantStorageObjectRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Set;
import java.util.UUID;

/**
 * GcsFileServiceImpl — luu file (anh/video/tai lieu) tren Google Cloud Storage,
 * phuc vu qua Cloudflare CDN (SSL + cache free).
 *
 * WHY thay Cloudinary:
 *   - Cloudinary free tier nhay thang len ~$89/mo khi vuot 25GB. GCS ~$0.02/GB/mo,
 *     Cloudflare CDN free -> re hon nhieu khi scale.
 *   - Doi khong dung controller/service khac vi giu nguyen interface {@link FileService}.
 *
 * WHY resize luc upload (khong transform on-the-fly nhu Cloudinary):
 *   - GCS chi luu byte, khong bien doi. Anh JPEG/PNG duoc thu nho ve MAX_DIM +
 *     re-encode -> giam dung luong luu + bang thong. GIF/WebP/HEIC/video giu nguyen
 *     (ImageIO khong doc duoc / de vo animation) -> fallback upload goc.
 *
 * WHY cache-control immutable:
 *   - Ten object = UUID -> noi dung KHONG BAO GIO doi. Cache vinh vien o browser + Cloudflare,
 *     doi anh = ten moi -> khong lo cache cu.
 */
@Service
@Primary
@ConditionalOnProperty(name = "app.file-service.mode", havingValue = "gcs", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class GcsFileServiceImpl implements FileService {

    private final Storage storage;
    private final TenantStorageObjectRepository tenantStorageObjectRepository;
    private final StorageUrlSigner urlSigner;

    @Value("${app.gcs.bucket-name}")
    private String bucket;

    /** URL cong khai qua Cloudflare, vd https://cdn.moovpark.com (KHONG dau "/" cuoi). */
    @Value("${app.gcs.public-base-url}")
    private String publicBaseUrl;

    /** Canh dai nhat (px) sau resize cho anh JPEG/PNG. 1600 phu banner/gallery/avatar. */
    private static final int MAX_DIM = 1600;
    private static final double JPEG_QUALITY = 0.82;

    private static final Set<String> ALLOWED_MEDIA_TYPES = Set.of(
            "image/jpeg", "image/png", "image/gif", "image/webp", "image/heic", "image/heif",
            "image/avif", "image/bmp", "image/tiff",
            "video/mp4", "video/webm", "video/ogg", "video/quicktime"
    );

    private static final Set<String> ALLOWED_DOCUMENT_TYPES = Set.of(
            "application/pdf",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    );

    @Override
    public String saveFile(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("File is empty or null");
        }
        try {
            return upload(file.getBytes(), folder, extOf(file.getOriginalFilename()), file.getContentType());
        } catch (IOException e) {
            log.error("GCS read bytes failed for folder [{}]: {}", folder, e.getMessage());
            throw new BusinessException("File upload failed");
        }
    }

    /**
     * Trần cứng trên FILE GỐC trước khi resize — chỉ để chặn xử lý ảnh khổng lồ tốn
     * CPU/RAM (DoS), KHÔNG phải giới hạn nghiệp vụ. Giới hạn nghiệp vụ thật
     * ({@code maxSizeBytes}) áp SAU resize — xem lý do ở {@link #saveImageFile}.
     */
    private static final long RAW_IMAGE_CEILING_BYTES = 25L * 1024 * 1024;

    @Override
    public String saveImageFile(MultipartFile file, String folder, long maxSizeBytes) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Image file is required");
        }
        // TC-M-09: the endpoint's business cap applies to the original upload too.
        if (file.getSize() > maxSizeBytes) {
            throw new BusinessException("File size exceeds limit of " + (maxSizeBytes / 1024 / 1024) + "MB");
        }
        if (!ALLOWED_MEDIA_TYPES.contains(file.getContentType())) {
            throw new BusinessException("Only JPG, PNG, GIF, WebP, HEIC images and MP4, WebM videos are allowed");
        }
        assertMagic(file, false);
        // WHY check size SAU resize: JPEG/PNG được resize+re-encode ở encodeImage —
        // 1 ảnh gốc 12MB (HEIC/JPEG chụp từ điện thoại) có thể resize xuống còn vài
        // trăm KB. Check trước resize (như code cũ) từ chối oan những ảnh này dù
        // kết quả cuối cùng hoàn toàn nằm trong hạn mức. GIF/WebP/HEIC/video không
        // resize (encodeImage giữ nguyên byte) nên check sau vẫn tương đương check trước.
        Encoded enc = encodeImage(file);
        if (enc.bytes().length > maxSizeBytes) {
            throw new BusinessException("File size exceeds limit of " + (maxSizeBytes / 1024 / 1024) + "MB");
        }
        return upload(enc.bytes(), folder, enc.ext(), enc.contentType());
    }

    @Override
    public String saveDocumentFile(MultipartFile file, String folder, long maxSizeBytes) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Document file is required");
        }
        if (file.getSize() > maxSizeBytes) {
            throw new BusinessException("File size exceeds limit of " + (maxSizeBytes / 1024 / 1024) + "MB");
        }
        if (!ALLOWED_DOCUMENT_TYPES.contains(file.getContentType())) {
            throw new BusinessException("Only PDF, DOC, DOCX documents are allowed");
        }
        assertMagic(file, true);
        try {
            return upload(file.getBytes(), folder, extOf(file.getOriginalFilename()), file.getContentType());
        } catch (IOException e) {
            log.error("GCS read bytes failed for folder [{}]: {}", folder, e.getMessage());
            throw new BusinessException("Document upload failed");
        }
    }

    /** TC-I-02/TC-M-09: declared MIME must match the first bytes, not the filename. */
    private static void assertMagic(MultipartFile file, boolean document) {
        String type = file.getContentType() == null ? "" : file.getContentType();
        byte[] head = new byte[32];
        int read;
        try (var in = file.getInputStream()) {
            read = in.read(head);
        } catch (IOException e) {
            throw new BusinessException("Cannot read uploaded file.");
        }
        if (read <= 0) throw new BusinessException("File is empty or null");
        boolean ok = switch (type) {
            case "image/jpeg" -> startsWith(head, read, 0xFF, 0xD8, 0xFF);
            case "image/png" -> startsWith(head, read, 0x89, 0x50, 0x4E, 0x47);
            case "image/gif" -> startsWith(head, read, 0x47, 0x49, 0x46, 0x38);
            case "image/webp" -> startsWith(head, read, 0x52, 0x49, 0x46, 0x46) && ascii(head, read, "WEBP");
            case "application/pdf" -> ascii(head, read, "%PDF");
            case "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ->
                    startsWith(head, read, 0x50, 0x4B, 0x03, 0x04);
            case "application/msword" -> startsWith(head, read, 0xD0, 0xCF, 0x11, 0xE0);
            default -> true;
        };
        if (!ok) throw new BusinessException("UPLOAD_CONTENT_REJECTED: file content does not match its declared type");
    }

    private static boolean startsWith(byte[] data, int length, int... sig) {
        if (length < sig.length) return false;
        for (int i = 0; i < sig.length; i++) if ((data[i] & 0xFF) != sig[i]) return false;
        return true;
    }

    private static boolean ascii(byte[] data, int length, String needle) {
        byte[] n = needle.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        outer:
        for (int i = 0; i + n.length <= length; i++) {
            for (int j = 0; j < n.length; j++) if (data[i + j] != n[j]) continue outer;
            return true;
        }
        return false;
    }

    @Override
    public void deleteFile(String url) {
        if (url == null || url.isBlank()) return;
        try {
            // TC-M-09: resolves objects in the public bucket and in the private bucket; foreign URLs are ignored.
            var id = urlSigner.locate(url);
            if (id.isEmpty()) return;
            boolean deleted = storage.delete(id.get());
            tenantStorageObjectRepository.deleteByFileUrl(url);
            log.info("GCS delete [{}]: {}", id.get().getName(), deleted ? "ok" : "not found");
        } catch (Exception e) {
            log.warn("Could not delete GCS file [{}]: {}", url, e.getMessage());
        }
    }

    @Override
    public void deletePrivateFile(String url) {
        if (url == null || url.isBlank()) return;
        var id = urlSigner.locate(url)
                .orElseThrow(() -> new BusinessException("Unrecognized private file location."));
        try {
            storage.delete(id);
            tenantStorageObjectRepository.deleteByFileUrl(url);
        } catch (Exception e) {
            throw new BusinessException("Could not delete private file. Please retry.");
        }
    }

    // ── helpers ──────────────────────────────────────────────────────────

    /** Upload bytes len GCS, tra URL CDN cong khai. */
    private String upload(byte[] bytes, String folder, String ext, String contentType) {
        // Điểm chặn duy nhất của mọi đường tải lên: kiểm NỘI DUNG, không tin tên file/Content-Type do client khai.
        com.moovpark.moovparkbackend.utils.UploadContentGuard.assertSafe(bytes, ext);
        String objectName = folder + "/" + UUID.randomUUID() + ext;
        // TC-M-09: private kinds (documents, attachments, reports) live in the private bucket once one
        // is configured and are only reachable through short-lived signed URLs.
        boolean privateKind = StorageUrlSigner.isPrivateFolder(folder);
        BlobId blobId = BlobId.of(privateKind && urlSigner.hasPrivateBucket() ? urlSigner.privateBucketName() : bucket,
                objectName);
        BlobInfo info = BlobInfo.newBuilder(blobId)
                .setContentType(contentType)
                // 1 nam, immutable — an toan vi ten la UUID (noi dung khong doi).
                .setCacheControl(privateKind || folder.startsWith("talent-") || folder.equals("job-applications")
                        ? "private, no-store, max-age=0" : "public, max-age=31536000, immutable")
                // WHY content-disposition theo type:
                //   File served tu cdn.moovpark.com. SVG/HTML/XML chua JS -> render inline
                //   = XSS. Ep "attachment" cho MOI type khong chac an toan (browser tai ve,
                //   khong chay script), CHI cho anh/pdf/video an toan render "inline" de site
                //   hien thi binh thuong. saveFile tho (unvalidated) nho do van bi chan.
                .setContentDisposition(isInlineSafe(contentType) ? "inline" : "attachment")
                .build();
        try {
            storage.create(info, bytes);
        } catch (Exception e) {
            log.error("GCS upload failed for [{}]: {}", objectName, e.getMessage());
            throw new BusinessException("File upload failed");
        }
        return blobId.getBucket().equals(bucket) ? publicBaseUrl + "/" + objectName : urlSigner.canonicalUrl(blobId);
    }

    /**
     * Type nao duoc render "inline" (an toan). SVG bi loai du la image/* vi mang JS.
     * null/unknown -> false -> "attachment" (tai ve, khong chay script).
     */
    private boolean isInlineSafe(String contentType) {
        if (contentType == null) return false;
        if ("image/svg+xml".equals(contentType)) return false;
        return contentType.startsWith("image/")
                || contentType.startsWith("video/")
                || "application/pdf".equals(contentType);
    }

    private record Encoded(byte[] bytes, String ext, String contentType) {}

    /**
     * Resize + re-encode anh JPEG/PNG ve MAX_DIM. GIF/WebP/HEIC/video giu nguyen byte goc.
     * WHY chi JPEG/PNG: ImageIO doc chac 2 loai nay; GIF de vo animation, WebP/HEIC can
     *   plugin native. Fallback upload goc an toan hon la resize sai/hong file.
     */
    private Encoded encodeImage(MultipartFile file) {
        String ct = file.getContentType();
        try {
            if ("image/jpeg".equals(ct)) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                Thumbnails.of(file.getInputStream())
                        .size(MAX_DIM, MAX_DIM).keepAspectRatio(true)
                        .outputFormat("jpg").outputQuality(JPEG_QUALITY)
                        .toOutputStream(out);
                return new Encoded(out.toByteArray(), ".jpg", "image/jpeg");
            }
            if ("image/png".equals(ct)) {
                // PNG giu format de bao toan alpha (chuyen jpg se lam nen den).
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                Thumbnails.of(file.getInputStream())
                        .size(MAX_DIM, MAX_DIM).keepAspectRatio(true)
                        .outputFormat("png")
                        .toOutputStream(out);
                return new Encoded(out.toByteArray(), ".png", "image/png");
            }
            // GIF/WebP/HEIC/video -> upload goc.
            return new Encoded(file.getBytes(), extOf(file.getOriginalFilename()), ct);
        } catch (IOException e) {
            log.warn("Resize failed ({}), upload goc: {}", ct, e.getMessage());
            try {
                return new Encoded(file.getBytes(), extOf(file.getOriginalFilename()), ct);
            } catch (IOException e2) {
                throw new BusinessException("Image upload failed");
            }
        }
    }

    private String extOf(String filename) {
        if (filename == null || !filename.contains(".")) return "";
        return filename.substring(filename.lastIndexOf('.')).toLowerCase();
    }
}
