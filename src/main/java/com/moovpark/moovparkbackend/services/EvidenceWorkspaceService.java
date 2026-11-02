package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

@Service
@Slf4j
@RequiredArgsConstructor
public class EvidenceWorkspaceService {
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_MIME = Set.of(
            "application/pdf", "image/png", "image/jpeg", "text/csv",
            "application/vnd.ms-excel", "application/octet-stream");

    private final JdbcTemplate jdbc;

    @Value("${app.evidence.upload-enabled:false}")
    private boolean uploadEnabled;

    public record FileMeta(Integer id, String fileName, String mimeType, long sizeBytes,
                           String checksumSha256, Integer uploadedBy, LocalDateTime createdAt) {}
    public record Link(Integer id, String sourceType, Integer sourceRefId, BigDecimal amount,
                       String currencyCode, String status, String note, LocalDateTime createdAt) {}
    public record Batch(Integer id, Integer rootId, String period, String type, String note,
                        String status, Integer createdBy, LocalDateTime createdAt,
                        List<FileMeta> files, List<Link> links) {}
    public record FileContent(String fileName, String mimeType, byte[] content) {}
    public record LinkRequest(String sourceType, Integer sourceRefId, BigDecimal amount,
                              String currencyCode, String note) {}

    @Transactional(readOnly = true)
    public List<Batch> list(Integer rootId) {
        return jdbc.query("""
                SELECT id, root_id, period, type, note, status, created_by, created_at
                  FROM evidence_batches WHERE root_id = ? ORDER BY id DESC
                """, (rs, i) -> batch(rs.getInt(1), rs.getInt(2), rs.getString(3), rs.getString(4),
                rs.getString(5), rs.getString(6), rs.getInt(7), rs.getTimestamp(8).toLocalDateTime()), rootId);
    }

    @Transactional
    public Batch create(Integer rootId, String period, String type, String note,
                        MultipartFile file, Integer actorUserId) {
        requireFlag();
        validatePeriod(period);
        validateType(type);
        if (jdbc.queryForObject("SELECT COUNT(*) FROM partners WHERE id = ?", Integer.class, rootId) == 0) {
            throw new ResourceNotFoundException("Root tenant not found.");
        }
        validateFile(file);
        Integer batchId = jdbc.queryForObject("""
                INSERT INTO evidence_batches(root_id, period, type, note, created_by)
                VALUES (?,?,?,?,?) RETURNING id
                """, Integer.class, rootId, period, type, clean(note), actorUserId);
        saveFile(batchId, file, actorUserId);
        autoMatchCsv(batchId, rootId, type, file, actorUserId);
        return detail(batchId);
    }

    @Transactional(readOnly = true)
    public Batch detail(Integer batchId) {
        var head = jdbc.query("""
                SELECT id, root_id, period, type, note, status, created_by, created_at
                  FROM evidence_batches WHERE id = ?
                """, (rs, i) -> batch(rs.getInt(1), rs.getInt(2), rs.getString(3), rs.getString(4),
                rs.getString(5), rs.getString(6), rs.getInt(7), rs.getTimestamp(8).toLocalDateTime()), batchId);
        if (head.isEmpty()) throw new ResourceNotFoundException("Evidence batch not found.");
        return head.get(0);
    }

    @Transactional(readOnly = true)
    public FileContent download(Integer fileId) {
        return jdbc.query("SELECT file_name, mime_type, content FROM evidence_files WHERE id = ?",
                rs -> {
                    if (!rs.next()) throw new ResourceNotFoundException("Evidence file not found.");
                    return new FileContent(rs.getString(1), rs.getString(2), rs.getBytes(3));
                }, fileId);
    }

    @Transactional
    public Link addLink(Integer batchId, LinkRequest request, Integer actorUserId) {
        requireFlag();
        if (request == null || request.sourceType() == null || request.sourceType().isBlank()
                || request.sourceRefId() == null) {
            throw new BusinessException("EVIDENCE_LINK_INVALID", "Source type and source reference are required.");
        }
        if (request.currencyCode() != null && !request.currencyCode().matches("[A-Z]{3}")) {
            throw new BusinessException("EVIDENCE_CURRENCY_INVALID", "Currency must be ISO 4217.");
        }
        Integer id = jdbc.queryForObject("""
                INSERT INTO evidence_links(batch_id, source_type, source_ref_id, amount, currency_code, note, created_by)
                VALUES (?,?,?,?,?,?,?) RETURNING id
                """, Integer.class, batchId, request.sourceType().trim(), request.sourceRefId(),
                request.amount(), request.currencyCode(), clean(request.note()), actorUserId);
        return link(id);
    }

    @Transactional
    public Link setLinkStatus(Integer linkId, String status) {
        requireFlag();
        if (!Set.of("CONFIRMED", "REJECTED").contains(status)) {
            throw new BusinessException("EVIDENCE_LINK_STATUS_INVALID", "Use CONFIRMED or REJECTED.");
        }
        jdbc.update("UPDATE evidence_links SET status = ? WHERE id = ?", status, linkId);
        return link(linkId);
    }

    private Batch batch(Integer id, Integer rootId, String period, String type, String note,
                        String status, Integer createdBy, LocalDateTime createdAt) {
        return new Batch(id, rootId, period, type, note, status, createdBy, createdAt,
                jdbc.query("""
                        SELECT id, file_name, mime_type, size_bytes, checksum_sha256, uploaded_by, created_at
                          FROM evidence_files WHERE batch_id = ? ORDER BY id
                        """, (rs, i) -> new FileMeta(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getLong(4), rs.getString(5), rs.getInt(6), rs.getTimestamp(7).toLocalDateTime()), id),
                jdbc.query("""
                        SELECT id, source_type, source_ref_id, amount, currency_code, status, note, created_at
                          FROM evidence_links WHERE batch_id = ? ORDER BY id
                        """, (rs, i) -> new Link(rs.getInt(1), rs.getString(2), rs.getInt(3),
                        rs.getBigDecimal(4), rs.getString(5), rs.getString(6), rs.getString(7),
                        rs.getTimestamp(8).toLocalDateTime()), id));
    }

    private Link link(Integer id) {
        return jdbc.query("""
                SELECT id, source_type, source_ref_id, amount, currency_code, status, note, created_at
                  FROM evidence_links WHERE id = ?
                """, rs -> {
                    if (!rs.next()) throw new ResourceNotFoundException("Evidence link not found.");
                    return new Link(rs.getInt(1), rs.getString(2), rs.getInt(3), rs.getBigDecimal(4),
                            rs.getString(5), rs.getString(6), rs.getString(7),
                            rs.getTimestamp(8).toLocalDateTime());
                }, id);
    }

    /**
     * Best-effort suggestions only. Never confirms a link and never changes a
     * ledger row. CSV needs an amount column; currency/ref are optional.
     */
    private void autoMatchCsv(Integer batchId, Integer rootId, String type, MultipartFile file, Integer actor) {
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (!name.endsWith(".csv")) return;
        try {
            String[] lines = new String(file.getBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\\R");
            if (lines.length < 2) return;
            String[] headers = splitCsv(lines[0]);
            int amountCol = column(headers, "amount");
            int currencyCol = column(headers, "currency", "currency_code", "ccy");
            int refCol = column(headers, "ref", "reference", "description", "memo");
            if (amountCol < 0) return;
            for (int i = 1; i < lines.length; i++) {
                String[] cells = splitCsv(lines[i]);
                if (cells.length <= amountCol) continue;
                BigDecimal amount = parseAmount(cells[amountCol]);
                if (amount == null || amount.signum() == 0) continue;
                String rawCurrency = currencyCol >= 0 && currencyCol < cells.length
                        ? clean(cells[currencyCol]) : null;
                String currency = rawCurrency == null ? null : rawCurrency.toUpperCase();
                if (currency != null && !currency.matches("[A-Z]{3}")) currency = null;
                String ref = refCol >= 0 && refCol < cells.length ? clean(cells[refCol]) : null;
                String sourceType = "CREDIT".equals(type) ? "POINT_TOPUP" : "REVENUE_LEDGER";
                List<Integer> ids;
                if ("CREDIT".equals(type)) {
                    ids = currency == null
                            ? jdbc.queryForList("SELECT id FROM point_topups WHERE root_partner_id=? AND amount=? ORDER BY id LIMIT 10",
                                    Integer.class, rootId, amount)
                            : jdbc.queryForList("SELECT id FROM point_topups WHERE root_partner_id=? AND amount=? AND currency_code=? ORDER BY id LIMIT 10",
                                    Integer.class, rootId, amount, currency);
                } else {
                    ids = currency == null
                            ? jdbc.queryForList("SELECT id FROM revenue_ledger WHERE complex_id=? AND ABS(gross_amount)=? ORDER BY id LIMIT 10",
                                    Integer.class, rootId, amount.abs())
                            : jdbc.queryForList("SELECT id FROM revenue_ledger WHERE complex_id=? AND ABS(gross_amount)=? AND currency_code=? ORDER BY id LIMIT 10",
                                    Integer.class, rootId, amount.abs(), currency);
                }
                for (Integer sourceId : ids) {
                    Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM evidence_links "
                                    + "WHERE batch_id=? AND source_type=? AND source_ref_id=?",
                            Integer.class, batchId, sourceType, sourceId);
                    if (exists != null && exists > 0) continue;
                    jdbc.update("""
                            INSERT INTO evidence_links(batch_id, source_type, source_ref_id, amount, currency_code, note, created_by)
                            VALUES (?,?,?,?,?,?,?)
                            """, batchId, sourceType, sourceId, amount.abs(), currency,
                            ref == null ? "CSV auto-match" : "CSV: " + ref, actor);
                }
            }
        } catch (Exception failure) {
            // A malformed CSV must not make the uploaded evidence disappear.
            log.warn("Evidence CSV auto-match skipped: {}", failure.getMessage());
        }
    }

    private static int column(String[] headers, String... candidates) {
        for (int i = 0; i < headers.length; i++) {
            String header = headers[i].trim().toLowerCase();
            for (String candidate : candidates) if (header.equals(candidate)) return i;
        }
        return -1;
    }

    private static String[] splitCsv(String line) {
        return line.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", -1).clone();
    }

    private static BigDecimal parseAmount(String value) {
        try {
            String cleaned = value == null ? "" : value.replace("\"", "").replace(",", "").trim();
            return cleaned.isEmpty() ? null : new BigDecimal(cleaned);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private void saveFile(Integer batchId, MultipartFile file, Integer actor) {
        try {
            byte[] content = file.getBytes();
            String checksum = HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(content));
            jdbc.update("""
                    INSERT INTO evidence_files(batch_id, file_name, mime_type, size_bytes, checksum_sha256, content, uploaded_by)
                    VALUES (?,?,?,?,?,?,?)
                    """, batchId, safeName(file.getOriginalFilename()), file.getContentType(),
                    content.length, checksum, content, actor);
        } catch (IOException | java.security.NoSuchAlgorithmException failure) {
            throw new BusinessException("EVIDENCE_FILE_READ_FAILED", "Could not read the evidence file.");
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BusinessException("EVIDENCE_FILE_REQUIRED", "Choose a file.");
        if (file.getSize() > MAX_BYTES) throw new BusinessException("EVIDENCE_FILE_TOO_LARGE", "Maximum file size is 5 MB.");
        String mime = file.getContentType();
        if (mime == null || !ALLOWED_MIME.contains(mime)) {
            throw new BusinessException("EVIDENCE_FILE_TYPE_INVALID", "Use PDF, CSV, PNG or JPEG.");
        }
    }

    private void requireFlag() {
        if (!uploadEnabled) throw new BusinessException("EVIDENCE_UPLOAD_DISABLED", "Evidence upload is not enabled.");
    }

    private static void validatePeriod(String period) {
        if (period == null || !period.matches("^[0-9]{4}-(0[1-9]|1[0-2])$")) {
            throw new BusinessException("EVIDENCE_PERIOD_INVALID", "Period must be YYYY-MM.");
        }
    }

    private static void validateType(String type) {
        if (!Set.of("CREDIT", "CURRENCY", "CLOSED_CASH", "ORPHAN_REVERSAL").contains(type)) {
            throw new BusinessException("EVIDENCE_TYPE_INVALID", "Unknown evidence type.");
        }
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String safeName(String name) {
        String value = name == null ? "evidence" : name.replaceAll("[\\\\/]", "_");
        return value.length() <= 255 ? value : value.substring(0, 255);
    }
}
