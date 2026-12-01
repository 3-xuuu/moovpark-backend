package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PayrollItem;
import com.moovpark.moovparkbackend.models.PayrollPeriod;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PayrollItemType;
import com.moovpark.moovparkbackend.models.enums.PayrollPeriodStatus;
import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.PayrollItemRepository;
import com.moovpark.moovparkbackend.repositories.PayrollPeriodRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * P0-8 (ROLE-AUDIT PHẦN 4, Đợt D, bổ sung 22/09/2026) — giữ nguyên quyết định
 * 11/09/2026 (kế toán root vẫn được duyệt + xác nhận chi bảng lương), nhưng
 * KHÔNG ai được duyệt/chi 1 kỳ CÓ CHỨA phiếu lương của chính mình — hành động
 * đó chỉ chủ trường làm được trong trường hợp này. Cộng thêm: không ai tự
 * sửa/thêm dòng lương cho chính phiếu của mình ở bất kỳ trạng thái kỳ nào.
 * Chủ trường không phải staff nên không bao giờ rơi vào 2 trường hợp trên qua
 * bảng lương staff — xem {@code PayrollServiceImpl.isSelf} javadoc.
 */
class P08PayrollSelfApprovalIT extends RoleAuditTestSupport {

    @Autowired PayrollPeriodRepository payrollPeriodRepository;
    @Autowired PayrollItemRepository payrollItemRepository;

    private PayrollPeriod periodFor(Partner root, PayrollPeriodStatus status) {
        PayrollPeriod period = PayrollPeriod.builder()
                .partnerId(root.getId())
                .period(LocalDate.now().withDayOfMonth(1))
                .status(status)
                .currency("VND")
                .build();
        return payrollPeriodRepository.save(period);
    }

    private void itemFor(PayrollPeriod period, Integer staffId, PayrollItemType type, BigDecimal amount) {
        payrollItemRepository.save(PayrollItem.builder()
                .periodId(period.getId())
                .partnerId(period.getPartnerId())
                .staffId(staffId)
                .subjectType(PayrollSubjectType.STAFF)
                .itemType(type)
                .amount(amount)
                .currency(period.getCurrency())
                .build());
    }

    private Integer staffIdOf(User user) {
        return staffRepository.findByUserId(user.getId()).orElseThrow().getId();
    }

    @Test
    @DisplayName("P0-8a: kế toán duyệt kỳ LOCKED có phiếu của chính mình -> được (UAT 7.3.1 bỏ luật này)")
    void accountantApprovingPeriodWithOwnPayslipIsAllowed() throws Exception {
        Partner center = rootCenter("A");
        User accountant = staffOf(center, StaffRole.ACCOUNTANT);
        PayrollPeriod period = periodFor(center, PayrollPeriodStatus.LOCKED);
        itemFor(period, staffIdOf(accountant), PayrollItemType.BASE, BigDecimal.valueOf(10_000_000));

        MvcResult r = mockMvc.perform(post("/api/partner/payroll/periods/" + period.getId() + "/approve")
                        .header("Authorization", bearer(accountant)))
                .andReturn();

        System.out.println("[P0-8a] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(200, r.getResponse().getStatus(),
                "UAT 7.3.1: kế toán được tự duyệt kỳ có phiếu lương của chính mình; dấu vết nằm ở nhật ký audit.");
    }

    @Test
    @DisplayName("P0-8b: kế toán duyệt kỳ LOCKED KHÔNG có phiếu của mình -> qua được")
    void accountantApprovingPeriodWithoutOwnPayslipSucceeds() throws Exception {
        Partner center = rootCenter("B");
        User accountant = staffOf(center, StaffRole.ACCOUNTANT);
        User reception = staffOf(center, StaffRole.RECEPTION);
        PayrollPeriod period = periodFor(center, PayrollPeriodStatus.LOCKED);
        itemFor(period, staffIdOf(reception), PayrollItemType.BASE, BigDecimal.valueOf(8_000_000));

        MvcResult r = mockMvc.perform(post("/api/partner/payroll/periods/" + period.getId() + "/approve")
                        .header("Authorization", bearer(accountant)))
                .andReturn();

        System.out.println("[P0-8b] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertNotEquals(403, r.getResponse().getStatus(),
                "Kỳ không có phiếu của kế toán thì kế toán vẫn duyệt được.");
    }

    @Test
    @DisplayName("P0-8c: chủ trường duyệt kỳ LOCKED có phiếu của kế toán -> không bị chặn (không giới hạn)")
    void ownerApprovingPeriodWithAccountantPayslipIsNotBlocked() throws Exception {
        Partner center = rootCenter("C");
        User owner = ownerUserOf(center);
        User accountant = staffOf(center, StaffRole.ACCOUNTANT);
        PayrollPeriod period = periodFor(center, PayrollPeriodStatus.LOCKED);
        itemFor(period, staffIdOf(accountant), PayrollItemType.BASE, BigDecimal.valueOf(10_000_000));

        MvcResult r = mockMvc.perform(post("/api/partner/payroll/periods/" + period.getId() + "/approve")
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[P0-8c] status=" + r.getResponse().getStatus());
        assertNotEquals(403, r.getResponse().getStatus(), "Chủ trường không bị giới hạn bởi guard tự duyệt.");
    }

    @Test
    @DisplayName("P0-8d: kế toán xác nhận chi (mark-paid) kỳ APPROVED có phiếu của chính mình -> được (UAT 7.3.1 bỏ luật này)")
    void accountantMarkingPaidWithOwnPayslipIsAllowed() throws Exception {
        Partner center = rootCenter("D");
        User accountant = staffOf(center, StaffRole.ACCOUNTANT);
        PayrollPeriod period = periodFor(center, PayrollPeriodStatus.APPROVED);
        itemFor(period, staffIdOf(accountant), PayrollItemType.BASE, BigDecimal.valueOf(10_000_000));

        MvcResult r = mockMvc.perform(post("/api/partner/payroll/periods/" + period.getId() + "/mark-paid")
                        .header("Authorization", bearer(accountant)))
                .andReturn();

        System.out.println("[P0-8d] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(200, r.getResponse().getStatus(),
                "UAT 7.3.1: kế toán được tự xác nhận chi kỳ có phiếu lương của chính mình; dấu vết nằm ở nhật ký audit.");
    }

    @Test
    @DisplayName("P0-8e: kế toán tự thêm dòng thưởng cho chính mình (kỳ DRAFT) -> 403")
    void accountantAddingItemToOwnPayslipIsBlocked() throws Exception {
        Partner center = rootCenter("E");
        User accountant = staffOf(center, StaffRole.ACCOUNTANT);
        PayrollPeriod period = periodFor(center, PayrollPeriodStatus.DRAFT);
        Integer accountantStaffId = staffIdOf(accountant);

        String body = "{\"staffId\":" + accountantStaffId + ",\"itemType\":\"BONUS\",\"amount\":5000000}";
        MvcResult r = mockMvc.perform(post("/api/partner/payroll/periods/" + period.getId() + "/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(accountant)))
                .andReturn();

        System.out.println("[P0-8e] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "Nhân viên không được tự thêm dòng lương cho chính mình (P0-8).");
    }

    @Test
    @DisplayName("P0-8f: kế toán thêm dòng thưởng cho người KHÁC (kỳ DRAFT) -> qua được")
    void accountantAddingItemToOtherStaffSucceeds() throws Exception {
        Partner center = rootCenter("F");
        User accountant = staffOf(center, StaffRole.ACCOUNTANT);
        User reception = staffOf(center, StaffRole.RECEPTION);
        PayrollPeriod period = periodFor(center, PayrollPeriodStatus.DRAFT);
        Integer receptionStaffId = staffIdOf(reception);

        String body = "{\"staffId\":" + receptionStaffId + ",\"itemType\":\"BONUS\",\"amount\":5000000}";
        MvcResult r = mockMvc.perform(post("/api/partner/payroll/periods/" + period.getId() + "/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(accountant)))
                .andReturn();

        System.out.println("[P0-8f] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertNotEquals(403, r.getResponse().getStatus(),
                "Thêm dòng lương cho người khác (không phải chính mình) vẫn phải qua được.");
    }

    @Test
    @DisplayName("P0-8g: kế toán ghi nhận đã chi cho chính mình (kỳ APPROVED) -> 403")
    void accountantRecordingPayoutForSelfIsBlocked() throws Exception {
        Partner center = rootCenter("G");
        User accountant = staffOf(center, StaffRole.ACCOUNTANT);
        PayrollPeriod period = periodFor(center, PayrollPeriodStatus.APPROVED);
        Integer accountantStaffId = staffIdOf(accountant);
        itemFor(period, accountantStaffId, PayrollItemType.BASE, BigDecimal.valueOf(10_000_000));

        String body = "{\"staffId\":" + accountantStaffId + "}";
        MvcResult r = mockMvc.perform(post("/api/partner/payroll/periods/" + period.getId() + "/payouts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(accountant)))
                .andReturn();

        System.out.println("[P0-8g] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "Kế toán không được tự ghi nhận đã chi cho chính mình (P0-8).");
    }
}
