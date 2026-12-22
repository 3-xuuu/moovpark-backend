package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.dto.request.EventRegistrationRequests.ApproveRegistrationRequest;
import com.moovpark.moovparkbackend.models.Event;
import com.moovpark.moovparkbackend.models.EventRegistration;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.EventRegistrationRepository;
import com.moovpark.moovparkbackend.repositories.EventRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PartnerScopeResolver;
import com.moovpark.moovparkbackend.services.QRCodeService;
import com.moovpark.moovparkbackend.services.TenantPublicUrlResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import org.mockito.ArgumentCaptor;

@ExtendWith(MockitoExtension.class)
class EventRegistrationServiceImplScopeTest {

    @Mock EventRegistrationRepository registrationRepository;
    @Mock com.moovpark.moovparkbackend.services.PublicWebsitePolicy publicWebsitePolicy;
    @Mock EventRepository eventRepository;
    @Mock InvoiceRepository invoiceRepository;
    @Mock PartnerRepository partnerRepository;
    @Mock PartnerScopeResolver partnerScopeResolver;
    @Mock CallerContextService callerContextService;
    @Mock QRCodeService qrCodeService;
    @Mock EmailService emailService;
    @Mock TenantPublicUrlResolver tenantPublicUrlResolver;
    @Mock com.moovpark.moovparkbackend.utils.PhoneBlindIndex phoneBlindIndex;
    @Mock com.moovpark.moovparkbackend.services.BankAccountService bankAccountService;
    @Mock com.moovpark.moovparkbackend.services.FinanceSettingsService financeSettingsService;
    @Mock com.moovpark.moovparkbackend.services.RevenueLedgerService revenueLedgerService;

    @InjectMocks EventRegistrationServiceImpl service;

    @Test
    void rootCanListAChildInsideItsTenantTree() {
        User caller = User.builder().id(10).build();
        PageRequest page = PageRequest.of(0, 25);
        when(callerContextService.resolve(caller)).thenReturn(rootContext());
        when(partnerScopeResolver.resolve(1)).thenReturn(List.of(1, 2));
        when(partnerScopeResolver.resolve(2)).thenReturn(List.of(2));
        when(phoneBlindIndex.searchTerms("")).thenReturn(com.moovpark.moovparkbackend.utils.PhoneBlindIndex.SearchTerms.NONE);
        when(registrationRepository.pageByPartnerScope(List.of(2), "", "", "", "", "", page))
                .thenReturn(Page.empty(page));

        Page<EventRegistration> result = service.pagePartnerRegistrations(
                caller, 2, "", "", page);

        assertThat(result).isEmpty();
        verify(registrationRepository).pageByPartnerScope(List.of(2), "", "", "", "", "", page);
    }

    @Test
    void callerCannotListAnotherTenant() {
        User caller = User.builder().id(10).build();
        when(callerContextService.resolve(caller)).thenReturn(rootContext());
        when(partnerScopeResolver.resolve(1)).thenReturn(List.of(1, 2));

        assertThatThrownBy(() -> service.pagePartnerRegistrations(
                caller, 99, "", "", PageRequest.of(0, 25)))
                .isInstanceOf(ForbiddenException.class);

        verify(registrationRepository, never()).pageByPartnerScope(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void callerCannotMutateAnotherTenantsRegistrationById() {
        User caller = User.builder().id(10).build();
        EventRegistration foreign = EventRegistration.builder()
                .id(77)
                .partnerId(99)
                .status("PENDING")
                .build();
        when(registrationRepository.findById(77)).thenReturn(Optional.of(foreign));
        when(callerContextService.resolve(caller)).thenReturn(rootContext());
        when(partnerScopeResolver.resolve(1)).thenReturn(List.of(1, 2));

        assertThatThrownBy(() -> service.rejectRegistration(caller, 77, "not ours"))
                .isInstanceOf(ForbiddenException.class);

        verify(registrationRepository, never()).save(any());
        verifyNoInteractions(eventRepository);
    }

    @Test
    void approvingPaidEventCreatesConfirmedInvoiceWithSnapshotAmount() {
        User caller = User.builder().id(10).build();
        EventRegistration registration = EventRegistration.builder()
                .id(77).eventId(9).partnerId(1).customerName("Guest")
                .customerPhone("0900000000").numberOfPeople(3).status("PENDING").build();
        Event event = Event.builder().id(9).partnerId(1).title("Workshop")
                .price(BigDecimal.valueOf(120_000)).capacity(20).currentBookings(2)
                .endDate(LocalDateTime.now().plusDays(2)).isActive(true).build();

        when(registrationRepository.findById(77)).thenReturn(Optional.of(registration));
        when(callerContextService.resolve(caller)).thenReturn(rootContext());
        when(partnerScopeResolver.resolve(1)).thenReturn(List.of(1, 2));
        when(eventRepository.findById(9)).thenReturn(Optional.of(event));
        when(registrationRepository.findByTicketCode(any())).thenReturn(Optional.empty());
        when(qrCodeService.generateQrCode(any())).thenReturn("qr");
        when(registrationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(invoiceRepository.findByEventRegistrationId(77)).thenReturn(Optional.empty());

        service.approveRegistration(caller, 77,
                new ApproveRegistrationRequest(null, null, null, null, null, null, null,
                        true, "ACME", "TAX", "Address", "billing@acme.test"));

        assertThat(registration.getAmount()).isEqualByComparingTo("360000");
        assertThat(registration.getConfirmedAt()).isNotNull();
        ArgumentCaptor<Invoice> invoiceCaptor = ArgumentCaptor.forClass(Invoice.class);
        verify(invoiceRepository).save(invoiceCaptor.capture());
        Invoice invoice = invoiceCaptor.getValue();
        assertThat(invoice.getEventRegistrationId()).isEqualTo(77);
        assertThat(invoice.getAmount()).isEqualByComparingTo("360000");
        assertThat(invoice.getStatus().name()).isEqualTo("CONFIRMED");
        assertThat(invoice.getInvoiceRequested()).isTrue();
    }

    // 8 digits is a Singapore number, 7 a Brunei number.
    @ParameterizedTest
    @ValueSource(strings = {"+65 8123 4567", "81234567", "7123456", "0900 000 000"})
    void acceptsPhoneNumbersOfEveryCountryWeServe(String phone) {
        when(eventRepository.findById(9)).thenReturn(Optional.of(openEvent()));
        when(registrationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.submitRegistration(guest(phone)).getCustomerPhone()).isEqualTo(phone);
    }

    @ParameterizedTest
    @ValueSource(strings = {"812345", "1234567890123456"})
    void rejectsPhoneNumbersThatAreTooShortOrTooLong(String phone) {
        when(eventRepository.findById(9)).thenReturn(Optional.of(openEvent()));

        assertThatThrownBy(() -> service.submitRegistration(guest(phone)))
                .isInstanceOf(IllegalArgumentException.class);
        verify(registrationRepository, never()).save(any());
    }

    private static Event openEvent() {
        return Event.builder().id(9).partnerId(1).title("Workshop").isActive(true).build();
    }

    private static EventRegistration guest(String phone) {
        return EventRegistration.builder().eventId(9).customerName("Guest").customerPhone(phone).numberOfPeople(1).build();
    }

    private static CallerContext rootContext() {
        return new CallerContext(1, 1, true, null, null, true, "Root", "Root");
    }
}
