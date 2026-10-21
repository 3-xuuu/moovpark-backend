package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Danh sách hoá đơn nay lọc / sắp xếp / phân trang trong SQL ({@link PartnerInvoiceController#invoiceFilter}).
 * Với mọi tổ hợp bộ lọc, tập kết quả và tổng số phải khớp bộ lọc in-memory cũ, thứ tự phải là
 * createdAt giảm dần, NULL xuống cuối (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.12).
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PartnerInvoiceFilterEquivalenceIT {

    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    @Autowired InvoiceRepository invoiceRepository;

    @Test
    @DisplayName("Specification = bộ lọc in-memory cũ cho mọi tổ hợp sourceType / invoiceRequested / khoảng ngày")
    void specification_matchesOldInMemoryFilter() {
        jdbc.execute("SET LOCAL session_replication_role = replica");
        int root = partner(null);
        int branch = partner(root);
        int grandChild = partner(branch);
        int other = partner(null);
        LocalDateTime base = LocalDateTime.of(2026, 9, 1, 10, 0);
        String[] sources = {"registration_request_id", "moov_pass_key_id", "guest_order_id", "event_registration_id", "point_topup_id"};
        int n = 0;
        for (int owner : new int[]{root, branch, grandChild, other}) {
            for (String src : sources) {
                for (int d = 0; d < 4; d++) {
                    LocalDateTime at = d == 3 ? null : base.plusDays(d * 10L).plusHours(n % 5);
                    jdbc.update("INSERT INTO invoices (partner_id, " + src + ", invoice_requested, einvoice_status, created_at) "
                            + "VALUES (?, ?, ?, 'NONE', ?)", owner, 1000 + n, n % 2 == 0, at);
                    n++;
                }
            }
        }
        em.flush();
        em.clear();

        String[] sourceTypes = {null, "", "REGISTRATION", "MOOVPASS_TOPUP", "GUEST_ORDER", "EVENT_REGISTRATION", "POINT_TOPUP", "BOGUS"};
        Boolean[] requested = {null, true, false};
        LocalDate[][] ranges = {{null, null}, {LocalDate.of(2026, 9, 1), null}, {null, LocalDate.of(2026, 9, 11)},
                {LocalDate.of(2026, 9, 11), LocalDate.of(2026, 9, 11)}, {LocalDate.of(2026, 9, 30), LocalDate.of(2026, 10, 1)}};
        Sort sort = Sort.unsorted(); // thứ tự nằm trong invoiceFilter

        for (Integer scope : Arrays.asList(root, branch)) {
            List<Invoice> all = invoiceRepository.findWithDetailsByPartnerId(scope);
            for (String st : sourceTypes) for (Boolean req : requested) for (LocalDate[] r : ranges) {
                List<Integer> expected = all.stream().filter(inv -> oldFilter(inv, st, req, r[0], r[1]))
                        .map(Invoice::getId).sorted().toList();
                var page = invoiceRepository.findAll(PartnerInvoiceController.invoiceFilter(scope, st, req, r[0], r[1]),
                        PageRequest.of(0, 1000, sort));
                List<Integer> actual = new ArrayList<>(page.getContent().stream().map(Invoice::getId).toList());
                String label = "scope=%s st=%s req=%s %s..%s".formatted(scope, st, req, r[0], r[1]);
                assertThat(page.getTotalElements()).as(label).isEqualTo(expected.size());
                // Thứ tự: createdAt giảm dần, NULL cuối.
                List<Invoice> content = page.getContent();
                for (int i = 1; i < content.size(); i++) {
                    LocalDateTime prev = content.get(i - 1).getCreatedAt(), cur = content.get(i).getCreatedAt();
                    assertThat(prev == null && cur != null).as(label + " nulls last").isFalse();
                    if (prev != null && cur != null) assertThat(prev).as(label + " desc").isAfterOrEqualTo(cur);
                }
                actual.sort(null);
                assertThat(actual).as(label).isEqualTo(expected);
            }
        }

        // Phân trang: ghép các trang = toàn bộ, không trùng.
        var spec = PartnerInvoiceController.invoiceFilter(root, null, null, null, null);
        List<Integer> paged = new ArrayList<>();
        for (int p = 0; ; p++) {
            var page = invoiceRepository.findAll(spec, PageRequest.of(p, 7, sort));
            if (page.isEmpty()) break;
            page.getContent().forEach(i -> paged.add(i.getId()));
        }
        assertThat(paged).doesNotHaveDuplicates()
                .hasSize(invoiceRepository.findWithDetailsByPartnerId(root).size());
    }

    /** Bản sao nguyên văn bộ lọc in-memory trước khi chuyển xuống SQL. */
    private static boolean oldFilter(Invoice inv, String sourceType, Boolean invoiceRequested,
                                     LocalDate fromDate, LocalDate toDate) {
        if (sourceType != null && !sourceType.isBlank()) {
            boolean isRegistration = inv.getRegistrationRequestId() != null;
            boolean isTopUp = inv.getMoovPassKeyId() != null;
            boolean isGuestOrder = inv.getGuestOrderId() != null;
            boolean isEventRegistration = inv.getEventRegistrationId() != null;
            boolean isPointTopup = inv.getPointTopupId() != null;
            if ("REGISTRATION".equals(sourceType) && !isRegistration) return false;
            if ("POINT_TOPUP".equals(sourceType) && !isPointTopup) return false;
            if ("MOOVPASS_TOPUP".equals(sourceType) && !isTopUp) return false;
            if ("GUEST_ORDER".equals(sourceType) && !isGuestOrder) return false;
            if ("EVENT_REGISTRATION".equals(sourceType) && !isEventRegistration) return false;
        }
        if (invoiceRequested != null && !invoiceRequested.equals(inv.getInvoiceRequested())) return false;
        if (fromDate != null || toDate != null) {
            if (inv.getCreatedAt() == null) return false;
            LocalDate createdDate = inv.getCreatedAt().toLocalDate();
            if (fromDate != null && createdDate.isBefore(fromDate)) return false;
            if (toDate != null && createdDate.isAfter(toDate)) return false;
        }
        return true;
    }

    private int partner(Integer parentId) {
        return jdbc.queryForObject(
                "INSERT INTO partners (name, partner_type, parent_id, is_verified, operated_by) VALUES ('INV', ?, ?, false, 'ROOT') RETURNING id",
                Integer.class, parentId == null ? "COMPLEX" : "PARTNER", parentId);
    }
}
