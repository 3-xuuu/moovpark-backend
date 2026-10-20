package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.repositories.MakeupRightRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.RenewalOfferRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.TrialBookingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A1-06 / C1: một công thức đếm chỗ cho đăng ký, duyệt, hàng chờ, học thử và học bù. */
class ClassOccupancyServiceTest {

    private static final int CLASS_ID = 7;
    private static final int SCHEDULE_ID = 70;

    private StudentClassRepository students;
    private RegistrationRequestRepository registrations;
    private RenewalOfferRepository renewals;
    private TrialBookingRepository trials;
    private MakeupRightRepository makeups;
    private ClassOccupancyService occupancy;

    @BeforeEach
    void setUp() {
        students = mock(StudentClassRepository.class);
        registrations = mock(RegistrationRequestRepository.class);
        renewals = mock(RenewalOfferRepository.class);
        trials = mock(TrialBookingRepository.class);
        makeups = mock(MakeupRightRepository.class);
        occupancy = new ClassOccupancyService(students, registrations, renewals, trials, makeups);
    }

    private ClassEntity classOf(int capacity) {
        return ClassEntity.builder().id(CLASS_ID).capacity(capacity).build();
    }

    private ClassSchedule schedule() {
        ClassSchedule s = new ClassSchedule();
        s.setId(SCHEDULE_ID);
        s.setClassId(CLASS_ID);
        return s;
    }

    @Test
    void permanentSeatsAreActiveStudentsPaidOrdersOffersAndRenewalHolds() {
        when(students.countActiveByClassId(CLASS_ID)).thenReturn(10L);
        when(registrations.countByClassIdAndStatus(CLASS_ID, RegistrationStatus.PAID)).thenReturn(1L);
        when(registrations.countLiveOffersByClassId(any(), any())).thenReturn(2L);
        when(renewals.countLiveByToClassId(any(), any())).thenReturn(3L);

        assertThat(occupancy.permanentSeatsTaken(CLASS_ID)).isEqualTo(16);
    }

    @Test
    void aSessionAddsMakeupsAndTrialsOnTopOfThePermanentSeats() {
        // Lớp 12 chỗ, 10 bé đang học, 2 học thử và 2 học bù vào buổi 7 → 14 bé: buổi đã vượt sĩ số 2 chỗ.
        when(students.countActiveByClassId(CLASS_ID)).thenReturn(10L);
        when(trials.countHeldBySchedule(SCHEDULE_ID)).thenReturn(2L);
        when(makeups.countBookedForSchedule(SCHEDULE_ID)).thenReturn(2L);

        assertThat(occupancy.sessionSeatsTaken(schedule(), true)).isEqualTo(14);
        assertThat(occupancy.sessionSeatsLeft(schedule(), classOf(12), true)).isEqualTo(-2);
    }

    @Test
    void trialsAreIgnoredWhenThePolicyDoesNotCountThem() {
        when(students.countActiveByClassId(CLASS_ID)).thenReturn(10L);
        when(trials.countHeldBySchedule(SCHEDULE_ID)).thenReturn(2L);
        when(makeups.countBookedForSchedule(SCHEDULE_ID)).thenReturn(1L);

        assertThat(occupancy.sessionSeatsTaken(schedule(), false)).isEqualTo(11);
    }

    @Test
    void aMakeupSeesTheSeatsHeldForPendingPayments() {
        // Trước đây học bù không đếm đơn giữ chỗ nên lấp vào chỗ đang giữ cho phụ huynh chưa trả tiền.
        when(students.countActiveByClassId(CLASS_ID)).thenReturn(10L);
        when(registrations.countByClassIdAndStatus(CLASS_ID, RegistrationStatus.PAID)).thenReturn(2L);

        assertThat(occupancy.sessionSeatsLeft(schedule(), classOf(12), true)).isZero();
    }

    @Test
    void anUnlimitedClassHasNoSeatLimit() {
        assertThat(occupancy.sessionSeatsLeft(schedule(), classOf(0), true)).isNull();
        assertThat(occupancy.sessionSeatsLeft(schedule(), ClassEntity.builder().id(CLASS_ID).build(), true)).isNull();
    }
}
