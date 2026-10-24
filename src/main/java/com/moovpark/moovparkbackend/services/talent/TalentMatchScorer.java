package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.utils.TalentTutoringCodes;

import java.util.Set;

/**
 * Điểm khớp giữa một tin tuyển gia sư và một hồ sơ gia sư, 0-100, chấm theo luật (chưa dùng AI).
 *
 * <p>Năm tiêu chí và trọng số: môn 35, khối 15, khoảng cách 25, lịch 15, kinh nghiệm 10.
 * Tiêu chí mà <b>tin tuyển</b> không khai thì bỏ khỏi cả tử và mẫu: trung tâm không đòi
 * lịch thì không phạt gia sư vì lịch. Tiêu chí mà <b>gia sư</b> không khai thì tính 0,
 * để hồ sơ đầy đủ được xếp trên.</p>
 *
 * <p>Tin không khai tiêu chí nào (tin không phải gia sư, hoặc tin cũ) thì trả {@code null}:
 * không có gì để so, hiện "0%" sẽ sai.</p>
 */
public final class TalentMatchScorer {

    private static final int SUBJECT_WEIGHT = 35;
    private static final int GRADE_WEIGHT = 15;
    private static final int LOCATION_WEIGHT = 25;
    private static final int SCHEDULE_WEIGHT = 15;
    private static final int EXPERIENCE_WEIGHT = 10;

    /** Gia sư chưa đặt bán kính thì coi như sẵn sàng đi 10 km. */
    private static final int DEFAULT_RADIUS_KM = 10;

    /**
     * Mỗi thành phần là phần trăm đạt của tiêu chí đó (0-100), {@code null} khi tin không khai.
     * {@code distanceKm} là khoảng cách gần đúng từ nơi dạy tới khu vực gia sư, null khi thiếu toạ độ.
     */
    public record MatchScore(int score, Integer subject, Integer gradeLevel, Integer location,
                             Integer schedule, Integer experience, Double distanceKm) {}

    private TalentMatchScorer() {}

    public static MatchScore score(JobPost job, TalentProfile tutor) {
        Integer subject = overlap(job.getSubjects(), tutor.getSubjects());
        Integer grade = overlap(job.getGradeLevels(), tutor.getGradeLevels());
        Integer schedule = overlap(job.getScheduleSlots(), tutor.getAvailability());
        Integer experience = experience(job.getMinYearsExp(), tutor.getYearsExp());
        Double distanceKm = distanceKm(job, tutor);
        Integer location = location(job, tutor, distanceKm);

        int earned = 0;
        int possible = 0;
        if (subject != null) { earned += subject * SUBJECT_WEIGHT; possible += SUBJECT_WEIGHT; }
        if (grade != null) { earned += grade * GRADE_WEIGHT; possible += GRADE_WEIGHT; }
        if (location != null) { earned += location * LOCATION_WEIGHT; possible += LOCATION_WEIGHT; }
        if (schedule != null) { earned += schedule * SCHEDULE_WEIGHT; possible += SCHEDULE_WEIGHT; }
        if (experience != null) { earned += experience * EXPERIENCE_WEIGHT; possible += EXPERIENCE_WEIGHT; }
        // Chỉ có kinh nghiệm thì chưa phải tin gia sư: tin nào cũng có thể khai số năm.
        if (possible == 0 || possible == EXPERIENCE_WEIGHT) return null;

        int total = Math.round((float) earned / possible);
        Double roundedKm = distanceKm == null ? null : Math.round(distanceKm * 10) / 10.0;
        return new MatchScore(total, subject, grade, location, schedule, experience, roundedKm);
    }

    /** Phần trăm mã của tin mà gia sư có. Môn tự nhập so không phân biệt hoa thường và dấu. */
    private static Integer overlap(String required, String offered) {
        Set<String> need = TalentTutoringCodes.splitToSet(required);
        if (need.isEmpty()) return null;
        Set<String> have = new java.util.HashSet<>();
        TalentTutoringCodes.splitToSet(offered).forEach(c -> have.add(TalentTutoringCodes.matchKey(c)));
        long hit = need.stream().filter(c -> have.contains(TalentTutoringCodes.matchKey(c))).count();
        return (int) Math.round(100.0 * hit / need.size());
    }

    private static Integer experience(Integer minYears, Integer tutorYears) {
        if (minYears == null || minYears <= 0) return null;
        int years = tutorYears == null ? 0 : tutorYears;
        return (int) Math.round(100.0 * Math.min(years, minYears) / minYears);
    }

    private static Double distanceKm(JobPost job, TalentProfile tutor) {
        if (job.getLatitude() == null || tutor.getTeachLatitude() == null) return null;
        return TalentTutoringCodes.distanceKm(job.getLatitude(), job.getLongitude(),
                tutor.getTeachLatitude(), tutor.getTeachLongitude());
    }

    /**
     * Lớp online: gia sư nhận dạy online là đạt. Lớp tại chỗ: trong bán kính gia sư là đạt,
     * tới gấp đôi bán kính được một nửa (còn thương lượng được), xa hơn là 0.
     * Tin không có toạ độ và không online thì bỏ tiêu chí này.
     */
    private static Integer location(JobPost job, TalentProfile tutor, Double distanceKm) {
        if (job.isOnline()) return tutor.isTeachOnline() ? 100 : 0;
        if (job.getLatitude() == null) return null;
        if (distanceKm == null) return 0;
        int radius = tutor.getTeachRadiusKm() == null ? DEFAULT_RADIUS_KM : tutor.getTeachRadiusKm();
        if (distanceKm <= radius) return 100;
        if (distanceKm <= 2.0 * radius) return 50;
        return 0;
    }
}
