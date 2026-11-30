package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.MeetingBooking;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.MeetingBookingRepository;
import com.moovpark.moovparkbackend.services.MeetingBookingService;
import com.moovpark.moovparkbackend.services.portal.InvestmentAccessGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** UAT 10.5.2: sales đặt lịch hẹn trên hồ sơ đầu tư; giờ hẹn là thời điểm tuyệt đối lưu UTC. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AdminInvestmentMeetingsTest {

    @Mock InvestmentRepository investmentRepository;
    @Mock MeetingBookingRepository meetingBookingRepository;
    @Mock MeetingBookingService meetingBookingService;
    @Mock InvestmentAccessGuard accessGuard;
    @InjectMocks AdminInvestmentController controller;

    private final User sales = User.builder().id(3).build();

    @BeforeEach
    void setUp() {
        Investment inv = new Investment();
        inv.setId(11);
        inv.setFullName("Investor A");
        inv.setEmail("a@example.test");
        when(investmentRepository.findById(11)).thenReturn(Optional.of(inv));
        when(accessGuard.forbidden(any(), any())).thenReturn(false);
        when(meetingBookingService.createBooking(anyInt(), anyString(), anyString(), any(), any(), anyInt(), any()))
                .thenAnswer(i -> MeetingBooking.builder().id(5).investmentId(11).scheduledAt(i.getArgument(4))
                        .durationMinutes(i.getArgument(5)).status("PENDING").build());
    }

    @Test
    void offsetTimeIsStoredAsUtcAndReturnedWithZ() {
        Instant when = Instant.now().plusSeconds(86_400);
        // Cùng thời điểm nhưng viết theo múi giờ +07: phải lưu đúng UTC.
        String local = when.atOffset(ZoneOffset.ofHours(7)).toString();

        var res = controller.createMeeting(11, new AdminInvestmentController.MeetingCreateRequest(local, 30, null), sales);

        ArgumentCaptor<LocalDateTime> stored = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(meetingBookingService).createBooking(eq(11), anyString(), anyString(), any(), stored.capture(), eq(30), any());
        assertThat(stored.getValue().toInstant(ZoneOffset.UTC).getEpochSecond()).isEqualTo(when.getEpochSecond());
        var view = (AdminInvestmentController.MeetingView) res.getBody();
        assertThat(Instant.parse(view.scheduledAt()).getEpochSecond()).isEqualTo(when.getEpochSecond());
        assertThat(view.scheduledAt()).endsWith("Z");
    }

    @Test
    void timeWithoutZoneIsRejected() {
        assertThatThrownBy(() -> controller.createMeeting(11,
                new AdminInvestmentController.MeetingCreateRequest("2099-01-01T10:00", 30, null), sales))
                .isInstanceOf(BusinessException.class);
        verify(meetingBookingService, never()).createBooking(anyInt(), anyString(), anyString(), any(), any(), anyInt(), any());
    }

    @Test
    void clearlyPastTimeIsRejected() {
        String past = Instant.now().minusSeconds(3_600).toString();
        assertThatThrownBy(() -> controller.createMeeting(11,
                new AdminInvestmentController.MeetingCreateRequest(past, 30, null), sales))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void salesCannotReopenCancelledMeetingOrCloseLiveOne() {
        for (String from : List.of("CANCELLED", "COMPLETED", "LIVE")) {
            when(meetingBookingRepository.findById(5)).thenReturn(Optional.of(
                    MeetingBooking.builder().id(5).investmentId(11).status(from).build()));
            assertThatThrownBy(() -> controller.updateMeetingStatus(11, 5,
                    new AdminInvestmentController.MeetingStatusRequest("CONFIRMED"), sales))
                    .as(from).isInstanceOf(BusinessException.class);
        }
        verify(meetingBookingService, never()).updateStatus(anyInt(), anyString());
    }

    @Test
    void meetingOfAnotherInvestmentIsNotFound() {
        when(meetingBookingRepository.findById(5)).thenReturn(Optional.of(
                MeetingBooking.builder().id(5).investmentId(99).status("PENDING").build()));
        ResponseEntity<?> res = controller.updateMeetingStatus(11, 5,
                new AdminInvestmentController.MeetingStatusRequest("CANCELLED"), sales);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
