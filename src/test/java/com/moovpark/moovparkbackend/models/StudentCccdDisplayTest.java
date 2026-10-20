package com.moovpark.moovparkbackend.models;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** A13-04/Q38: CCCD không hiển thị với học viên dưới 14 tuổi hoặc chưa biết ngày sinh. */
class StudentCccdDisplayTest {

    private Student student(LocalDate dob) {
        Student s = new Student();
        s.setCccd("012345678901");
        s.setDateOfBirth(dob);
        return s;
    }

    @Test
    void hiddenForAChildUnderFourteen() {
        assertThat(student(LocalDate.now().minusYears(13).minusDays(1)).getCccdForDisplay()).isNull();
    }

    @Test
    void shownFromFourteen() {
        assertThat(student(LocalDate.now().minusYears(14)).getCccdForDisplay()).isEqualTo("012345678901");
    }

    @Test
    void hiddenWhenTheBirthDateIsUnknown() {
        assertThat(student(null).getCccdForDisplay()).isNull();
    }

    @Test
    void nullStaysNull() {
        Student s = student(LocalDate.now().minusYears(20));
        s.setCccd(null);
        assertThat(s.getCccdForDisplay()).isNull();
    }
}
