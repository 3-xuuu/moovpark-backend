package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.utils.TalentTutoringCodes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TalentMatchScorerTest {

    // Hồ Gươm, Hà Nội; điểm cách ~5 km và ~15 km về phía nam.
    private static final double LAT = 21.0285, LNG = 105.8542;
    private static final double LAT_5KM = 20.9835, LAT_15KM = 20.8935;

    private static JobPost job() {
        return JobPost.builder().subjects("MATH,ENGLISH").gradeLevels("LOWER_SECONDARY")
                .latitude(LAT).longitude(LNG).scheduleSlots("MON_EVENING,WED_EVENING").minYearsExp(2).build();
    }

    private static TalentProfile tutor(double lat) {
        return TalentProfile.builder().subjects("MATH,ENGLISH,PHYSICS").gradeLevels("LOWER_SECONDARY,UPPER_SECONDARY")
                .teachLatitude(lat).teachLongitude(LNG).teachRadiusKm(10)
                .availability("MON_EVENING,WED_EVENING,SAT_MORNING").yearsExp(3).build();
    }

    @Test
    @DisplayName("Gia sư đủ môn, khối, lịch, kinh nghiệm và trong bán kính được 100")
    void perfectMatch() {
        var score = TalentMatchScorer.score(job(), tutor(LAT_5KM));
        assertThat(score.score()).isEqualTo(100);
        assertThat(score.distanceKm()).isBetween(4.5, 5.5);
    }

    @Test
    @DisplayName("Ngoài bán kính nhưng trong gấp đôi được nửa điểm vị trí; thiếu một môn mất nửa điểm môn")
    void partialMatch() {
        TalentProfile t = tutor(LAT_15KM);
        t.setSubjects("MATH");
        var score = TalentMatchScorer.score(job(), t);
        assertThat(score.location()).isEqualTo(50);
        assertThat(score.subject()).isEqualTo(50);
        // (50×35 + 100×15 + 50×25 + 100×15 + 100×10) / 100
        assertThat(score.score()).isEqualTo(70);
    }

    @Test
    @DisplayName("Tiêu chí tin không khai thì bỏ khỏi mẫu số; tiêu chí gia sư không khai thì tính 0")
    void missingCriteria() {
        JobPost j = JobPost.builder().subjects("IELTS").build();
        assertThat(TalentMatchScorer.score(j, TalentProfile.builder().subjects("IELTS").build()).score()).isEqualTo(100);
        assertThat(TalentMatchScorer.score(j, TalentProfile.builder().build()).score()).isZero();
    }

    @Test
    @DisplayName("Lớp online: chỉ cần gia sư nhận dạy online, không xét khoảng cách")
    void onlineClass() {
        JobPost j = JobPost.builder().subjects("IELTS").online(true).latitude(LAT).longitude(LNG).build();
        TalentProfile far = TalentProfile.builder().subjects("IELTS").teachOnline(true)
                .teachLatitude(10.77).teachLongitude(106.70).build();
        assertThat(TalentMatchScorer.score(j, far).location()).isEqualTo(100);
        far.setTeachOnline(false);
        assertThat(TalentMatchScorer.score(j, far).location()).isZero();
    }

    @Test
    @DisplayName("Tin không có dữ liệu lớp gia sư (chỉ có số năm kinh nghiệm) không có điểm")
    void nonTutoringJob() {
        assertThat(TalentMatchScorer.score(JobPost.builder().minYearsExp(2).build(), tutor(LAT))).isNull();
        assertThat(TalentMatchScorer.score(JobPost.builder().build(), tutor(LAT))).isNull();
    }

    @Test
    @DisplayName("Mã môn/khung giờ: chuẩn hoá, bỏ trùng, mã lạ báo lỗi 400; toạ độ làm tròn ~1 km")
    void codes() {
        assertThat(TalentTutoringCodes.subjects(List.of(" math", "MATH", "ielts"))).isEqualTo("MATH,IELTS");
        assertThat(TalentTutoringCodes.subjects(List.of())).isNull();
        assertThatThrownBy(() -> TalentTutoringCodes.subjects(List.of("ASTROLOGY"))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> TalentTutoringCodes.scheduleSlots(List.of("MON_NIGHT"))).isInstanceOf(BusinessException.class);
        assertThat(TalentTutoringCodes.scheduleSlots(List.of("sun_evening"))).isEqualTo("SUN_EVENING");
        assertThat(TalentTutoringCodes.roundCoordinate(21.028511)).isEqualTo(21.03);
        assertThatThrownBy(() -> TalentTutoringCodes.assertCoordinates(21.0, null)).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Môn \"Khác\": giữ chữ gõ, bỏ dấu phẩy và trùng (không phân biệt dấu), quá dài hoặc quá 5 môn báo lỗi")
    void otherSubjects() {
        assertThat(TalentTutoringCodes.subjects(List.of("MATH", "OTHER:  Cờ   vua, quốc tế ", "other:co vua quoc te", "OTHER: ")))
                .isEqualTo("MATH,OTHER:Cờ vua quốc tế");
        assertThatThrownBy(() -> TalentTutoringCodes.subjects(List.of("OTHER:" + "x".repeat(41))))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> TalentTutoringCodes.subjects(List.of("OTHER:a", "OTHER:b", "OTHER:c", "OTHER:d", "OTHER:e", "OTHER:f")))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Môn \"Khác\" của tin và của gia sư khớp nhau dù gõ khác hoa thường hay dấu")
    void otherSubjectsMatch() {
        JobPost j = JobPost.builder().subjects("OTHER:Cờ vua,MATH").build();
        assertThat(TalentMatchScorer.score(j, TalentProfile.builder().subjects("OTHER:co VUA").build()).subject()).isEqualTo(50);
        assertThat(TalentMatchScorer.score(j, TalentProfile.builder().subjects("MATH,OTHER:Cờ Vua").build()).subject()).isEqualTo(100);
    }
}
