package com.moovpark.moovparkbackend.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.models.TenantDeletionRequest;
import com.moovpark.moovparkbackend.repositories.TenantDeletionRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * TC-M-18 / TC-I-14 — hard-purge of a tenant once its approved deletion request has aged past the
 * retention window ({@code app.privacy.tenant-purge-days}, default 30).
 *
 * <p>What is removed: tenant content (chat, notifications, CRM, marketing pages, AI-derived text, draft reports),
 * stored files (through {@link FileService}) and the AI knowledge-base index (through {@link AiServiceClient}).
 * What is KEPT because of statutory retention: invoices/payment rows, approved (signed) reports, certificates,
 * attendance/enrolment skeletons, ledgers. Every person-identifying column on kept rows is anonymised.</p>
 *
 * <p>WHY one nested transaction per step: a FK failure in one table must not abort the other steps, and the
 * request is only marked {@code purged_at} when every step succeeded, so the nightly job simply retries.
 * Every step is idempotent (DELETE/UPDATE-to-constant), so retries are safe.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TenantPurgeService {

    static final String SCOPE_P = "partner_id IN (SELECT id FROM partners WHERE id = :r OR parent_id = :r)";
    static final String SCOPE_R = "root_tenant_id = :r";
    static final String ANON = "Đã ẩn danh";

    /** Non-retained tenant data, children before parents. {@code {table, predicate}}. */
    static final String[][] DELETES = {
            {"messages", SCOPE_P}, {"notifications", SCOPE_P},
            {"crm_contacts", SCOPE_P}, {"crm_accounts", SCOPE_P}, {"leads", SCOPE_P},
            {"voice_note_drafts", SCOPE_R}, {"student_growth_profiles", SCOPE_R},
            {"student_churn_risk_snapshots", SCOPE_R}, {"satisfaction_feedback_classifications", SCOPE_R},
            {"satisfaction_monthly_summaries", SCOPE_R}, {"teacher_coaching_snapshots", SCOPE_R},
            {"executive_weekly_summaries", SCOPE_R}, {"teacher_missing_data_reminders", SCOPE_R},
            {"course_end_surveys", SCOPE_R}, {"reviews", SCOPE_P}, {"ai_suggested_questions", SCOPE_P},
            {"banners", SCOPE_P}, {"blog_posts", SCOPE_P}, {"gallery_images", SCOPE_P}, {"testimonials", SCOPE_P},
            {"faqs", SCOPE_P}, {"about_pages", SCOPE_P}, {"franchise_pages", SCOPE_P},
            {"franchise_inquiries", SCOPE_P}, {"job_posts", SCOPE_P}, {"trial_bookings", SCOPE_P},
            {"message_templates", SCOPE_P}, {"social_connections", SCOPE_P}, {"tenant_settings", SCOPE_P},
            {"tenant_maps", SCOPE_P}, {"center_key_configs", SCOPE_P}, {"teacher_requests", SCOPE_P},
            {"placement_tests", SCOPE_P}, {"moov_pass_scan_logs", SCOPE_P}, {"training_material_reads", SCOPE_P},
            {"student_pickup_persons", "student_id IN (SELECT id FROM students WHERE " + SCOPE_R + ")"},
            // Draft / unsigned reports are not statutory records; approved ones are kept (see anonymise step).
            {"reports", SCOPE_R + " AND COALESCE(status, '') <> 'APPROVED'"},
            {"private_files", SCOPE_R}, {"tenant_storage_objects", SCOPE_R},
    };

    private static final String STUDENTS = "(SELECT id FROM students WHERE " + SCOPE_R + ")";
    private static final String TENANT_USERS = """
            (SELECT user_id FROM partners WHERE id = :r OR parent_id = :r
             UNION SELECT user_id FROM staffs WHERE %s
             UNION SELECT user_id FROM teachers WHERE %s
             UNION SELECT user_id FROM parents WHERE %s)""".formatted(SCOPE_P, SCOPE_R, SCOPE_P);

    /** PII scrubbing of rows that must survive. {@code {label, sql}}. */
    static final String[][] ANONYMISE = {
            {"students", "UPDATE students SET full_name = 'Học viên đã xoá #' || id, cccd = NULL, description_json = NULL,"
                    + " pickup_restriction_note = NULL, date_of_birth = date_trunc('year', date_of_birth)::date WHERE " + SCOPE_R},
            {"parents", "UPDATE parents SET full_name = 'Phụ huynh đã xoá #' || id, email = NULL, phone = NULL, address = NULL,"
                    + " phone_hash = NULL, phone_tail = NULL, email_hash = NULL, marketing_consent = FALSE WHERE " + SCOPE_P},
            {"staffs", "UPDATE staffs SET full_name = 'Nhân sự đã xoá #' || id, email = NULL, phone = NULL, is_active = FALSE WHERE " + SCOPE_P},
            {"teachers", "UPDATE teachers SET full_name = 'Giáo viên đã xoá #' || id, email = NULL, phone_number = NULL, address = NULL,"
                    + " avatar = NULL, portfolio_url = NULL, tell_us = NULL, date_of_birth = NULL, email_hash = NULL,"
                    + " is_active = FALSE, show_on_web = FALSE WHERE " + SCOPE_R},
            {"users", "UPDATE users SET full_name = 'Người dùng đã xoá #' || id, email = NULL, phone_number = NULL,"
                    + " username = 'purged-user-' || id, username_hash = NULL, email_hash = NULL, password = '!purged',"
                    + " is_active = FALSE, tokens_valid_after = CURRENT_TIMESTAMP WHERE id IN " + TENANT_USERS},
            {"partners", "UPDATE partners SET name = 'Tenant đã xoá #' || id, email = NULL, phone = NULL, address = NULL,"
                    + " avatar_url = NULL, cover_url = NULL, image = NULL, introduction = NULL, introduction_i18n = NULL,"
                    + " bank_accounts = NULL, pending_bank_accounts = NULL, custom_domain = NULL, intake_token = NULL,"
                    + " email_hash = NULL, map_address = NULL, status = 'INACTIVE' WHERE id = :r OR parent_id = :r"},
            // Accounting: keep amounts/tax/company (statutory) but drop individual payer identifiers.
            {"invoices", "UPDATE invoices SET invoice_email = NULL, sender_name = NULL, sender_account_last4 = NULL"
                    + " WHERE " + SCOPE_P},
            {"invoice_subscriptions", "UPDATE invoice_subscriptions SET full_name = '" + ANON + "', email = NULL,"
                    + " invoice_email = NULL, phone_number = NULL, username = NULL WHERE " + SCOPE_P},
            {"reports", "UPDATE reports SET comment = NULL, ai_strengths = NULL, ai_improvements = NULL, ai_next_steps = NULL,"
                    + " detail_results = NULL, file_url = NULL WHERE " + SCOPE_R},
            {"attendances", "UPDATE attendances SET note = NULL, teacher_comment = NULL WHERE " + SCOPE_P},
            {"leave_requests", "UPDATE leave_requests SET custom_reason = NULL, attachment_url = NULL WHERE student_id IN " + STUDENTS},
            {"student_pickups", "UPDATE student_pickups SET picked_up_by_name = 'Deleted', note = NULL WHERE student_id IN " + STUDENTS},
    };

    /** Files to remove: {@code {sql selecting URLs, privateFlag}}. */
    static final String[][] FILE_QUERIES = {
            {"SELECT file_url FROM tenant_storage_objects WHERE " + SCOPE_R, "n"},
            {"SELECT file_url FROM reports WHERE " + SCOPE_R + " AND file_url IS NOT NULL", "n"},
            {"SELECT attachment_url FROM messages WHERE " + SCOPE_P + " AND attachment_url IS NOT NULL", "n"},
            {"SELECT attachment_url FROM leave_requests WHERE attachment_url IS NOT NULL AND student_id IN " + STUDENTS, "n"},
            {"SELECT photo_url FROM student_pickup_persons WHERE photo_url IS NOT NULL AND student_id IN " + STUDENTS, "n"},
            {"SELECT url FROM gallery_images WHERE " + SCOPE_P + " AND url IS NOT NULL", "n"},
            {"SELECT image FROM banners WHERE " + SCOPE_P + " AND image IS NOT NULL", "n"},
            {"SELECT cover_image_url FROM blog_posts WHERE " + SCOPE_P + " AND cover_image_url IS NOT NULL", "n"},
            {"SELECT avatar FROM testimonials WHERE " + SCOPE_P + " AND avatar IS NOT NULL", "n"},
            {"SELECT avatar FROM teachers WHERE " + SCOPE_R + " AND avatar IS NOT NULL", "n"},
            {"SELECT avatar_url FROM partners WHERE (id = :r OR parent_id = :r) AND avatar_url IS NOT NULL", "n"},
            {"SELECT cover_url FROM partners WHERE (id = :r OR parent_id = :r) AND cover_url IS NOT NULL", "n"},
            {"SELECT object_name FROM private_files WHERE " + SCOPE_R, "p"},
    };

    private final NamedParameterJdbcTemplate jdbc;
    private final TenantDeletionRequestRepository requests;
    private final FileService fileService;
    private final AiServiceClient aiServiceClient;
    private final PlatformTransactionManager txManager;

    @Value("${app.privacy.tenant-purge-days:30}")
    private int purgeDays;

    /** @return number of requests fully purged in this run. */
    public int purgeDue(LocalDateTime now) {
        LocalDateTime cutoff = now.minusDays(Math.max(0, purgeDays));
        int done = 0;
        for (TenantDeletionRequest r : requests
                .findByStatusAndResolvedAtBeforeAndPurgedAtIsNullOrderByResolvedAtAsc("APPROVED", cutoff)) {
            try {
                if (purge(r.getId())) done++;
            } catch (RuntimeException e) {
                log.error("Tenant purge of request {} failed: {}", r.getId(), e.toString());
            }
        }
        return done;
    }

    /** Purges one approved request; returns true when every step succeeded and the request was marked purged. */
    public boolean purge(Long requestId) {
        TenantDeletionRequest req = requests.findById(requestId).orElseThrow();
        if (!"APPROVED".equals(req.getStatus()) || req.getPurgedAt() != null) return false;
        int root = req.getRootTenantId();
        MapSqlParameterSource p = new MapSqlParameterSource("r", root);
        Map<String, Object> summary = new LinkedHashMap<>();
        List<String> errors = new ArrayList<>();
        TransactionTemplate step = new TransactionTemplate(txManager);
        step.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);

        // 1. Files first: once the DB references are gone the objects could never be found again.
        int files = 0;
        for (String[] q : FILE_QUERIES) {
            List<String> urls;
            try {
                urls = jdbc.queryForList(q[0], p, String.class);
            } catch (RuntimeException e) {
                errors.add("files: " + e.getMessage());
                continue;
            }
            for (String url : urls) {
                if (url == null || url.isBlank()) continue;
                // One bad URL must not stop the rest: step 3 below deletes the DB rows that reference these files even when a
                // file step failed, so on the next run the remaining URLs would be gone and their objects orphaned for good.
                try {
                    if ("p".equals(q[1])) fileService.deletePrivateFile(url); else fileService.deleteFile(url);
                    files++;
                } catch (RuntimeException e) {
                    errors.add("file " + url + ": " + e.getMessage());
                }
            }
        }
        summary.put("filesDeleted", files);

        // 2. Search index = AI knowledge base (vector index) of the root tenant.
        try {
            summary.put("kbDocumentsDeleted", purgeKnowledgeBase(root));
        } catch (RuntimeException e) {
            errors.add("searchIndex: " + e.getMessage());
        }

        // 3. Delete non-retained data, then anonymise the retained rows.
        Map<String, Integer> deleted = new LinkedHashMap<>();
        for (String[] d : DELETES) {
            runStep("delete " + d[0], errors, () -> deleted.merge(d[0],
                    step.execute(s -> jdbc.update("DELETE FROM " + d[0] + " WHERE " + d[1], p)), Integer::sum));
        }
        Map<String, Integer> anonymised = new LinkedHashMap<>();
        for (String[] a : ANONYMISE) {
            runStep("anonymise " + a[0], errors, () -> anonymised.merge(a[0],
                    step.execute(s -> jdbc.update(a[1], p)), Integer::sum));
        }
        summary.put("deleted", deleted);
        summary.put("anonymised", anonymised);
        summary.put("errors", errors);

        boolean ok = errors.isEmpty();
        String json = toJson(summary);
        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            TenantDeletionRequest fresh = requests.findById(requestId).orElseThrow();
            fresh.setPurgeError(ok ? null : String.join("; ", errors));
            if (ok) {
                fresh.setPurgedAt(LocalDateTime.now());
                fresh.setPurgeSummary(json);
            }
            requests.save(fresh);
            audit(root, requestId, ok, json);
        });
        log.info("Tenant purge request={} root={} ok={} summary={}", requestId, root, ok, json);
        return ok;
    }

    private int purgeKnowledgeBase(int root) {
        JsonNode docs = aiServiceClient.listKbDocuments(root);
        JsonNode items = docs == null ? null : (docs.isArray() ? docs : docs.path("documents"));
        int n = 0;
        if (items != null && items.isArray()) {
            for (JsonNode d : items) {
                String id = d.path("id").asText(d.path("docId").asText(""));
                if (id.isBlank()) continue;
                aiServiceClient.deleteKbDocument(root, id);
                n++;
            }
        }
        return n;
    }

    private void runStep(String name, List<String> errors, Runnable r) {
        try {
            r.run();
        } catch (RuntimeException e) {
            errors.add(name + ": " + e.getMessage());
        }
    }

    /** audit_logs is append-only; INSERT is allowed. System actor, no IP. */
    private void audit(int root, Long requestId, boolean ok, String detail) {
        jdbc.update("""
                INSERT INTO audit_logs (actor_username, actor_role, root_partner_id, http_method, path, status_code, change_detail)
                VALUES ('system:tenant-purge', 'SYSTEM', :r, 'JOB', :path, :status, :detail)
                """, new MapSqlParameterSource("r", root)
                .addValue("path", "/jobs/tenant-purge/" + requestId)
                .addValue("status", ok ? 200 : 500)
                .addValue("detail", detail));
    }

    private static String toJson(Map<String, Object> m) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(m);
        } catch (Exception e) {
            return String.valueOf(m);
        }
    }
}
