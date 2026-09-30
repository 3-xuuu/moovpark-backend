package com.moovpark.moovparkbackend;

import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.SkillDimension;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.SkillDimensionRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/** Canh nền dữ liệu đợt A1 của AI Insights trên PostgreSQL thật. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AiInsightsFoundationSchemaIT {

    @Autowired SkillDimensionRepository skillDimensionRepository;
    @Autowired CourseRepository courseRepository;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;

    @Test
    @DisplayName("A1 seed đúng 8 canonical skill và đủ nhãn i18n chính")
    void globalSkillDimensions_areSeededInStableOrder() {
        List<SkillDimension> dimensions = skillDimensionRepository
                .findByPartnerIdIsNullOrderBySortOrderAscIdAsc();

        assertThat(dimensions).extracting(SkillDimension::getKey).containsExactly(
                "logic", "creativity", "language_communication", "collaboration",
                "focus_self_management", "motor_skills", "digital_technical", "confidence");
        assertThat(dimensions).allSatisfy(dimension -> {
            assertThat(dimension.getNameI18n()).containsKeys("en", "vi", "zh", "th", "id", "ms", "es", "fr");
            assertThat(dimension.getSortOrder()).isPositive();
        });
    }

    @Test
    @DisplayName("Tenant override dùng cùng canonical key nhưng không sửa row hệ thống")
    void tenantOverride_canReuseGlobalKey() {
        int partnerId = insertPartner();
        SkillDimension override = skillDimensionRepository.saveAndFlush(SkillDimension.builder()
                .partnerId(partnerId)
                .key("logic")
                .name("Tư duy giải quyết vấn đề")
                .nameI18n(Map.of("vi", "Tư duy giải quyết vấn đề", "en", "Problem solving"))
                .sortOrder(5)
                .build());

        assertThat(override.getId()).isNotNull();
        assertThat(skillDimensionRepository.findByPartnerIdAndKey(partnerId, "logic"))
                .get().extracting(SkillDimension::getName)
                .isEqualTo("Tư duy giải quyết vấn đề");
        assertThat(skillDimensionRepository.findByPartnerIdIsNullOrderBySortOrderAscIdAsc())
                .filteredOn(dimension -> dimension.getKey().equals("logic"))
                .singleElement().extracting(SkillDimension::getName)
                .isEqualTo("Logical thinking");
    }

    @Test
    @DisplayName("Course metadata AI round-trip qua Hibernate mà không mất kiểu danh sách")
    void courseMetadata_roundTripsThroughJpa() {
        int partnerId = insertPartner();
        int programId = jdbc.queryForObject(
                "INSERT INTO programs (partner_id, name) VALUES (?, 'STEM') RETURNING id",
                Integer.class, partnerId);
        Course saved = courseRepository.saveAndFlush(Course.builder()
                .partnerId(partnerId)
                .programId(programId)
                .title("Robotics 2")
                .minAge(8)
                .maxAge(12)
                .levelOrder(2)
                .prerequisiteCourseIds(List.of(101))
                .nextCourseIds(List.of(303))
                .targetSkills(List.of("logic", "collaboration"))
                .build());

        entityManager.clear();
        Course reloaded = courseRepository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getMinAge()).isEqualTo(8);
        assertThat(reloaded.getMaxAge()).isEqualTo(12);
        assertThat(reloaded.getLevelOrder()).isEqualTo(2);
        assertThat(reloaded.getPrerequisiteCourseIds()).containsExactly(101);
        assertThat(reloaded.getNextCourseIds()).containsExactly(303);
        assertThat(reloaded.getTargetSkills()).containsExactly("logic", "collaboration");
    }

    @Test
    @DisplayName("DB chặn khoảng tuổi khóa học đảo ngược")
    void courseAgeRange_rejectsMinGreaterThanMax() {
        int partnerId = insertPartner();
        int programId = jdbc.queryForObject(
                "INSERT INTO programs (partner_id, name) VALUES (?, 'STEM') RETURNING id",
                Integer.class, partnerId);

        assertThatCode(() -> jdbc.update(
                "INSERT INTO courses (partner_id, program_id, title, min_age, max_age) VALUES (?, ?, 'Invalid', 12, 8)",
                partnerId, programId))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("A3 keeps AI template mappings in a separate review table")
    void skillSuggestions_haveSeparateStagingTableAndReviewConstraint() {
        Integer tableCount = jdbc.queryForObject("""
                SELECT count(*) FROM information_schema.tables
                WHERE table_schema = 'public' AND table_name = 'report_template_skill_suggestions'
                """, Integer.class);
        Integer statusConstraint = jdbc.queryForObject("""
                SELECT count(*) FROM information_schema.table_constraints
                WHERE table_schema = 'public'
                  AND table_name = 'report_template_skill_suggestions'
                  AND constraint_name = 'report_template_skill_suggestions_status_check'
                """, Integer.class);
        assertThat(tableCount).isEqualTo(1);
        assertThat(statusConstraint).isEqualTo(1);
    }

    private int insertPartner() {
        return jdbc.queryForObject(
                "INSERT INTO partners (name, partner_type, is_verified) VALUES ('AI Insights IT', 'PARTNER', false) RETURNING id",
                Integer.class);
    }
}
