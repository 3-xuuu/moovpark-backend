package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Attendance;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * Query tổng hợp cho báo cáo điểm danh.
 *
 * <p>WHY tách khỏi {@link AttendanceRepository}: repo kia phục vụ luồng ghi/đọc
 * theo buổi của app; đây toàn là aggregate chỉ đọc cho web. Trộn vào một chỗ thì
 * không còn nhìn ra cái nào an toàn để đổi.</p>
 *
 * <h3>Vì sao dùng native SQL</h3>
 * <p>Xương sống của mọi báo cáo dưới đây là phép nhân
 * {@code class_schedules × student_classes} — sinh ra tập <b>slot</b> (buổi × học
 * sinh theo học), rồi LEFT JOIN sang {@code attendances}. LEFT JOIN là bắt buộc:
 * slot KHÔNG có bản ghi nào chính là "chưa điểm danh", và đó là con số mà mô hình
 * cũ không hề đếm được. JPQL không diễn đạt được phép nối này vì
 * {@code student_classes} không có quan hệ trực tiếp tới {@code class_schedules}.</p>
 *
 * <p>{@code COUNT(*) FILTER (WHERE ...)} là cú pháp PostgreSQL — dự án chỉ chạy
 * PostgreSQL nên chấp nhận đánh đổi này để gom mọi con số vào MỘT lần quét bảng.</p>
 *
 * <p><b>Buổi CANCELLED bị loại ở mọi query.</b> Tính buổi đã huỷ vào mẫu số sẽ làm
 * tỉ lệ chuyên cần của lớp hay bị huỷ trông tệ đi một cách oan.</p>
 */
public interface AttendanceReportRepository extends Repository<Attendance, Integer> {

        // ══════════════════════════════════════════════════════════════
        //                      Projections
        // ══════════════════════════════════════════════════════════════

        /** Các con số slot dùng chung cho summary / theo lớp / theo ngày / theo học sinh. */
        interface SlotBreakdown {
                long getTotalSlots();
                long getPresent();
                long getAbsent();
                long getLate();
                long getLeaveApproved();
                long getLeaveRequested();
                long getNotRecorded();
        }

        interface StudentSlotBreakdown extends SlotBreakdown {
                Integer getStudentId();
        }

        interface ClassSlotBreakdown extends SlotBreakdown {
                Integer getClassId();
                String getClassName();
                Integer getPartnerId();
                String getPartnerName();
                long getTotalSessions();
        }

        interface DailySlotBreakdown extends SlotBreakdown {
                LocalDate getDay();
                long getTotalSessions();
        }

        /** Đếm buổi học: tổng, số buổi có điểm danh, số buổi giáo viên đã check-in. */
        interface SessionCounts {
                long getTotalSessions();
                long getSessionsRecorded();
                long getSessionsCheckedIn();
        }

        /** Thống kê buổi theo giáo viên. */
        interface TeacherSessionStats {
                Integer getTeacherId();
                long getScheduledSessions();
                long getCheckedInSessions();
                long getSessionsFullyRecorded();
        }

        /** Một bản ghi điểm danh gọn, để tính chuỗi vắng liên tiếp trong Java. */
        interface StudentStatusOnDate {
                Integer getStudentId();
                LocalDate getSessionDate();
                String getStatus();
        }

        // ══════════════════════════════════════════════════════════════
        //                      Queries
        // ══════════════════════════════════════════════════════════════

        /**
         * Đếm buổi học cho pool + khoảng ngày (+ lọc lớp tuỳ chọn).
         *
         * <p>WHY {@code :classId IS NULL OR} chạy được ở đây dù pattern này vỡ trên
         * JPQL: đây là native SQL và bind param được CAST tường minh
         * ({@code CAST(:classId AS integer)}), nên PostgreSQL suy được kiểu.</p>
         */
        @Query(value = """
                        SELECT
                          COUNT(*)                                            AS "totalSessions",
                          COUNT(*) FILTER (WHERE r.recorded > 0)              AS "sessionsRecorded",
                          COUNT(*) FILTER (WHERE c.checked > 0)               AS "sessionsCheckedIn"
                        FROM class_schedules s
                        LEFT JOIN LATERAL (
                          SELECT COUNT(*) AS recorded FROM attendances a WHERE a.class_schedule_id = s.id
                        ) r ON TRUE
                        LEFT JOIN LATERAL (
                          SELECT COUNT(*) AS checked FROM check_ins ci WHERE ci.schedule_id = s.id
                        ) c ON TRUE
                        WHERE s.partner_id IN (:poolIds)
                          AND s.date BETWEEN :fromDate AND :toDate
                          AND (s.status IS NULL OR s.status <> 'CANCELLED')
                          AND (CAST(:classId AS integer) IS NULL OR s.class_id = CAST(:classId AS integer))
                        """, nativeQuery = true)
        SessionCounts countSessions(
                        @Param("poolIds") List<Integer> poolIds,
                        @Param("fromDate") LocalDate fromDate,
                        @Param("toDate") LocalDate toDate,
                        @Param("classId") Integer classId);

        /**
         * Bảng phân rã slot tổng thể.
         *
         * <p>{@code sc.is_withdrawn = false}: học sinh đã rút khỏi lớp không còn nghĩa
         * vụ đi học, đếm họ vào mẫu số sẽ làm tỉ lệ của lớp tụt oan.</p>
         */
        @Query(value = """
                        SELECT
                          COUNT(*)                                                       AS "totalSlots",
                          COUNT(*) FILTER (WHERE a.status = 'PRESENT')                   AS "present",
                          COUNT(*) FILTER (WHERE a.status = 'ABSENT')                    AS "absent",
                          COUNT(*) FILTER (WHERE a.status = 'LATE')                      AS "late",
                          COUNT(*) FILTER (WHERE a.status = 'LEAVE_APPROVED')            AS "leaveApproved",
                          COUNT(*) FILTER (WHERE a.status = 'LEAVE_REQUESTED')           AS "leaveRequested",
                          COUNT(*) FILTER (WHERE a.id IS NULL)                           AS "notRecorded"
                        FROM class_schedules s
                        JOIN student_classes sc ON sc.class_id = s.class_id AND sc.is_withdrawn = false
                        LEFT JOIN attendances a ON a.class_schedule_id = s.id AND a.student_id = sc.student_id
                        WHERE s.partner_id IN (:poolIds)
                          AND s.date BETWEEN :fromDate AND :toDate
                          AND (s.status IS NULL OR s.status <> 'CANCELLED')
                          AND (CAST(:classId AS integer) IS NULL OR s.class_id = CAST(:classId AS integer))
                        """, nativeQuery = true)
        SlotBreakdown slotSummary(
                        @Param("poolIds") List<Integer> poolIds,
                        @Param("fromDate") LocalDate fromDate,
                        @Param("toDate") LocalDate toDate,
                        @Param("classId") Integer classId);

        /** Phân rã slot theo học sinh. */
        @Query(value = """
                        SELECT
                          sc.student_id                                                  AS "studentId",
                          COUNT(*)                                                       AS "totalSlots",
                          COUNT(*) FILTER (WHERE a.status = 'PRESENT')                   AS "present",
                          COUNT(*) FILTER (WHERE a.status = 'ABSENT')                    AS "absent",
                          COUNT(*) FILTER (WHERE a.status = 'LATE')                      AS "late",
                          COUNT(*) FILTER (WHERE a.status = 'LEAVE_APPROVED')            AS "leaveApproved",
                          COUNT(*) FILTER (WHERE a.status = 'LEAVE_REQUESTED')           AS "leaveRequested",
                          COUNT(*) FILTER (WHERE a.id IS NULL)                           AS "notRecorded"
                        FROM class_schedules s
                        JOIN student_classes sc ON sc.class_id = s.class_id AND sc.is_withdrawn = false
                        LEFT JOIN attendances a ON a.class_schedule_id = s.id AND a.student_id = sc.student_id
                        WHERE s.partner_id IN (:poolIds)
                          AND s.date BETWEEN :fromDate AND :toDate
                          AND (s.status IS NULL OR s.status <> 'CANCELLED')
                          AND (CAST(:classId AS integer) IS NULL OR s.class_id = CAST(:classId AS integer))
                        GROUP BY sc.student_id
                        """, nativeQuery = true)
        List<StudentSlotBreakdown> slotByStudent(
                        @Param("poolIds") List<Integer> poolIds,
                        @Param("fromDate") LocalDate fromDate,
                        @Param("toDate") LocalDate toDate,
                        @Param("classId") Integer classId);

        /** Phân rã slot theo lớp, kèm tên lớp và tên chi nhánh. */
        @Query(value = """
                        SELECT
                          s.class_id                                                     AS "classId",
                          MAX(cl.class_name)                                             AS "className",
                          MAX(s.partner_id)                                              AS "partnerId",
                          MAX(p.name)                                                    AS "partnerName",
                          COUNT(DISTINCT s.id)                                           AS "totalSessions",
                          COUNT(*)                                                       AS "totalSlots",
                          COUNT(*) FILTER (WHERE a.status = 'PRESENT')                   AS "present",
                          COUNT(*) FILTER (WHERE a.status = 'ABSENT')                    AS "absent",
                          COUNT(*) FILTER (WHERE a.status = 'LATE')                      AS "late",
                          COUNT(*) FILTER (WHERE a.status = 'LEAVE_APPROVED')            AS "leaveApproved",
                          COUNT(*) FILTER (WHERE a.status = 'LEAVE_REQUESTED')           AS "leaveRequested",
                          COUNT(*) FILTER (WHERE a.id IS NULL)                           AS "notRecorded"
                        FROM class_schedules s
                        JOIN student_classes sc ON sc.class_id = s.class_id AND sc.is_withdrawn = false
                        LEFT JOIN attendances a ON a.class_schedule_id = s.id AND a.student_id = sc.student_id
                        LEFT JOIN classes cl ON cl.id = s.class_id
                        LEFT JOIN partners p ON p.id = s.partner_id
                        WHERE s.partner_id IN (:poolIds)
                          AND s.date BETWEEN :fromDate AND :toDate
                          AND (s.status IS NULL OR s.status <> 'CANCELLED')
                        GROUP BY s.class_id
                        """, nativeQuery = true)
        List<ClassSlotBreakdown> slotByClass(
                        @Param("poolIds") List<Integer> poolIds,
                        @Param("fromDate") LocalDate fromDate,
                        @Param("toDate") LocalDate toDate);

        /** Phân rã slot theo ngày, cho biểu đồ xu hướng. */
        @Query(value = """
                        SELECT
                          s.date                                                         AS "day",
                          COUNT(DISTINCT s.id)                                           AS "totalSessions",
                          COUNT(*)                                                       AS "totalSlots",
                          COUNT(*) FILTER (WHERE a.status = 'PRESENT')                   AS "present",
                          COUNT(*) FILTER (WHERE a.status = 'ABSENT')                    AS "absent",
                          COUNT(*) FILTER (WHERE a.status = 'LATE')                      AS "late",
                          COUNT(*) FILTER (WHERE a.status = 'LEAVE_APPROVED')            AS "leaveApproved",
                          COUNT(*) FILTER (WHERE a.status = 'LEAVE_REQUESTED')           AS "leaveRequested",
                          COUNT(*) FILTER (WHERE a.id IS NULL)                           AS "notRecorded"
                        FROM class_schedules s
                        JOIN student_classes sc ON sc.class_id = s.class_id AND sc.is_withdrawn = false
                        LEFT JOIN attendances a ON a.class_schedule_id = s.id AND a.student_id = sc.student_id
                        WHERE s.partner_id IN (:poolIds)
                          AND s.date BETWEEN :fromDate AND :toDate
                          AND (s.status IS NULL OR s.status <> 'CANCELLED')
                          AND (CAST(:classId AS integer) IS NULL OR s.class_id = CAST(:classId AS integer))
                        GROUP BY s.date
                        ORDER BY s.date
                        """, nativeQuery = true)
        List<DailySlotBreakdown> slotByDay(
                        @Param("poolIds") List<Integer> poolIds,
                        @Param("fromDate") LocalDate fromDate,
                        @Param("toDate") LocalDate toDate,
                        @Param("classId") Integer classId);

        /**
         * Thống kê buổi theo giáo viên.
         *
         * <p>{@code sessionsFullyRecorded} = buổi mà số bản ghi điểm danh ĐẠT số học
         * sinh đang theo học. WHY cần: điểm danh nửa lớp rồi thoát vẫn làm buổi đó
         * "có điểm danh", nên chỉ số cũ không phát hiện được việc làm dở.</p>
         *
         * <p>{@code COUNT(DISTINCT ci.schedule_id)}: bảng {@code check_ins} không có
         * unique constraint trên {@code schedule_id}, đếm thô có thể vượt số buổi được
         * phân công và cho ra tỉ lệ trên 100%.</p>
         */
        @Query(value = """
                        SELECT
                          s.teacher_id                                                     AS "teacherId",
                          COUNT(DISTINCT s.id)                                             AS "scheduledSessions",
                          COUNT(DISTINCT ci.schedule_id)                                   AS "checkedInSessions",
                          COUNT(DISTINCT s.id) FILTER (
                            WHERE cnt.recorded >= enr.enrolled AND enr.enrolled > 0
                          )                                                                AS "sessionsFullyRecorded"
                        FROM class_schedules s
                        LEFT JOIN check_ins ci ON ci.schedule_id = s.id
                        LEFT JOIN LATERAL (
                          SELECT COUNT(*) AS recorded FROM attendances a WHERE a.class_schedule_id = s.id
                        ) cnt ON TRUE
                        LEFT JOIN LATERAL (
                          SELECT COUNT(*) AS enrolled FROM student_classes sc
                          WHERE sc.class_id = s.class_id AND sc.is_withdrawn = false
                        ) enr ON TRUE
                        WHERE s.partner_id IN (:poolIds)
                          AND s.teacher_id IS NOT NULL
                          AND s.date BETWEEN :fromDate AND :toDate
                          AND (s.status IS NULL OR s.status <> 'CANCELLED')
                        GROUP BY s.teacher_id
                        """, nativeQuery = true)
        List<TeacherSessionStats> sessionStatsByTeacher(
                        @Param("poolIds") List<Integer> poolIds,
                        @Param("fromDate") LocalDate fromDate,
                        @Param("toDate") LocalDate toDate);

        /** Tên học sinh + tên lớp cho một tập studentId. */
        interface StudentLabel {
                Integer getStudentId();
                String getStudentName();
                String getClassName();
        }

        /**
         * Nhãn hiển thị cho danh sách học sinh — 1 query.
         *
         * <p>WHY không dùng {@code studentRepository.findAllById}: lấy tên lớp qua
         * {@code student.getStudentClasses()} là quan hệ lazy → N+1 ngay trong vòng lặp
         * render. {@code MAX(cl.class_name)} chấp nhận lấy MỘT lớp khi học sinh học
         * nhiều lớp, khớp với hành vi sẵn có của {@code StudentRegistrationStats}
         * (lấy lớp đầu tiên).</p>
         */
        @Query(value = """
                        SELECT sc.student_id      AS "studentId",
                               MAX(st.full_name)  AS "studentName",
                               MAX(cl.class_name) AS "className"
                        FROM student_classes sc
                        JOIN students st ON st.id = sc.student_id
                        LEFT JOIN classes cl ON cl.id = sc.class_id
                        WHERE sc.student_id IN (:studentIds)
                          AND sc.is_withdrawn = false
                        GROUP BY sc.student_id
                        """, nativeQuery = true)
        List<StudentLabel> studentLabels(@Param("studentIds") List<Integer> studentIds);

        /**
         * Bản ghi điểm danh trong khoảng, sắp xếp mới → cũ, để tính chuỗi vắng liên tiếp.
         *
         * <p>WHY không tính chuỗi bằng SQL: cần window function trên chuỗi trạng thái
         * liên tiếp, viết ra sẽ khó đọc hơn nhiều so với một vòng lặp Java, mà tập dữ
         * liệu chỉ là số bản ghi trong khoảng đang xem.</p>
         */
        @Query(value = """
                        SELECT a.student_id AS studentId, a.session_date AS sessionDate, a.status AS "status"
                        FROM attendances a
                        WHERE a.partner_id IN (:poolIds)
                          AND a.session_date BETWEEN :fromDate AND :toDate
                        ORDER BY a.student_id, a.session_date DESC
                        """, nativeQuery = true)
        List<StudentStatusOnDate> statusRowsForStreak(
                        @Param("poolIds") List<Integer> poolIds,
                        @Param("fromDate") LocalDate fromDate,
                        @Param("toDate") LocalDate toDate);
}
