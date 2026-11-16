package com.moovpark.moovparkbackend;

import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.models.RevenueLedger;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Retest production 16/11 (TC-E-20): UPDATE số tiền và DELETE dòng sổ cái / hoá đơn đã xác nhận trước đây đều thành
 * công vì chỉ có trigger bất biến cho tiền tệ. V154 thêm trigger. Mỗi kiểm tra một test riêng: lỗi SQL làm hỏng
 * transaction Postgres nên không gộp được hai lệnh lỗi trong một test.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FinanceImmutabilityIT {

    @Autowired RevenueLedgerRepository ledgerRepository;
    @Autowired InvoiceRepository invoiceRepository;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository userRepository;
    @Autowired PartnerRepository partnerRepository;

    /** Hoá đơn có FK tới partners → cần một đối tác thật (rollback cùng transaction của test). */
    private Integer partnerId() {
        String id = UUID.randomUUID().toString().substring(0, 8);
        User owner = userRepository.save(User.builder()
                .username("fin-" + id + "@test.local").email("fin-" + id + "@test.local")
                .password("{noop}x").fullName("fin").isActive(true).roles(Set.of(UserRole.CENTER)).build());
        return partnerRepository.save(Partner.builder().name("fin-" + id).type(PartnerType.CENTER)
                .userId(owner.getId()).status(PartnerStatus.ACTIVATE).planName("PRO").build()).getId();
    }

    private RevenueLedger ledgerRow() {
        return ledgerRepository.saveAndFlush(RevenueLedger.builder()
                .occurredAt(LocalDateTime.now())
                .complexId(1)
                .sourceType(RevenueSourceType.values()[0])
                .sourceRefId(1)
                .grossAmount(new BigDecimal("100000.00"))
                .commissionRate(BigDecimal.ZERO)
                .zoneNet(BigDecimal.ZERO)
                .complexNet(new BigDecimal("100000.00"))
                .currencyCode("VND")
                .build());
    }

    private Invoice invoice(InvoiceStatus status) {
        return invoiceRepository.saveAndFlush(Invoice.builder()
                .partnerId(partnerId())
                .amount(new BigDecimal("400000.00"))
                .currencyCode("VND")
                .status(status)
                .build());
    }

    @Test
    @DisplayName("E-20: UPDATE gross_amount của dòng sổ cái bị từ chối")
    void ledgerAmountCannotBeChanged() {
        RevenueLedger row = ledgerRow();
        assertThatThrownBy(() -> jdbc.update("UPDATE revenue_ledger SET gross_amount = 1 WHERE id = ?", row.getId()))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("append-only");
    }

    @Test
    @DisplayName("E-20: DELETE dòng sổ cái bị từ chối")
    void ledgerRowCannotBeDeleted() {
        RevenueLedger row = ledgerRow();
        assertThatThrownBy(() -> jdbc.update("DELETE FROM revenue_ledger WHERE id = ?", row.getId()))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("append-only");
    }

    @Test
    @DisplayName("E-20: ghi chú của dòng sổ cái vẫn sửa được (không phải dữ liệu tiền)")
    void ledgerNoteStaysEditable() {
        RevenueLedger row = ledgerRow();
        assertThat(jdbc.update("UPDATE revenue_ledger SET note = 'đã đối soát' WHERE id = ?", row.getId())).isEqualTo(1);
    }

    @Test
    @DisplayName("E-20: UPDATE amount của hoá đơn đã xác nhận bị từ chối")
    void confirmedInvoiceAmountCannotBeChanged() {
        Invoice invoice = invoice(InvoiceStatus.CONFIRMED);
        assertThatThrownBy(() -> jdbc.update("UPDATE invoices SET amount = 1 WHERE id = ?", invoice.getId()))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("immutable");
    }

    @Test
    @DisplayName("E-20: DELETE hoá đơn đã xác nhận bị từ chối")
    void confirmedInvoiceCannotBeDeleted() {
        Invoice invoice = invoice(InvoiceStatus.CONFIRMED);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM invoices WHERE id = ?", invoice.getId()))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("cannot be deleted");
    }

    @Test
    @DisplayName("E-20: hoá đơn chưa xác nhận vẫn sửa số tiền và xác nhận được")
    void pendingInvoiceStaysEditable() {
        Invoice invoice = invoice(InvoiceStatus.PENDING);
        assertThat(jdbc.update("UPDATE invoices SET amount = 450000 WHERE id = ?", invoice.getId())).isEqualTo(1);
        assertThat(jdbc.update("UPDATE invoices SET status = 'CONFIRMED' WHERE id = ?", invoice.getId())).isEqualTo(1);
    }
}
