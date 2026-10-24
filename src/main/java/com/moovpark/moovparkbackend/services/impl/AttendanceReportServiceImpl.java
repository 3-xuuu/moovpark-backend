package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.AttendanceReportResponses.*;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.AttendanceReportRepository;
import com.moovpark.moovparkbackend.repositories.AttendanceReportRepository.SlotBreakdown;
import com.moovpark.moovparkbackend.repositories.CheckInRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.services.AttendanceReportService;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.TemplateScope;
import com.moovpark.moovparkbackend.utils.AttendanceReportI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Báo cáo điểm danh — tầng nghiệp vụ.
 *
 * <p><b>Nguyên tắc tính toán.</b> Mẫu số của mọi tỉ lệ chuyên cần là <i>slot</i>
 * (buổi học × học sinh đang theo lớp), KHÔNG phải số bản ghi điểm danh. Nếu lấy số
 * bản ghi làm mẫu số thì một lớp mà giáo viên chỉ điểm danh 3/20 học sinh sẽ hiện
 * 100% chuyên cần — đúng loại sai lệch mà bảng cũ không thể phát hiện.</p>
 *
 * <p><b>Đi muộn tính là đã đến lớp.</b> {@code attendanceRate = (present + late) /
 * totalSlots}. LATE là vấn đề đúng giờ, không phải vấn đề vắng học; trộn nó vào
 * "vắng" sẽ che mất cả hai.</p>
 *
 * <p><b>Nghỉ có phép nằm ở mẫu số.</b> Học sinh nghỉ có phép vẫn là một buổi không
 * được học. Cột {@code onLeave} tách riêng để người đọc tự trừ nếu muốn.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AttendanceReportServiceImpl implements AttendanceReportService {

    private final AttendanceReportRepository reportRepository;
    private final CheckInRepository checkInRepository;
    private final PartnerRepository partnerRepository;
    private final TeacherRepository teacherRepository;
    private final com.moovpark.moovparkbackend.repositories.ClassRepository classRepository;
    private final CallerContextService callerContextService;
    private final PdfRenderSupport pdfRenderSupport;

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Ngưỡng "cần chú ý": vắng liên tiếp từ mức này trở lên là tín hiệu bỏ học sớm. */
    private static final int ABSENT_STREAK_ALERT = 3;

    // ══════════════════════════════════════════════════════════════
    //                          Scope
    // ══════════════════════════════════════════════════════════════

    /**
     * Tập partnerId mà caller được xem.
     *
     * <p>{@code attendances.partner_id} và {@code class_schedules.partner_id} đều
     * mang id của đơn vị VẬN HÀNH lớp (zone nếu lớp thuộc chi nhánh), nên phạm vi
     * phải là một tập id, không phải một id.</p>
     *
     * <ul>
     *   <li>Caller là ZONE (hoặc staff thuộc zone) → chỉ zone đó. Tôn trọng branch
     *       delegation: chi nhánh không được xem điểm danh của chi nhánh khác.</li>
     *   <li>Caller là ROOT (Center/Complex, hoặc staff ở root) → root + toàn bộ
     *       zone con.</li>
     * </ul>
     */
    private List<Integer> resolvePool(User user) {
        TemplateScope scope = callerContextService.templateScope(callerContextService.resolve(user));

        if (scope.isBranch()) {
            return List.of(scope.branchId());
        }

        Integer root = scope.rootTenantId();
        if (root == null) {
            // Không resolve được chủ thể → không trả dữ liệu của ai cả. Trả pool rỗng
            // sẽ làm `IN ()` vỡ ở SQL, nên chặn sớm bằng lỗi rõ ràng.
            throw new IllegalArgumentException("Cannot resolve tenant scope for the current user.");
        }

        List<Integer> pool = new ArrayList<>();
        pool.add(root);

        // Teacher: chỉ các zone được phân công (scope.branchIds()). Đường này hiện
        // không tới được vì /api/statistics/partner/** không mở cho TEACHER, nhưng
        // xử lý đúng ở đây để nếu sau này mở thì không lộ zone không dạy.
        if (scope.branchIds() != null) {
            pool.addAll(scope.branchIds());
            return pool.stream().distinct().toList();
        }

        partnerRepository.findByParentId(root).forEach(p -> pool.add(p.getId()));
        return pool.stream().distinct().toList();
    }

    // ══════════════════════════════════════════════════════════════
    //                          Summary
    // ══════════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public AttendanceSummary summary(User user, LocalDate fromDate, LocalDate toDate, Integer classId) {
        List<Integer> pool = resolvePool(user);

        var sessions = reportRepository.countSessions(pool, fromDate, toDate, classId);
        var slots = reportRepository.slotSummary(pool, fromDate, toDate, classId);

        long totalSessions = sessions == null ? 0 : sessions.getTotalSessions();
        long recorded = sessions == null ? 0 : sessions.getSessionsRecorded();
        long checkedIn = sessions == null ? 0 : sessions.getSessionsCheckedIn();

        long totalSlots = slots == null ? 0 : slots.getTotalSlots();
        long present = slots == null ? 0 : slots.getPresent();
        long late = slots == null ? 0 : slots.getLate();

        return new AttendanceSummary(
                fromDate, toDate,
                totalSessions,
                recorded,
                pct(recorded, totalSessions),
                checkedIn,
                pct(checkedIn, totalSessions),
                totalSlots,
                present,
                slots == null ? 0 : slots.getAbsent(),
                late,
                slots == null ? 0 : slots.getLeaveApproved(),
                slots == null ? 0 : slots.getLeaveRequested(),
                slots == null ? 0 : slots.getNotRecorded(),
                pct(present + late, totalSlots));
    }

    // ══════════════════════════════════════════════════════════════
    //                        By student
    // ══════════════════════════════════════════════════════════════

    /**
     * {@inheritDoc}
     *
     * <p>WHY phân trang trong bộ nhớ thay vì {@code LIMIT/OFFSET}: thứ tự cần thiết
     * là "tệ nhất lên đầu", mà tỉ lệ chuyên cần là giá trị TÍNH RA sau khi gộp nhiều
     * bảng — sort ở SQL đòi bọc thêm một lớp subquery cho mỗi cách sắp xếp. Số học
     * sinh mỗi tenant bị chặn bởi quota gói (block 500), nên tập này luôn nhỏ.</p>
     */
    @Override
    @Transactional(readOnly = true)
    public StudentAttendancePage byStudent(User user, LocalDate fromDate, LocalDate toDate,
                                          Integer classId, int page, int size) {
        List<Integer> pool = resolvePool(user);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 200);

        var rows = reportRepository.slotByStudent(pool, fromDate, toDate, classId);
        if (rows.isEmpty()) {
            return new StudentAttendancePage(List.of(), safePage, safeSize, 0, 0);
        }

        List<Integer> studentIds = rows.stream()
                .map(AttendanceReportRepository.StudentSlotBreakdown::getStudentId)
                .toList();

        Map<Integer, AttendanceReportRepository.StudentLabel> labels = reportRepository
                .studentLabels(studentIds).stream()
                .collect(Collectors.toMap(
                        AttendanceReportRepository.StudentLabel::getStudentId,
                        Function.identity(),
                        (a, b) -> a));

        Map<Integer, Integer> streaks = absentStreaks(pool, fromDate, toDate);

        List<StudentAttendanceRow> all = rows.stream().map(r -> {
            var label = labels.get(r.getStudentId());
            long onLeave = r.getLeaveApproved() + r.getLeaveRequested();
            return new StudentAttendanceRow(
                    r.getStudentId(),
                    label != null ? label.getStudentName() : null,
                    label != null ? label.getClassName() : null,
                    r.getTotalSlots(),
                    r.getPresent(),
                    r.getAbsent(),
                    r.getLate(),
                    onLeave,
                    r.getNotRecorded(),
                    pct(r.getPresent() + r.getLate(), r.getTotalSlots()),
                    streaks.getOrDefault(r.getStudentId(), 0));
        })
                // Tệ nhất lên đầu; chuỗi vắng dài phá vỡ thế hoà để học sinh đang trượt
                // dốc nổi lên trên người có tỉ lệ thấp nhưng đã ổn định lại.
                .sorted(Comparator
                        .comparingDouble(StudentAttendanceRow::attendanceRate)
                        .thenComparing(Comparator.comparingInt(StudentAttendanceRow::currentAbsentStreak).reversed()))
                .toList();

        int totalPages = (int) Math.ceil((double) all.size() / safeSize);
        int fromIdx = Math.min(safePage * safeSize, all.size());
        int toIdx = Math.min(fromIdx + safeSize, all.size());

        return new StudentAttendancePage(
                all.subList(fromIdx, toIdx), safePage, safeSize, all.size(), totalPages);
    }

    /**
     * Chuỗi buổi vắng liên tiếp gần nhất của từng học sinh.
     *
     * <p>Chỉ ABSENT phá chuỗi theo hướng "xấu"; nghỉ CÓ PHÉP không tính là vắng
     * (phụ huynh đã báo), và slot chưa điểm danh bị bỏ qua thay vì cắt chuỗi — coi
     * việc giáo viên quên điểm danh là bằng chứng học sinh có mặt thì sai, mà coi là
     * vắng cũng sai.</p>
     */
    private Map<Integer, Integer> absentStreaks(List<Integer> pool, LocalDate fromDate, LocalDate toDate) {
        Map<Integer, Integer> streaks = new HashMap<>();
        Set<Integer> closed = new HashSet<>();

        // Query trả về đã ORDER BY student_id, session_date DESC → gặp bản ghi mới nhất
        // của mỗi học sinh trước tiên.
        for (var row : reportRepository.statusRowsForStreak(pool, fromDate, toDate)) {
            Integer sid = row.getStudentId();
            if (closed.contains(sid)) {
                continue;
            }
            String status = row.getStatus();
            if ("ABSENT".equals(status)) {
                streaks.merge(sid, 1, Integer::sum);
            } else if ("PRESENT".equals(status) || "LATE".equals(status)) {
                // Đã đến lớp → chuỗi vắng dừng tại đây.
                closed.add(sid);
                streaks.putIfAbsent(sid, 0);
            }
            // LEAVE_* : bỏ qua, không cộng cũng không cắt chuỗi.
        }
        return streaks;
    }

    // ══════════════════════════════════════════════════════════════
    //                         By class
    // ══════════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public ClassAttendanceResult byClass(User user, LocalDate fromDate, LocalDate toDate) {
        List<Integer> pool = resolvePool(user);

        List<ClassAttendanceRow> rows = reportRepository.slotByClass(pool, fromDate, toDate)
                .stream()
                .map(r -> new ClassAttendanceRow(
                        r.getClassId(),
                        r.getClassName(),
                        r.getPartnerId(),
                        r.getPartnerName(),
                        r.getTotalSessions(),
                        r.getTotalSlots(),
                        r.getPresent(),
                        r.getAbsent(),
                        r.getLate(),
                        r.getNotRecorded(),
                        pct(r.getPresent() + r.getLate(), r.getTotalSlots())))
                .sorted(Comparator.comparingDouble(ClassAttendanceRow::attendanceRate))
                .toList();

        return new ClassAttendanceResult(rows, rows.size());
    }

    // ══════════════════════════════════════════════════════════════
    //                        By teacher
    // ══════════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public TeacherAttendanceResult byTeacher(User user, LocalDate fromDate, LocalDate toDate) {
        List<Integer> pool = resolvePool(user);

        var stats = reportRepository.sessionStatsByTeacher(pool, fromDate, toDate);
        if (stats.isEmpty()) {
            return new TeacherAttendanceResult(List.of(), 0);
        }

        List<Integer> teacherIds = stats.stream()
                .map(AttendanceReportRepository.TeacherSessionStats::getTeacherId)
                .toList();

        Map<Integer, String> names = teacherRepository.findAllById(teacherIds).stream()
                .collect(Collectors.toMap(Teacher::getId, Teacher::getFullName, (a, b) -> a));

        Map<Integer, Double> avgLate = averageMinutesLate(teacherIds, fromDate, toDate);

        List<TeacherAttendanceRow> rows = stats.stream()
                .map(s -> new TeacherAttendanceRow(
                        s.getTeacherId(),
                        names.get(s.getTeacherId()),
                        s.getScheduledSessions(),
                        s.getCheckedInSessions(),
                        pct(s.getCheckedInSessions(), s.getScheduledSessions()),
                        round2(avgLate.getOrDefault(s.getTeacherId(), 0.0)),
                        s.getSessionsFullyRecorded(),
                        pct(s.getSessionsFullyRecorded(), s.getScheduledSessions())))
                .sorted(Comparator.comparingDouble(TeacherAttendanceRow::fullRecordRate))
                .toList();

        return new TeacherAttendanceResult(rows, rows.size());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TeacherCheckInDetail> teacherCheckIns(User user, LocalDate fromDate, LocalDate toDate) {
        var rows = checkInRepository.findDetailsInRange(resolvePool(user), fromDate, toDate,
                org.springframework.data.domain.PageRequest.of(0, 500));
        if (rows.isEmpty()) return List.of();

        Map<Integer, String> teachers = teacherRepository.findAllById(
                        rows.stream().map(CheckInRepository.CheckInDetailRow::getTeacherId).filter(java.util.Objects::nonNull)
                                .distinct().toList())
                .stream().collect(Collectors.toMap(Teacher::getId, Teacher::getFullName, (a, b) -> a));
        Map<Integer, String> classes = classRepository.findAllById(
                        rows.stream().map(CheckInRepository.CheckInDetailRow::getClassId).filter(java.util.Objects::nonNull)
                                .distinct().toList())
                .stream().collect(Collectors.toMap(com.moovpark.moovparkbackend.models.ClassEntity::getId,
                        com.moovpark.moovparkbackend.models.ClassEntity::getClassName, (a, b) -> a));

        return rows.stream().map(r -> {
            long late = 0;
            if (r.getCheckInTime() != null && r.getSessionDate() != null && r.getStartTime() != null) {
                late = Math.max(0L, java.time.Duration.between(
                        LocalDateTime.of(r.getSessionDate(), r.getStartTime()), r.getCheckInTime()).toMinutes());
            }
            Long worked = r.getCheckInTime() != null && r.getCheckOutTime() != null
                    ? Math.max(0L, java.time.Duration.between(r.getCheckInTime(), r.getCheckOutTime()).toMinutes()) : null;
            return new TeacherCheckInDetail(r.getId(), r.getScheduleId(), r.getTeacherId(), teachers.get(r.getTeacherId()),
                    r.getClassId(), classes.get(r.getClassId()), r.getSessionDate(), r.getStartTime(), r.getCheckInTime(),
                    late, r.getCheckOutTime(), worked, r.getPhotoUrl(), r.getCheckOutPhotoUrl());
        }).toList();
    }

    /**
     * Số phút check-in muộn trung bình theo giáo viên.
     *
     * <p>Kẹp sàn 0: check-in sớm không phải "muộn âm" — để số âm vào trung bình sẽ
     * làm người thường xuyên muộn trông như đúng giờ.</p>
     */
    private Map<Integer, Double> averageMinutesLate(List<Integer> teacherIds,
                                                    LocalDate fromDate, LocalDate toDate) {
        Map<Integer, List<Long>> byTeacher = new HashMap<>();

        for (var row : checkInRepository.findRowsByTeacherIdsInRange(teacherIds, fromDate, toDate)) {
            if (row.getCheckInTime() == null || row.getSessionDate() == null || row.getStartTime() == null) {
                continue;
            }
            LocalDateTime scheduledStart = LocalDateTime.of(row.getSessionDate(), row.getStartTime());
            long minutes = Math.max(0L,
                    java.time.Duration.between(scheduledStart, row.getCheckInTime()).toMinutes());
            byTeacher.computeIfAbsent(row.getTeacherId(), k -> new ArrayList<>()).add(minutes);
        }

        Map<Integer, Double> result = new HashMap<>();
        byTeacher.forEach((tid, list) -> result.put(tid,
                list.stream().mapToLong(Long::longValue).average().orElse(0.0)));
        return result;
    }

    // ══════════════════════════════════════════════════════════════
    //                        Daily trend
    // ══════════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public DailyTrendResult dailyTrend(User user, LocalDate fromDate, LocalDate toDate, Integer classId) {
        List<Integer> pool = resolvePool(user);

        List<DailyTrendPoint> points = reportRepository.slotByDay(pool, fromDate, toDate, classId)
                .stream()
                .map(r -> new DailyTrendPoint(
                        r.getDay(),
                        r.getTotalSessions(),
                        r.getTotalSlots(),
                        r.getPresent(),
                        r.getAbsent(),
                        r.getLate(),
                        r.getNotRecorded(),
                        pct(r.getPresent() + r.getLate(), r.getTotalSlots())))
                .toList();

        return new DailyTrendResult(points, points.size());
    }

    // ══════════════════════════════════════════════════════════════
    //                          Export
    // ══════════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public byte[] exportExcel(User user, LocalDate fromDate, LocalDate toDate, Integer classId) {
        AttendanceSummary sum = summary(user, fromDate, toDate, classId);
        // size lớn để lấy toàn bộ; phân trang chỉ dành cho UI.
        StudentAttendancePage students = byStudent(user, fromDate, toDate, classId, 0, 200);
        ClassAttendanceResult classes = byClass(user, fromDate, toDate);
        TeacherAttendanceResult teachers = byTeacher(user, fromDate, toDate);

        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream os = new ByteArrayOutputStream()) {
            CellStyle header = wb.createCellStyle();
            Font bold = wb.createFont();
            bold.setBold(true);
            header.setFont(bold);

            // ── Sheet: Tổng quan ──
            Sheet s1 = wb.createSheet("Tong quan");
            int r = 0;
            r = kv(s1, r, header, "Tu ngay", fromDate.format(DAY));
            r = kv(s1, r, header, "Den ngay", toDate.format(DAY));
            r++;
            r = kv(s1, r, header, "Tong so buoi", sum.totalSessions());
            r = kv(s1, r, header, "Buoi da diem danh", sum.sessionsRecorded());
            r = kv(s1, r, header, "Ti le buoi da diem danh (%)", sum.sessionRecordRate());
            r = kv(s1, r, header, "Buoi GV da check-in", sum.sessionsTeacherCheckedIn());
            r = kv(s1, r, header, "Ti le GV check-in (%)", sum.teacherCheckInRate());
            r++;
            r = kv(s1, r, header, "Tong luot (buoi x hoc sinh)", sum.totalSlots());
            r = kv(s1, r, header, "Co mat", sum.present());
            r = kv(s1, r, header, "Di muon", sum.late());
            r = kv(s1, r, header, "Vang khong phep", sum.absent());
            r = kv(s1, r, header, "Nghi co phep", sum.leaveApproved());
            r = kv(s1, r, header, "Dang xin nghi", sum.leaveRequested());
            r = kv(s1, r, header, "Chua diem danh", sum.notRecorded());
            kv(s1, r, header, "Ti le chuyen can (%)", sum.attendanceRate());
            autoSize(s1, 2);

            // ── Sheet: Theo hoc sinh ──
            Sheet s2 = wb.createSheet("Theo hoc sinh");
            writeRow(s2, 0, header, "Hoc sinh", "Lop", "Tong luot", "Co mat", "Di muon",
                    "Vang", "Nghi phep", "Chua diem danh", "Ti le (%)", "Vang lien tiep");
            int i = 1;
            for (var row : students.content()) {
                writeRow(s2, i++, null,
                        row.studentName(), row.className(), row.totalSlots(), row.present(),
                        row.late(), row.absent(), row.onLeave(), row.notRecorded(),
                        row.attendanceRate(), row.currentAbsentStreak());
            }
            autoSize(s2, 10);

            // ── Sheet: Theo lop ──
            Sheet s3 = wb.createSheet("Theo lop");
            writeRow(s3, 0, header, "Lop", "Chi nhanh", "So buoi", "Tong luot", "Co mat",
                    "Di muon", "Vang", "Chua diem danh", "Ti le (%)");
            i = 1;
            for (var row : classes.classes()) {
                writeRow(s3, i++, null,
                        row.className(), row.partnerName(), row.totalSessions(), row.totalSlots(),
                        row.present(), row.late(), row.absent(), row.notRecorded(), row.attendanceRate());
            }
            autoSize(s3, 9);

            // ── Sheet: Theo giao vien ──
            Sheet s4 = wb.createSheet("Theo giao vien");
            writeRow(s4, 0, header, "Giao vien", "Buoi duoc phan cong", "Buoi da check-in",
                    "Ti le check-in (%)", "Muon TB (phut)", "Buoi diem danh du", "Ti le diem danh du (%)");
            i = 1;
            for (var row : teachers.teachers()) {
                writeRow(s4, i++, null,
                        row.teacherName(), row.scheduledSessions(), row.checkedInSessions(),
                        row.checkInRate(), row.avgMinutesLate(), row.sessionsFullyRecorded(),
                        row.fullRecordRate());
            }
            autoSize(s4, 7);

            wb.write(os);
            return os.toByteArray();
        } catch (Exception e) {
            log.error("Failed to export attendance Excel: {}", e.getMessage(), e);
            throw new IllegalStateException("Could not export attendance report", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportPdf(User user, LocalDate fromDate, LocalDate toDate, Integer classId, String lang) {
        AttendanceSummary sum = summary(user, fromDate, toDate, classId);
        StudentAttendancePage students = byStudent(user, fromDate, toDate, classId, 0, 200);
        ClassAttendanceResult classes = byClass(user, fromDate, toDate);

        // Chỉ đưa vào PDF những học sinh CẦN HÀNH ĐỘNG. Một bản PDF liệt kê cả trường
        // thì không ai đọc; danh sách ngắn có ngưỡng rõ ràng thì có người gọi điện.
        var alerts = students.content().stream()
                .filter(s -> s.currentAbsentStreak() >= ABSENT_STREAK_ALERT)
                .limit(30)
                .toList();

        StringBuilder html = new StringBuilder();
        html.append("<html><head><meta charset=\"UTF-8\"/><style>")
                .append("body{font-family:'DejaVu Sans',sans-serif;font-size:11px;color:#1f2933;}")
                .append("h1{font-size:17px;margin:0 0 2px 0;}")
                .append("h2{font-size:13px;margin:16px 0 6px 0;}")
                .append(".muted{color:#7b8794;font-size:10px;}")
                .append("table{width:100%;border-collapse:collapse;margin-top:4px;}")
                .append("th,td{border:1px solid #cbd2d9;padding:4px 6px;text-align:left;}")
                .append("th{background:#f5f7fa;font-weight:bold;}")
                .append("td.n,th.n{text-align:right;}")
                .append(".kpi{width:100%;border-collapse:collapse;}")
                .append(".kpi td{border:1px solid #cbd2d9;padding:6px 8px;width:25%;}")
                .append(".kpi .v{font-size:15px;font-weight:bold;}")
                .append("</style></head><body>");

        html.append("<h1>").append(PdfRenderSupport.esc(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.TITLE))).append("</h1>")
                .append("<div class=\"muted\">")
                .append(PdfRenderSupport.esc(fromDate.format(DAY)))
                .append(" — ")
                .append(PdfRenderSupport.esc(toDate.format(DAY)))
                .append("</div>");

        // WHY dùng <table> cho layout KPI: OpenHTMLtoPDF không hỗ trợ flexbox
        // (đã ghi trong PdfRenderSupport) — dùng div/flex sẽ ra 4 khối xếp dọc.
        html.append("<h2>").append(PdfRenderSupport.esc(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.SEC_OVERVIEW))).append("</h2><table class=\"kpi\"><tr>")
                .append(kpiCell(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.KPI_ATTENDANCE_RATE), sum.attendanceRate() + "%"))
                .append(kpiCell(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.KPI_SESSIONS_RECORDED), sum.sessionsRecorded() + "/" + sum.totalSessions()))
                .append(kpiCell(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.KPI_TEACHER_CHECKIN), sum.teacherCheckInRate() + "%"))
                .append(kpiCell(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.KPI_SLOTS_NOT_RECORDED), String.valueOf(sum.notRecorded())))
                .append("</tr></table>");

        html.append("<table><tr><th>").append(PdfRenderSupport.esc(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.COL_METRIC)))
                .append("</th><th class=\"n\">").append(PdfRenderSupport.esc(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.COL_SLOT_COUNT))).append("</th></tr>")
                .append(kvRow(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.ROW_PRESENT), sum.present()))
                .append(kvRow(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.ROW_LATE), sum.late()))
                .append(kvRow(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.ROW_ABSENT), sum.absent()))
                .append(kvRow(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.ROW_LEAVE_APPROVED), sum.leaveApproved()))
                .append(kvRow(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.ROW_LEAVE_REQUESTED), sum.leaveRequested()))
                .append(kvRow(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.ROW_NOT_RECORDED), sum.notRecorded()))
                .append(kvRow(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.ROW_TOTAL_SLOTS), sum.totalSlots()))
                .append("</table>");

        html.append("<h2>").append(PdfRenderSupport.esc(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.SEC_ATTENTION, ABSENT_STREAK_ALERT))).append("</h2>");
        if (alerts.isEmpty()) {
            html.append("<div class=\"muted\">").append(PdfRenderSupport.esc(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.ATTENTION_EMPTY))).append("</div>");
        } else {
            html.append("<table><tr><th>").append(PdfRenderSupport.esc(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.COL_STUDENT)))
                    .append("</th><th>").append(PdfRenderSupport.esc(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.COL_CLASS)))
                    .append("</th><th class=\"n\">").append(PdfRenderSupport.esc(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.COL_ABSENT_STREAK)))
                    .append("</th><th class=\"n\">").append(PdfRenderSupport.esc(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.COL_RATE))).append("</th></tr>");
            for (var s : alerts) {
                html.append("<tr><td>").append(PdfRenderSupport.esc(s.studentName()))
                        .append("</td><td>").append(PdfRenderSupport.esc(s.className()))
                        .append("</td><td class=\"n\">").append(s.currentAbsentStreak())
                        .append("</td><td class=\"n\">").append(s.attendanceRate()).append("%")
                        .append("</td></tr>");
            }
            html.append("</table>");
        }

        html.append("<h2>").append(PdfRenderSupport.esc(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.SEC_BY_CLASS))).append("</h2>");
        if (classes.classes().isEmpty()) {
            html.append("<div class=\"muted\">").append(PdfRenderSupport.esc(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.BY_CLASS_EMPTY))).append("</div>");
        } else {
            html.append("<table><tr><th>").append(PdfRenderSupport.esc(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.COL_CLASS)))
                    .append("</th><th>").append(PdfRenderSupport.esc(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.COL_BRANCH)))
                    .append("</th><th class=\"n\">").append(PdfRenderSupport.esc(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.COL_SESSIONS)))
                    .append("</th><th class=\"n\">").append(PdfRenderSupport.esc(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.COL_NOT_RECORDED)))
                    .append("</th><th class=\"n\">").append(PdfRenderSupport.esc(AttendanceReportI18n.t(lang, AttendanceReportI18n.Key.COL_RATE))).append("</th></tr>");
            for (var c : classes.classes()) {
                html.append("<tr><td>").append(PdfRenderSupport.esc(c.className()))
                        .append("</td><td>").append(PdfRenderSupport.esc(c.partnerName()))
                        .append("</td><td class=\"n\">").append(c.totalSessions())
                        .append("</td><td class=\"n\">").append(c.notRecorded())
                        .append("</td><td class=\"n\">").append(c.attendanceRate()).append("%")
                        .append("</td></tr>");
            }
            html.append("</table>");
        }

        html.append("</body></html>");
        return pdfRenderSupport.toPdf(html.toString(), "attendance-report", null);
    }

    // ══════════════════════════════════════════════════════════════
    //                          Helpers
    // ══════════════════════════════════════════════════════════════

    /** Phần trăm, làm tròn 2 chữ số. Mẫu số 0 → 0 thay vì NaN/Infinity (JSON không có NaN). */
    private static double pct(long numerator, long denominator) {
        if (denominator <= 0) return 0.0;
        return round2((double) numerator / denominator * 100.0);
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static String kpiCell(String label, String value) {
        return "<td><div class=\"muted\">" + PdfRenderSupport.esc(label)
                + "</div><div class=\"v\">" + PdfRenderSupport.esc(value) + "</div></td>";
    }

    private static String kvRow(String label, long value) {
        return "<tr><td>" + PdfRenderSupport.esc(label) + "</td><td class=\"n\">" + value + "</td></tr>";
    }

    /** Ghi một cặp nhãn/giá trị vào sheet, trả về chỉ số dòng kế tiếp. */
    private static int kv(Sheet sheet, int rowIdx, CellStyle labelStyle, String label, Object value) {
        Row row = sheet.createRow(rowIdx);
        Cell c0 = row.createCell(0);
        c0.setCellValue(label);
        if (labelStyle != null) c0.setCellStyle(labelStyle);
        setCell(row.createCell(1), value);
        return rowIdx + 1;
    }

    private static void writeRow(Sheet sheet, int rowIdx, CellStyle style, Object... values) {
        Row row = sheet.createRow(rowIdx);
        for (int i = 0; i < values.length; i++) {
            Cell cell = row.createCell(i);
            setCell(cell, values[i]);
            if (style != null) cell.setCellStyle(style);
        }
    }

    /** Số phải vào ô dạng numeric, không phải text — nếu không Excel không sort/sum được. */
    private static void setCell(Cell cell, Object value) {
        if (value == null) {
            cell.setBlank();
        } else if (value instanceof Number n) {
            cell.setCellValue(n.doubleValue());
        } else {
            cell.setCellValue(String.valueOf(value));
        }
    }

    private static void autoSize(Sheet sheet, int columns) {
        for (int i = 0; i < columns; i++) {
            sheet.autoSizeColumn(i);
        }
    }
}
