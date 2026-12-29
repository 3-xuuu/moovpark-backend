package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Repository
public interface ClassScheduleRepository extends JpaRepository<ClassSchedule, Integer> {

    boolean existsByClassIdAndTeacherId(Integer classId, Integer teacherId);

    /** Giáo viên có dạy (kể cả dạy thay) ít nhất một buổi của một trong các lớp — guard đánh giá giáo viên. */
    boolean existsByTeacherIdAndClassIdIn(Integer teacherId, java.util.Collection<Integer> classIds);

    /**
     * ROLE-AUDIT P1-11 (22/09/2026, sửa lại cùng ngày): khoá GV không còn CHẶN theo
     * danh sách này (mâu thuẫn P1-4 — cắt quyền truy cập không được phụ thuộc dữ
     * liệu vận hành) — chỉ dùng để TRẢ VỀ cho quản lý biết cần xếp người thay.
     * {@code status} lọc SCHEDULED (buổi đã huỷ/hoàn thành không tính là "còn treo").
     */
    List<ClassSchedule> findByTeacherIdAndDateGreaterThanEqualAndStatus(
            Integer teacherId, LocalDate date, ScheduleStatus status);

    @Query(value = """
            SELECT CASE WHEN COUNT(*) > 0 THEN 1 ELSE 0 END
            FROM class_schedules
            WHERE date = :date
              AND status = :status
              AND CAST(:startTime AS time) < end_time
              AND CAST(:endTime AS time) > start_time
              AND (teacher_id = :teacherId OR class_id = :classId)
            """, nativeQuery = true)
    int existsConflictCount(
            @Param("teacherId") Integer teacherId,
            @Param("classId") Integer classId,
            @Param("date") LocalDate date,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("status") String status
    );

    /**
     * Mọi buổi có thể đụng một khung lặp lại trong [from, to] — cùng điều kiện lọc với
     * {@link #existsConflictCount} trừ phần so giờ (làm ở Java). Cho tạo lịch theo tuần: 1 câu mỗi
     * khung thay vì 1 câu mỗi buổi sinh ra (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.11).
     * {@code teacherId}/{@code classId} null không khớp gì (như {@code = NULL} trong SQL cũ).
     */
    @Query("""
            SELECT s FROM ClassSchedule s
            WHERE s.date BETWEEN :from AND :to
              AND s.status = :status
              AND (s.teacherId = :teacherId OR s.classId = :classId)
            """)
    List<ClassSchedule> findConflictCandidates(@Param("teacherId") Integer teacherId,
                                               @Param("classId") Integer classId,
                                               @Param("from") LocalDate from,
                                               @Param("to") LocalDate to,
                                               @Param("status") ScheduleStatus status);

    /**
     * TC-B-03: số buổi của LỚP KHÁC trùng giờ với khung đang xếp mà có học viên đang học ở cả hai lớp. Một học viên không
     * thể ngồi hai lớp cùng lúc. {@code excludeId} = id buổi đang sửa (dùng 0 khi tạo mới, không buổi nào có id 0).
     */
    @Query("""
            SELECT COUNT(cs) FROM ClassSchedule cs
            WHERE cs.date = :date AND cs.status = :status
              AND cs.classId <> :classId AND cs.id <> :excludeId
              AND cs.startTime < :endTime AND cs.endTime > :startTime
              AND cs.classId IN (
                  SELECT sc2.classId FROM StudentClass sc2
                  WHERE sc2.isWithdrawn = false AND sc2.studentId IN (
                      SELECT sc.studentId FROM StudentClass sc
                      WHERE sc.classId = :classId AND sc.isWithdrawn = false))
            """)
    long countStudentOverlap(@Param("classId") Integer classId, @Param("date") LocalDate date,
                             @Param("startTime") LocalTime startTime, @Param("endTime") LocalTime endTime,
                             @Param("excludeId") Integer excludeId, @Param("status") ScheduleStatus status);

    default boolean existsStudentConflict(Integer classId, LocalDate date, LocalTime startTime, LocalTime endTime,
                                          Integer excludeId) {
        if (classId == null || date == null || startTime == null || endTime == null) return false;
        return countStudentOverlap(classId, date, startTime, endTime, excludeId == null ? 0 : excludeId,
                ScheduleStatus.SCHEDULED) > 0;
    }

    /**
     * TC-B-03: số buổi SCHEDULED dùng cùng phòng (không phân biệt hoa thường) và trùng giờ. Chỉ tính lớp cùng trung tâm
     * (gốc + chi nhánh) với {@code classId}: tên phòng trùng nhau giữa các trung tâm không liên quan.
     */
    @Query("""
            SELECT COUNT(cs) FROM ClassSchedule cs
            WHERE cs.date = :date AND cs.status = :status AND cs.room IS NOT NULL
              AND LOWER(cs.room) = LOWER(:room) AND cs.id <> :excludeId
              AND cs.startTime < :endTime AND cs.endTime > :startTime
              AND cs.classId IN (
                  SELECT c.id FROM ClassEntity c, Partner p, ClassEntity mine, Partner mp
                  WHERE p.id = c.partnerId AND mine.id = :classId AND mp.id = mine.partnerId
                    AND COALESCE(p.parentId, p.id) = COALESCE(mp.parentId, mp.id))
            """)
    long countRoomOverlap(@Param("classId") Integer classId,
                          @Param("room") String room, @Param("date") LocalDate date,
                          @Param("startTime") LocalTime startTime, @Param("endTime") LocalTime endTime,
                          @Param("excludeId") Integer excludeId, @Param("status") ScheduleStatus status);

    default boolean existsRoomConflict(Integer classId, String room, LocalDate date,
                                       LocalTime startTime, LocalTime endTime, Integer excludeId) {
        if (classId == null || room == null || room.isBlank() || date == null || startTime == null || endTime == null) {
            return false;
        }
        return countRoomOverlap(classId, room, date, startTime, endTime, excludeId == null ? 0 : excludeId,
                ScheduleStatus.SCHEDULED) > 0;
    }

    default boolean existsConflict(Integer teacherId, Integer classId, LocalDate date, 
                                  LocalTime startTime, LocalTime endTime, ScheduleStatus status) {
        return existsConflictCount(teacherId, classId, date, startTime, endTime, status.name()) > 0;
    }

    @Query(value = """
            SELECT CASE WHEN COUNT(*) > 0 THEN 1 ELSE 0 END
            FROM class_schedules
            WHERE id != :excludeId
              AND date = :date
              AND status = :status
              AND CAST(:startTime AS time) < end_time
              AND CAST(:endTime AS time) > start_time
              AND (teacher_id = :teacherId OR class_id = :classId)
            """, nativeQuery = true)
    int existsConflictCountExclude(
            @Param("excludeId") Integer excludeId,
            @Param("teacherId") Integer teacherId,
            @Param("classId") Integer classId,
            @Param("date") LocalDate date,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("status") String status
    );

    default boolean existsConflictExclude(Integer excludeId, Integer teacherId, Integer classId, LocalDate date, 
                                  LocalTime startTime, LocalTime endTime, ScheduleStatus status) {
        return existsConflictCountExclude(excludeId, teacherId, classId, date, startTime, endTime, status.name()) > 0;
    }

        List<ClassSchedule> findByPartnerIdOrderByDateAsc(Integer partnerId);

        List<ClassSchedule> findByTeacherIdAndDate(Integer teacherId, LocalDate date);

        List<ClassSchedule> findByClassIdAndDate(Integer classId, LocalDate date);

        List<ClassSchedule> findByClassId(Integer classId);

    /** Số buổi chưa huỷ của một lớp, mọi ngày — để tạo lịch tới khi đủ số buổi đã bán (A6-05). */
    @Query("""
            SELECT COUNT(s) FROM ClassSchedule s
            WHERE s.classId = :classId
              AND (s.status IS NULL OR s.status <> com.moovpark.moovparkbackend.models.enums.ScheduleStatus.CANCELLED)
            """)
    long countActiveByClassId(@Param("classId") Integer classId);

    /** Số buổi chưa diễn ra (từ ngày {@code from}, trừ buổi đã huỷ) của một lớp — nền cho học phí theo buổi còn lại (A2-02). */
    @Query("""
            SELECT COUNT(s) FROM ClassSchedule s
            WHERE s.classId = :classId AND s.date >= :from
              AND (s.status IS NULL OR s.status <> com.moovpark.moovparkbackend.models.enums.ScheduleStatus.CANCELLED)
            """)
    long countUpcoming(@Param("classId") Integer classId, @Param("from") LocalDate from);

        List<ClassSchedule> findByTeacherIdAndDateBetween(Integer teacherId, LocalDate fromDate, LocalDate toDate);

    /**
     * Đếm số buổi được phân công theo giáo viên cho CẢ danh sách — 1 query.
     *
     * <p>WHY: {@code getTeacherMonthlyStats} cũ gọi
     * {@code findByTeacherIdAndDateBetween} HAI LẦN cho mỗi giáo viên (một lần
     * lấy {@code .size()}, một lần lặp check-in) rồi vẫn kéo cả entity về.</p>
     */
    @Query("""
            SELECT s.teacherId AS teacherId, COUNT(s) AS total
            FROM ClassSchedule s
            WHERE s.teacherId IN :teacherIds
              AND s.date >= :from
              AND s.date <= :to
            GROUP BY s.teacherId
            """)
    List<TeacherScheduleCount> countByTeacherIdsInRange(
            @Param("teacherIds") List<Integer> teacherIds,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    /**
     * Số buổi GV dạy trong khoảng (bỏ CANCELLED) ở lớp của các node {@code partnerIds} — nguồn
     * tính lương theo buổi. P4.10: mỗi đơn vị trả lương chỉ đếm buổi ở lớp của mình.
     */
    @Query("""
            SELECT COUNT(s) FROM ClassSchedule s
            WHERE s.teacherId = :teacherId
              AND s.date >= :from AND s.date <= :to
              AND (s.status IS NULL OR s.status <> com.moovpark.moovparkbackend.models.enums.ScheduleStatus.CANCELLED)
              AND s.classId IN (SELECT c.id FROM ClassEntity c WHERE c.partnerId IN :partnerIds)
            """)
    long countTaughtSessions(@Param("teacherId") Integer teacherId,
                             @Param("partnerIds") java.util.Collection<Integer> partnerIds,
                             @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** {@link #countTaughtSessions} gộp theo giáo viên: [teacherId, count]; GV không có buổi thì không có dòng. */
    @Query("""
            SELECT s.teacherId, COUNT(s) FROM ClassSchedule s
            WHERE s.teacherId IN :teacherIds
              AND s.date >= :from AND s.date <= :to
              AND (s.status IS NULL OR s.status <> com.moovpark.moovparkbackend.models.enums.ScheduleStatus.CANCELLED)
              AND s.classId IN (SELECT c.id FROM ClassEntity c WHERE c.partnerId IN :partnerIds)
            GROUP BY s.teacherId
            """)
    List<Object[]> countTaughtSessionsGroupedByTeacher(@Param("teacherIds") java.util.Collection<Integer> teacherIds,
                                                       @Param("partnerIds") java.util.Collection<Integer> partnerIds,
                                                       @Param("from") LocalDate from, @Param("to") LocalDate to);

    interface TeacherScheduleCount {
        Integer getTeacherId();
        long getTotal();
    }

    interface StudentClassEnd {
        Integer getStudentId();
        Integer getClassId();
        LocalDate getEndDate();
    }

    @Query("""
            SELECT sc.studentId AS studentId, sc.classId AS classId, MAX(cs.date) AS endDate
            FROM StudentClass sc
            JOIN ClassEntity c ON c.id = sc.classId
            JOIN ClassSchedule cs ON cs.classId = sc.classId
            WHERE sc.studentId IN :studentIds
              AND sc.isWithdrawn = false
              AND c.partnerId IN :partnerIds
              AND (cs.status IS NULL OR cs.status <> com.moovpark.moovparkbackend.models.enums.ScheduleStatus.CANCELLED)
            GROUP BY sc.studentId, sc.classId
            """)
    List<StudentClassEnd> findChurnRiskClassEnds(
            @Param("studentIds") List<Integer> studentIds,
            @Param("partnerIds") List<Integer> partnerIds);

        // ──────────────────── Notification audience scope ────────────────────
        // WHY: notification target theo CLASS. GV co the day buoi o lop ma minh
        // khong phai homeroom (ClassEntity.teacherId) → bo sung classId tu lich
        // day de scope teacher day du.

        /** classId ma 1 GV co buoi day — bo sung lop homeroom cho scope teacher. */
        @Query("""
                        SELECT DISTINCT cs.classId FROM ClassSchedule cs
                        WHERE cs.teacherId = :teacherId AND cs.classId IS NOT NULL
                        """)
        List<Integer> findDistinctClassIdsByTeacherId(@Param("teacherId") Integer teacherId);

        /** id cac buoi ma 1 GV day — scope review SESSION cua GV. */
        @Query("SELECT cs.id FROM ClassSchedule cs WHERE cs.teacherId = :teacherId")
        List<Integer> findIdsByTeacherId(@Param("teacherId") Integer teacherId);

        /**
         * <b>WHY DISTINCT + chỉ 1 collection FETCH (scheduleLessons):</b>
         * Hibernate cấm multi-bag fetch ({@code MultipleBagFetchException}).
         * Trong các association cần dùng ở mapToDto, scheduleLessons có
         * cardinality cao nhất (~3 lessons/schedule × N schedules) nên ưu
         * tiên FETCH bag này. {@code studentClasses} của ClassEntity vẫn
         * lazy — Hibernate batch_size sẽ giảm chi phí.
         *
         * <p><b>WHY {@code course}, {@code lesson} FETCH:</b> Cả 2 đều ToOne,
         * không gây bag conflict; mapToDto luôn touch {@code lesson.getId()}
         * và {@code course.getTitle()} → fetch sớm tránh N+1.</p>
         */
        @Query("""
                        SELECT DISTINCT s FROM ClassSchedule s
                        LEFT JOIN FETCH s.classEntity
                        LEFT JOIN FETCH s.teacher
                        LEFT JOIN FETCH s.partner
                        LEFT JOIN FETCH s.course
                        LEFT JOIN FETCH s.scheduleLessons sl
                        LEFT JOIN FETCH sl.lesson
                        WHERE (s.partnerId = :partnerId OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
                          AND s.date BETWEEN :fromDate AND :toDate
                        ORDER BY s.date ASC, s.startTime ASC
                        """)
        List<ClassSchedule> findByPartnerIdAndDateBetween(
                        @Param("partnerId") Integer partnerId,
                        @Param("fromDate") LocalDate fromDate,
                        @Param("toDate") LocalDate toDate);

        @Query("""
                        SELECT DISTINCT s FROM ClassSchedule s
                        LEFT JOIN FETCH s.classEntity
                        LEFT JOIN FETCH s.teacher
                        LEFT JOIN FETCH s.partner
                        LEFT JOIN FETCH s.course
                        LEFT JOIN FETCH s.scheduleLessons sl
                        LEFT JOIN FETCH sl.lesson
                        WHERE s.partnerId IN :partnerIds
                          AND s.date BETWEEN :fromDate AND :toDate
                        ORDER BY s.date ASC, s.startTime ASC
                        """)
        List<ClassSchedule> findByPartnerIdInAndDateBetween(
                        @Param("partnerIds") List<Integer> partnerIds,
                        @Param("fromDate") LocalDate fromDate,
                        @Param("toDate") LocalDate toDate);

        /**
         * Buổi học bù có thể đặt: cùng khoá, lớp chưa đóng và khác lớp gốc, buổi chưa bị huỷ, trong khoảng ngày. Lọc giờ và
         * sĩ số ở service.
         */
        @Query("""
                        SELECT s FROM ClassSchedule s JOIN FETCH s.classEntity c
                        WHERE c.courseId = :courseId AND c.id <> :excludeClassId AND c.closedAt IS NULL
                          AND s.date BETWEEN :fromDate AND :toDate
                          AND (s.status IS NULL OR s.status = com.moovpark.moovparkbackend.models.enums.ScheduleStatus.SCHEDULED)
                        ORDER BY s.date ASC, s.startTime ASC
                        """)
        List<ClassSchedule> findMakeupCandidates(@Param("courseId") Integer courseId,
                        @Param("excludeClassId") Integer excludeClassId,
                        @Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate);

        /**
         * Buổi còn nhận học thử trong khoảng ngày: lớp bật học thử, chưa đóng, buổi chưa bị huỷ, thuộc cây tenant của
         * {@code rootId} (chi nhánh: chỉ node mình). Lọc giờ và sĩ số ở service.
         */
        @Query("""
                        SELECT s FROM ClassSchedule s JOIN FETCH s.classEntity c
                        WHERE c.allowTrial = true AND c.closedAt IS NULL
                          AND (c.partnerId = :rootId OR c.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :rootId))
                          AND (:branchId IS NULL OR c.partnerId = :branchId)
                          AND (:courseId IS NULL OR c.courseId = :courseId)
                          AND s.date BETWEEN :fromDate AND :toDate
                          AND (s.status IS NULL OR s.status = com.moovpark.moovparkbackend.models.enums.ScheduleStatus.SCHEDULED)
                        ORDER BY s.date ASC, s.startTime ASC
                        """)
        List<ClassSchedule> findTrialCandidates(@Param("rootId") Integer rootId, @Param("branchId") Integer branchId,
                        @Param("courseId") Integer courseId,
                        @Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate);

        @EntityGraph(attributePaths = { "lessons" })
        List<ClassSchedule> findWithLessonsByClassId(Integer classId);

        @Query("SELECT cs FROM ClassSchedule cs " +
                        "JOIN FETCH cs.classEntity " +
                        "JOIN FETCH cs.teacher " +
                        "LEFT JOIN FETCH cs.partner " +
                        "LEFT JOIN FETCH cs.scheduleLessons " +
                        "WHERE cs.teacherId = :teacherId AND cs.partnerId = :partnerId " +
                        "AND cs.date >= :startOfWeek AND cs.date <= :endOfWeek")
        List<ClassSchedule> findByTeacherAndPartnerAndDateRange(
                        @Param("teacherId") Integer teacherId, @Param("partnerId") Integer partnerId,
                        @Param("startOfWeek") LocalDate startOfWeek, @Param("endOfWeek") LocalDate endOfWeek);

        /**
         * [APP-Teacher] Lấy schedule của 1 teacher trong nhiều zone cùng lúc.
         *
         * <p>WHY tách method mới khác với {@link #findByTeacherAndPartnerAndDateRange}:
         * Sau refactor V20260514, teacher.rootTenantId = Complex (root), schedule
         * vẫn lưu ở cs.partnerId = zone leaf. Service caller phải resolve
         * rootTenantId → list zone ids (qua teacher_zone_assignments ACTIVE) rồi
         * mới truyền vào đây. Không gộp 2 method để giữ rõ ý nghĩa từng query
         * (Single Responsibility).</p>
         *
         * <p>WHY {@code DISTINCT}: phòng trùng khi LEFT JOIN FETCH với collection
         * scheduleLessons (1 schedule × N lessons → cartesian product).</p>
         */
        @Query("""
                        SELECT DISTINCT s FROM ClassSchedule s
                        LEFT JOIN FETCH s.classEntity
                        LEFT JOIN FETCH s.teacher
                        LEFT JOIN FETCH s.partner
                        LEFT JOIN FETCH s.course
                        LEFT JOIN FETCH s.scheduleLessons sl
                        LEFT JOIN FETCH sl.lesson
                        WHERE s.teacherId = :teacherId
                          AND s.partnerId IN :partnerIds
                          AND s.date BETWEEN :fromDate AND :toDate
                        ORDER BY s.date ASC, s.startTime ASC
                        """)
        List<ClassSchedule> findByTeacherIdAndPartnerIdInAndDateRange(
                        @Param("teacherId") Integer teacherId,
                        @Param("partnerIds") List<Integer> partnerIds,
                        @Param("fromDate") LocalDate fromDate,
                        @Param("toDate") LocalDate toDate);

        @Query("""
                        SELECT DISTINCT cs FROM ClassSchedule cs
                        LEFT JOIN FETCH cs.course
                        LEFT JOIN FETCH cs.classEntity
                        LEFT JOIN FETCH cs.partner
                        WHERE cs.classId IN (SELECT sc.classId FROM StudentClass sc WHERE sc.studentId = :studentId)
                          AND (cs.partnerId = :rootTenantId OR cs.partner.parentId = :rootTenantId)
                          AND cs.courseId IS NOT NULL
                        ORDER BY cs.date ASC
                        """)
        List<ClassSchedule> findGrowthCoursesForStudentInRoot(
                        @Param("studentId") Integer studentId,
                        @Param("rootTenantId") Integer rootTenantId);

        @Query("""
                        SELECT DISTINCT cs FROM ClassSchedule cs
                        LEFT JOIN FETCH cs.course
                        LEFT JOIN FETCH cs.classEntity
                        WHERE cs.classId IN (SELECT sc.classId FROM StudentClass sc WHERE sc.studentId = :studentId)
                          AND cs.partnerId = :branchId
                          AND cs.courseId IS NOT NULL
                        ORDER BY cs.date ASC
                        """)
        List<ClassSchedule> findGrowthCoursesForStudentInBranch(
                        @Param("studentId") Integer studentId,
                        @Param("branchId") Integer branchId);

        @Query("""
                        SELECT DISTINCT cs FROM ClassSchedule cs
                        LEFT JOIN FETCH cs.course
                        LEFT JOIN FETCH cs.classEntity
                        LEFT JOIN FETCH cs.partner
                        WHERE (cs.partnerId = :rootTenantId OR cs.partner.parentId = :rootTenantId)
                          AND cs.courseId IS NOT NULL
                          AND cs.classEntity.closedAt IS NULL
                          AND (cs.status IS NULL OR cs.status <> com.moovpark.moovparkbackend.models.enums.ScheduleStatus.CANCELLED)
                        """)
        List<ClassSchedule> findOpenGrowthCourseOfferingsInRoot(
                        @Param("rootTenantId") Integer rootTenantId);

        @Query("""
                        SELECT DISTINCT cs FROM ClassSchedule cs
                        LEFT JOIN FETCH cs.course
                        LEFT JOIN FETCH cs.classEntity
                        WHERE cs.partnerId = :branchId
                          AND cs.courseId IS NOT NULL
                          AND cs.classEntity.closedAt IS NULL
                          AND (cs.status IS NULL OR cs.status <> com.moovpark.moovparkbackend.models.enums.ScheduleStatus.CANCELLED)
                        """)
        List<ClassSchedule> findOpenGrowthCourseOfferingsInBranch(
                        @Param("branchId") Integer branchId);

        /**
         * [APP] Lấy schedule của tất cả các class mà Parent (qua bảng trung gian
         * parent_classes) đang theo học, trong khoảng date range.
         *
         * <p>WHY subquery vào ParentClass:
         * Parent ↔ Class là M:N qua {@code parent_classes}. Lấy schedule phải
         * đi qua junction table này. Dùng {@code IN} subquery thay vì JOIN
         * để tránh trả về duplicate ClassSchedule khi Parent có nhiều record
         * trong parent_classes cùng class.</p>
         *
         * <p>WHY {@code JOIN FETCH}: Tránh N+1 query khi serialize ra DTO
         * (class name, teacher name, schedule lessons đều được touch).</p>
         */
        /**
         * WHY {@code cs.partnerId = :partnerId OR cs.partner.parentId = :partnerId}
         * (V20260516 — root tenant model):
         *   Mobile app_family gio gui partnerId = parent.rootTenantId
         *   (Complex/Center). Schedule entity van anchor o zone leaf
         *   (cs.partnerId = zone.id). Filter strict cs.partnerId = rootTenantId
         *   se khong match bat ki schedule nao. Relax OR partner.parentId =
         *   rootTenantId de cover ca 2 cap:
         *     - schedule cua zone leaf (partner.parentId = rootTenantId).
         *     - schedule cua root truc tiep (partnerId = rootTenantId), neu co.
         *   Cung pattern voi CourseRepository.findByPartnerId va
         *   ClassRepository.findByPartnerId.
         */
        @Query("""
                        SELECT cs FROM ClassSchedule cs
                        JOIN FETCH cs.classEntity
                        JOIN FETCH cs.teacher
                        LEFT JOIN FETCH cs.partner
                        LEFT JOIN FETCH cs.scheduleLessons
                        WHERE (cs.partnerId = :partnerId OR cs.partner.parentId = :partnerId)
                          AND cs.date BETWEEN :fromDate AND :toDate
                          AND cs.classId IN (
                              SELECT sc.classId FROM StudentClass sc
                              JOIN Student s ON sc.studentId = s.id
                              WHERE s.parentId = :parentId AND sc.isWithdrawn = false
                          )
                        ORDER BY cs.date ASC, cs.startTime ASC
                        """)
        List<ClassSchedule> findByParentAndPartnerAndDateRange(
                        @Param("parentId") Integer parentId,
                        @Param("partnerId") Integer partnerId,
                        @Param("fromDate") LocalDate fromDate,
                        @Param("toDate") LocalDate toDate);

        /**
         * Như {@link #findByParentAndPartnerAndDateRange} nhưng theo DANH SÁCH học viên được phép xem — gồm cả con của
         * người khác mà phụ huynh là người giám hộ phụ (TC-C-02).
         */
        @Query("""
                        SELECT cs FROM ClassSchedule cs
                        JOIN FETCH cs.classEntity
                        JOIN FETCH cs.teacher
                        LEFT JOIN FETCH cs.partner
                        LEFT JOIN FETCH cs.scheduleLessons
                        WHERE (cs.partnerId = :partnerId OR cs.partner.parentId = :partnerId)
                          AND cs.date BETWEEN :fromDate AND :toDate
                          AND cs.classId IN (
                              SELECT sc.classId FROM StudentClass sc
                              WHERE sc.studentId IN :studentIds AND sc.isWithdrawn = false
                          )
                        ORDER BY cs.date ASC, cs.startTime ASC
                        """)
        List<ClassSchedule> findByStudentIdsAndPartnerAndDateRange(
                        @Param("studentIds") java.util.Collection<Integer> studentIds,
                        @Param("partnerId") Integer partnerId,
                        @Param("fromDate") LocalDate fromDate,
                        @Param("toDate") LocalDate toDate);

}
