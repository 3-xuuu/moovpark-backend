package com.moovpark.moovparkbackend.services.migration;

import com.moovpark.moovparkbackend.models.enums.Gender;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.services.migration.MigrationNormalizer.DateOrder;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MigrationNormalizerTest {

    @Test
    void dateOrder_isDetectedPerColumn_notPerCountry() {
        // PSE One (VN) xuất MM/DD/YYYY → cột có giá trị >12 ở vị trí 2 → MDY.
        assertThat(MigrationNormalizer.detectDateOrder(List.of("01/31/2010", "12/05/2012", "07/04/2015"))).isEqualTo(DateOrder.MDY);
        // Excel tay VN → DMY.
        assertThat(MigrationNormalizer.detectDateOrder(List.of("12/03/2018", "5/7/2020", "31/12/2017"))).isEqualTo(DateOrder.DMY);
        // Không có bằng chứng → AUTO (caller mặc định DMY).
        assertThat(MigrationNormalizer.detectDateOrder(List.of("05/07/2020", "01/02/2019"))).isEqualTo(DateOrder.AUTO);
        // ISO → YMD.
        assertThat(MigrationNormalizer.detectDateOrder(List.of("2019-01-30"))).isEqualTo(DateOrder.YMD);
    }

    @Test
    void parseDate_handlesAllShapes() {
        assertThat(MigrationNormalizer.parseDate("12/03/2018", DateOrder.DMY)).contains(LocalDate.of(2018, 3, 12));
        assertThat(MigrationNormalizer.parseDate("01/31/2010", DateOrder.MDY)).contains(LocalDate.of(2010, 1, 31));
        assertThat(MigrationNormalizer.parseDate("2019-01-30", DateOrder.DMY)).contains(LocalDate.of(2019, 1, 30));
        assertThat(MigrationNormalizer.parseDate("5/7/20", DateOrder.DMY)).contains(LocalDate.of(2020, 7, 5));
        assertThat(MigrationNormalizer.parseDate("43831", DateOrder.DMY)).contains(LocalDate.of(2020, 1, 1)); // Excel serial
        assertThat(MigrationNormalizer.parseDate("31/12/2017", DateOrder.MDY)).isEmpty(); // tháng 31 không tồn tại
        assertThat(MigrationNormalizer.parseDate("abc", DateOrder.DMY)).isEmpty();
        assertThat(MigrationNormalizer.parseDate("", DateOrder.DMY)).isEmpty();
    }

    @Test
    void money_vietnameseAndWesternSeparators() {
        assertThat(MigrationNormalizer.parseMoney("2.400.000")).contains(new BigDecimal("2400000"));
        assertThat(MigrationNormalizer.parseMoney("2,400,000.50")).contains(new BigDecimal("2400000.50"));
        assertThat(MigrationNormalizer.parseMoney("$120")).contains(new BigDecimal("120"));
        assertThat(MigrationNormalizer.parseMoney("120.00")).contains(new BigDecimal("120.00"));
        assertThat(MigrationNormalizer.parseMoney("1.5tr")).contains(new BigDecimal("1500000.0"));
        assertThat(MigrationNormalizer.parseMoney("-300")).contains(new BigDecimal("-300"));
        assertThat(MigrationNormalizer.parseMoney("")).isEmpty();
        assertThat(MigrationNormalizer.parseMoney("n/a")).isEmpty();
    }

    @Test
    void genderAndStatus_codesAndWords() {
        assertThat(MigrationNormalizer.parseGender("Nữ")).isEqualTo(Gender.FEMALE);
        assertThat(MigrationNormalizer.parseGender("0")).isEqualTo(Gender.FEMALE);   // PSE One
        assertThat(MigrationNormalizer.parseGender("F")).isEqualTo(Gender.FEMALE);
        assertThat(MigrationNormalizer.parseGender("nam")).isEqualTo(Gender.MALE);
        assertThat(MigrationNormalizer.parseGender("1")).isEqualTo(Gender.MALE);

        assertThat(MigrationNormalizer.parseStudentStatus("đang học")).isEqualTo(StudentStatus.CURRENTLY_STUDYING);
        assertThat(MigrationNormalizer.parseStudentStatus("1")).isEqualTo(StudentStatus.CURRENTLY_STUDYING);
        assertThat(MigrationNormalizer.parseStudentStatus("0")).isEqualTo(StudentStatus.NO_LONGER_STUDYING);
        assertThat(MigrationNormalizer.parseStudentStatus("2")).isEqualTo(StudentStatus.TEMPORARILY_SUSPENDED);
        assertThat(MigrationNormalizer.parseStudentStatus("Tạm nghỉ")).isEqualTo(StudentStatus.TEMPORARILY_SUSPENDED);
        assertThat(MigrationNormalizer.parseStudentStatus("Đã nghỉ")).isEqualTo(StudentStatus.NO_LONGER_STUDYING);
        assertThat(MigrationNormalizer.parseStudentStatus("Tốt nghiệp")).isEqualTo(StudentStatus.FINISH);
        assertThat(MigrationNormalizer.parseStudentStatus("")).isEqualTo(StudentStatus.CURRENTLY_STUDYING);

        assertThat(MigrationNormalizer.parseLeadStage("Đã chốt")).isEqualTo(LeadStage.WON);
        assertThat(MigrationNormalizer.parseLeadStage("học thử")).isEqualTo(LeadStage.TRIAL);
        assertThat(MigrationNormalizer.parseLeadStage("")).isEqualTo(LeadStage.NEW);
    }

    @Test
    void names_lastFirstAndSplitPhones() {
        assertThat(MigrationNormalizer.joinName(null, null, "Smith, Jane")).isEqualTo("Jane Smith");
        assertThat(MigrationNormalizer.joinName("Lily", "Smith", null)).isEqualTo("Smith Lily");
        assertThat(MigrationNormalizer.joinName(null, null, "  Nguyễn   Minh An ")).isEqualTo("Nguyễn Minh An");
        assertThat(MigrationNormalizer.splitPhones("0912 345 678 / 0987654321")).containsExactly("0912 345 678", "0987654321");
        assertThat(MigrationNormalizer.restoreTrunkZero("901234567", "VN")).isEqualTo("0901234567");
        assertThat(MigrationNormalizer.restoreTrunkZero("91234567", "SG")).isEqualTo("91234567");
    }
}
