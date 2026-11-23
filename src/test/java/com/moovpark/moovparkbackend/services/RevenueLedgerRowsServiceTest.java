package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RevenueLedger;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** TC-E-13: ledger rows API scoping, validation and DTO mapping. */
class RevenueLedgerRowsServiceTest {
    private RevenueLedgerRepository ledger;
    private PartnerRepository partners;
    private CallerContextService contexts;
    private RevenueLedgerRowsService service;

    @BeforeEach
    void setup() {
        ledger = mock(RevenueLedgerRepository.class);
        partners = mock(PartnerRepository.class);
        contexts = mock(CallerContextService.class);
        service = new RevenueLedgerRowsService(ledger, partners, contexts);
        RevenueLedger row = RevenueLedger.builder().occurredAt(LocalDateTime.of(2026, 9, 1, 10, 0)).complexId(1)
                .zoneId(2).sourceType(RevenueSourceType.REGISTRATION_FEE).sourceRefId(55)
                .grossAmount(new BigDecimal("100.00")).currencyCode("VND").build();
        row.setId(9);
        when(ledger.pageComplex(any(), any(), any(), any(), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(row)));
        when(ledger.pageZone(any(), any(), any(), any(), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(row)));
    }

    private CallerContext ctx(boolean root, boolean owner, StaffRole role) {
        return new CallerContext(root ? 1 : 2, 1, root, owner ? null : 5, role, owner, "n", "r");
    }

    @Test
    void adminNeedsRootPartner() {
        assertThatThrownBy(() -> service.forRoot(null, null, null, null, 0, 20)).isInstanceOf(BusinessException.class);
        when(partners.findById(2)).thenReturn(Optional.of(Partner.builder().id(2).parentId(1).build()));
        assertThatThrownBy(() -> service.forRoot(2, null, null, null, 0, 20)).isInstanceOf(BusinessException.class);
    }

    @Test
    void adminQueriesTreeAndReturnsDtoOnly() {
        when(partners.findById(1)).thenReturn(Optional.of(Partner.builder().id(1).build()));
        var page = service.forRoot(1, null, null, " vnd ", 0, 20);
        verify(ledger).pageComplex(eq(1), any(), any(), eq("VND"), any(Pageable.class));
        var item = page.items().get(0);
        assertThat(item.partnerId()).isEqualTo(2);
        assertThat(item.sourceType()).isEqualTo("REGISTRATION_FEE");
        assertThat(item.reference()).isEqualTo("REGISTRATION_FEE#55");
        assertThat(item.amount()).isEqualByComparingTo("100");
    }

    @Test
    void sizeOver100AndBadCurrencyRejected() {
        when(partners.findById(1)).thenReturn(Optional.of(Partner.builder().id(1).build()));
        assertThatThrownBy(() -> service.forRoot(1, null, null, null, 0, 101)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.forRoot(1, null, null, "VNDX", 0, 20)).isInstanceOf(BusinessException.class);
    }

    @Test
    void rootOwnerSeesTreeBranchOwnerSeesOwnZoneOnly() {
        User u = new User();
        when(contexts.resolve(u)).thenReturn(ctx(true, true, null));
        service.forCaller(u, null, null, null, 0, 20);
        verify(ledger).pageComplex(eq(1), any(), any(), any(), any(Pageable.class));

        when(contexts.resolve(u)).thenReturn(ctx(false, true, null));
        service.forCaller(u, null, null, null, 0, 20);
        verify(ledger).pageZone(eq(2), any(), any(), any(), any(Pageable.class));
    }

    @Test
    void accountantAllowedOtherStaffForbidden() {
        User u = new User();
        when(contexts.resolve(u)).thenReturn(ctx(true, false, StaffRole.ACCOUNTANT));
        assertThat(service.forCaller(u, null, null, null, 0, 20).items()).hasSize(1);
        when(contexts.resolve(u)).thenReturn(ctx(true, false, StaffRole.RECEPTION));
        assertThatThrownBy(() -> service.forCaller(u, null, null, null, 0, 20)).isInstanceOf(ForbiddenException.class);
    }
}
