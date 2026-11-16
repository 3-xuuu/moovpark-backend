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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Retest production 16/11 (TC-E-16): (1) khấu trừ nhập tay làm thực nhận âm (-1.000.000) vẫn được lưu;
 * (2) người tạo kỳ lương tự duyệt kỳ do mình tạo dù còn người duyệt khác.
 */
class PayrollPeriodSafetyIT extends RoleAuditTestSupport {

    @Autowired PayrollPeriodRepository periodRepository;
    @Autowired PayrollItemRepository itemRepository;

    private PayrollPeriod period(Partner root, PayrollPeriodStatus status, Integer createdBy) {
        return periodRepository.save(PayrollPeriod.builder()
                .partnerId(root.getId()).period(LocalDate.now().withDayOfMonth(1))
                .status(status).currency("VND").createdBy(createdBy).build());
    }

    private void baseSalary(PayrollPeriod period, User staffUser, long amount) {
        itemRepository.save(PayrollItem.builder()
                .periodId(period.getId()).partnerId(period.getPartnerId())
                .staffId(staffRepository.findByUserId(staffUser.getId()).orElseThrow().getId())
                .subjectType(PayrollSubjectType.STAFF).itemType(PayrollItemType.BASE)
                .amount(BigDecimal.valueOf(amount)).currency("VND").build());
    }

    private MvcResult addDeduction(PayrollPeriod period, User staffUser, User caller, long amount) throws Exception {
        Integer staffId = staffRepository.findByUserId(staffUser.getId()).orElseThrow().getId();
        String json = "{\"staffId\":" + staffId + ",\"itemType\":\"DEDUCTION\",\"amount\":" + amount + ",\"label\":\"QA\"}";
        return mockMvc.perform(post("/api/partner/payroll/periods/" + period.getId() + "/items")
                .contentType(MediaType.APPLICATION_JSON).content(json)
                .header("Authorization", bearer(caller))).andReturn();
    }

    private int approve(PayrollPeriod period, User caller) throws Exception {
        return mockMvc.perform(post("/api/partner/payroll/periods/" + period.getId() + "/approve")
                .header("Authorization", bearer(caller))).andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("E-16: khấu trừ 7.000.000 trên lương 6.000.000 bị chặn; khấu trừ 1.000.000 vẫn được")
    void deductionCannotMakeNetNegative() throws Exception {
        Partner center = rootCenter("E16a");
        User owner = ownerUserOf(center);
        User staff = staffOf(center, StaffRole.RECEPTION);
        PayrollPeriod period = period(center, PayrollPeriodStatus.DRAFT, owner.getId());
        baseSalary(period, staff, 6_000_000);

        MvcResult tooMuch = addDeduction(period, staff, owner, 7_000_000);
        assertThat(tooMuch.getResponse().getStatus()).as(body(tooMuch)).isEqualTo(400);
        assertThat(body(tooMuch)).contains("PAYROLL_NET_NEGATIVE");
        assertThat(itemRepository.findByPeriodIdOrderByStaffIdAscItemTypeAsc(period.getId())).hasSize(1);

        MvcResult fine = addDeduction(period, staff, owner, 1_000_000);
        assertThat(fine.getResponse().getStatus()).as(body(fine)).isBetween(200, 201);
    }

    @Test
    @DisplayName("E-16: chủ tạo kỳ và còn kế toán đang hoạt động → chủ không tự duyệt (403), kế toán duyệt được")
    void ownerCannotApproveOwnPeriodWhenAnAccountantExists() throws Exception {
        Partner center = rootCenter("E16b");
        User owner = ownerUserOf(center);
        User accountant = staffOf(center, StaffRole.ACCOUNTANT);
        User staff = staffOf(center, StaffRole.RECEPTION);
        PayrollPeriod period = period(center, PayrollPeriodStatus.LOCKED, owner.getId());
        baseSalary(period, staff, 6_000_000);

        assertThat(approve(period, owner)).isEqualTo(403);
        assertThat(approve(period, accountant)).isEqualTo(200);
    }

    @Test
    @DisplayName("E-16: trung tâm chỉ có chủ → chủ tạo kỳ vẫn tự duyệt được")
    void soleOwnerCanApproveOwnPeriod() throws Exception {
        Partner center = rootCenter("E16c");
        User owner = ownerUserOf(center);
        User staff = staffOf(center, StaffRole.RECEPTION);
        PayrollPeriod period = period(center, PayrollPeriodStatus.LOCKED, owner.getId());
        baseSalary(period, staff, 6_000_000);

        assertThat(approve(period, owner)).isEqualTo(200);
    }

    @Test
    @DisplayName("E-16: kế toán tạo kỳ thì không tự duyệt (chủ luôn là người khác), chủ duyệt được")
    void accountantCannotApproveOwnPeriod() throws Exception {
        Partner center = rootCenter("E16d");
        User owner = ownerUserOf(center);
        User accountant = staffOf(center, StaffRole.ACCOUNTANT);
        User staff = staffOf(center, StaffRole.RECEPTION);
        PayrollPeriod period = period(center, PayrollPeriodStatus.LOCKED, accountant.getId());
        baseSalary(period, staff, 6_000_000);

        assertThat(approve(period, accountant)).isEqualTo(403);
        assertThat(approve(period, owner)).isEqualTo(200);
    }

    @Test
    @DisplayName("E-16: kỳ cũ không có người tạo thì không bị chặn")
    void legacyPeriodWithoutCreatorIsNotBlocked() throws Exception {
        Partner center = rootCenter("E16e");
        User owner = ownerUserOf(center);
        staffOf(center, StaffRole.ACCOUNTANT);
        User staff = staffOf(center, StaffRole.RECEPTION);
        PayrollPeriod period = period(center, PayrollPeriodStatus.LOCKED, null);
        baseSalary(period, staff, 6_000_000);

        assertThat(approve(period, owner)).isEqualTo(200);
    }
}
