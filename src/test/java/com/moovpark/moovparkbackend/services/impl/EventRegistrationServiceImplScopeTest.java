package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.EventRegistration;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.EventRegistrationRepository;
import com.moovpark.moovparkbackend.repositories.EventRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PartnerScopeResolver;
import com.moovpark.moovparkbackend.services.QRCodeService;
import com.moovpark.moovparkbackend.services.TenantPublicUrlResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventRegistrationServiceImplScopeTest {

    @Mock EventRegistrationRepository registrationRepository;
    @Mock EventRepository eventRepository;
    @Mock PartnerRepository partnerRepository;
    @Mock PartnerScopeResolver partnerScopeResolver;
    @Mock CallerContextService callerContextService;
    @Mock QRCodeService qrCodeService;
    @Mock EmailService emailService;
    @Mock TenantPublicUrlResolver tenantPublicUrlResolver;

    @InjectMocks EventRegistrationServiceImpl service;

    @Test
    void rootCanListAChildInsideItsTenantTree() {
        User caller = User.builder().id(10).build();
        PageRequest page = PageRequest.of(0, 25);
        when(callerContextService.resolve(caller)).thenReturn(rootContext());
        when(partnerScopeResolver.resolve(1)).thenReturn(List.of(1, 2));
        when(partnerScopeResolver.resolve(2)).thenReturn(List.of(2));
        when(registrationRepository.pageByPartnerScope(List.of(2), "", "", page))
                .thenReturn(Page.empty(page));

        Page<EventRegistration> result = service.pagePartnerRegistrations(
                caller, 2, "", "", page);

        assertThat(result).isEmpty();
        verify(registrationRepository).pageByPartnerScope(List.of(2), "", "", page);
    }

    @Test
    void callerCannotListAnotherTenant() {
        User caller = User.builder().id(10).build();
        when(callerContextService.resolve(caller)).thenReturn(rootContext());
        when(partnerScopeResolver.resolve(1)).thenReturn(List.of(1, 2));

        assertThatThrownBy(() -> service.pagePartnerRegistrations(
                caller, 99, "", "", PageRequest.of(0, 25)))
                .isInstanceOf(ForbiddenException.class);

        verify(registrationRepository, never()).pageByPartnerScope(any(), any(), any(), any());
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

    private static CallerContext rootContext() {
        return new CallerContext(1, 1, true, null, null, true, "Root", "Root");
    }
}
