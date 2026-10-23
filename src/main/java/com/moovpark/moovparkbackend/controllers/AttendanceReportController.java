package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.AttendanceReportResponses.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.AttendanceReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/**
 * Báo cáo điểm danh cho web quản trị — <b>[WEB]</b>.
 *
 * <h3>Vì sao mount dưới {@code /api/statistics/partner/}</h3>
 * <p>Prefix này đã nằm trong {@code Endpoints.PARTNER_MGMT_ROUTES} và được
 * SecurityConfig gán cho PARTNER / CENTER / COMPLEX / ACADEMIC / RECEPTION / SALES,
 * nên nhóm endpoint mới không cần sửa cấu hình bảo mật. Hai lựa chọn khác đều sai:
 * một prefix mới (vd {@code /api/attendance/reports}) không khớp pattern nào và rơi
 * vào rule mặc định; còn {@code /api/partner/attendance} thì chỉ
 * {@code authenticated()} — tức là MỌI JWT, kể cả PARENT và TEACHER, đọc được điểm
 * danh toàn trường.</p>
 *
 * <p><b>Không nhận {@code partnerId} từ client.</b> Phạm vi dữ liệu resolve từ JWT
 * trong service (xem {@code AttendanceReportServiceImpl.resolvePool}). Nhận id từ
 * query string sẽ cho phép một chi nhánh đọc dữ liệu chi nhánh khác chỉ bằng cách
 * đổi số.</p>
 *
 * <p>Khoảng ngày mặc định 30 ngày gần nhất, cùng quy ước với
 * {@code StatisticsController}.</p>
 */
@RestController
@RequestMapping("/api/statistics/partner/attendance")
@RequiredArgsConstructor
@Tag(name = "Attendance Reports", description = "Thống kê điểm danh học sinh & check-in giáo viên — [WEB]")
public class AttendanceReportController {

    private final AttendanceReportService service;

    @Operation(summary = "[WEB] Tổng quan điểm danh trong khoảng ngày")
    @GetMapping("/summary")
    public ResponseEntity<AttendanceSummary> summary(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Integer classId) {
        LocalDate[] range = defaultRange(fromDate, toDate);
        return ResponseEntity.ok(service.summary(user, range[0], range[1], classId));
    }

    @Operation(summary = "[WEB] Chuyên cần theo học sinh (tệ nhất lên đầu)")
    @GetMapping("/by-student")
    public ResponseEntity<StudentAttendancePage> byStudent(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Integer classId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        LocalDate[] range = defaultRange(fromDate, toDate);
        return ResponseEntity.ok(service.byStudent(user, range[0], range[1], classId, page, size));
    }

    @Operation(summary = "[WEB] Chuyên cần theo lớp")
    @GetMapping("/by-class")
    public ResponseEntity<ClassAttendanceResult> byClass(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        LocalDate[] range = defaultRange(fromDate, toDate);
        return ResponseEntity.ok(service.byClass(user, range[0], range[1]));
    }

    @Operation(summary = "[WEB] Check-in & mức độ điểm danh đủ theo giáo viên")
    @GetMapping("/by-teacher")
    public ResponseEntity<TeacherAttendanceResult> byTeacher(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        LocalDate[] range = defaultRange(fromDate, toDate);
        return ResponseEntity.ok(service.byTeacher(user, range[0], range[1]));
    }

    @Operation(summary = "[WEB] Từng lần check-in của giáo viên (giờ, ảnh) trong khoảng ngày")
    @GetMapping("/teacher-checkins")
    public ResponseEntity<java.util.List<TeacherCheckInDetail>> teacherCheckIns(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        LocalDate[] range = defaultRange(fromDate, toDate);
        return ResponseEntity.ok(service.teacherCheckIns(user, range[0], range[1]));
    }

    @Operation(summary = "[WEB] Xu hướng chuyên cần theo ngày (cho biểu đồ)")
    @GetMapping("/daily-trend")
    public ResponseEntity<DailyTrendResult> dailyTrend(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Integer classId) {
        LocalDate[] range = defaultRange(fromDate, toDate);
        return ResponseEntity.ok(service.dailyTrend(user, range[0], range[1], classId));
    }

    @Operation(summary = "[WEB] Xuất Excel 4 sheet")
    @GetMapping(value = "/export.xlsx",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public ResponseEntity<byte[]> exportExcel(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Integer classId) {
        LocalDate[] range = defaultRange(fromDate, toDate);
        byte[] body = service.exportExcel(user, range[0], range[1], classId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, attachment("attendance", range, "xlsx"))
                .body(body);
    }

    @Operation(summary = "[WEB] Báo cáo PDF: tổng quan + học sinh cần chú ý")
    @GetMapping(value = "/report.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> exportPdf(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Integer classId,
            @RequestParam(required = false) String lang) {
        LocalDate[] range = defaultRange(fromDate, toDate);
        byte[] body = service.exportPdf(user, range[0], range[1], classId, lang);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, attachment("attendance", range, "pdf"))
                .body(body);
    }

    /**
     * Khoảng ngày mặc định: 30 ngày gần nhất.
     *
     * <p>Nếu client truyền ngược (from sau to) thì đảo lại thay vì trả rỗng — một
     * khoảng đảo luôn cho ra báo cáo trắng, và người dùng sẽ đọc nó là "không có dữ
     * liệu" chứ không đoán ra là mình chọn sai chiều.</p>
     */
    private static LocalDate[] defaultRange(LocalDate fromDate, LocalDate toDate) {
        LocalDate to = toDate != null ? toDate : LocalDate.now();
        LocalDate from = fromDate != null ? fromDate : to.minusDays(30);
        if (from.isAfter(to)) {
            return new LocalDate[]{to, from};
        }
        return new LocalDate[]{from, to};
    }

    /**
     * Dựng header Content-Disposition.
     *
     * <p>Tên file chỉ ghép từ {@link LocalDate} đã parse nên không thể chứa ký tự
     * bẻ header — khác với {@code ReportController}, nơi {@code period} là chuỗi thô
     * từ query string và phải lọc trước khi đưa vào header.</p>
     */
    private static String attachment(String prefix, LocalDate[] range, String ext) {
        return "attachment; filename=\"" + prefix + "-" + range[0] + "_" + range[1] + "." + ext + "\"";
    }
}
