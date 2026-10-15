package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.assessment.AutoSources;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Definition;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Item;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.ItemType;
import com.moovpark.moovparkbackend.repositories.AttendanceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Giá trị hệ thống cho mục {@code AUTO} của khung đánh giá (docs/HOC_BA_DIEN_TU_PLAN.md §3.5c): chuyên cần của học viên ở lớp
 * trong kỳ, từ sổ điểm danh. Chỉ truy vấn khi khung thực sự có mục AUTO.
 */
@Service
@RequiredArgsConstructor
public class AssessmentAutoValueService {

    private final AttendanceRepository attendanceRepository;
    private final HomeworkStatsService homeworkStats;

    /** @return mã mục AUTO → giá trị; mục không tính được (chưa có buổi nào) vắng mặt trong map */
    @Transactional(readOnly = true)
    public Map<String, BigDecimal> valuesFor(Definition definition, Integer studentId, Integer classId,
                                             LocalDate from, LocalDate to) {
        List<Item> autoItems = new ArrayList<>();
        collect(definition.items(), autoItems);
        if (autoItems.isEmpty()) return Map.of();

        long present = 0, absent = 0, excused = 0;
        for (var row : attendanceRepository.aggregateByStudentAndClassInRange(studentId, classId, from, to)) {
            switch (row.getStatus()) {
                case PRESENT, LATE -> present += row.getTotal();
                case ABSENT -> absent += row.getTotal();
                case LEAVE_APPROVED, LEAVE_REQUESTED -> excused += row.getTotal();
            }
        }
        long sessions = present + absent + excused;

        boolean needsHomework = autoItems.stream().anyMatch(i -> AutoSources.HOMEWORK_SUBMITTED_PCT.equals(i.source()));
        BigDecimal homeworkPct = needsHomework ? homeworkStats.submittedPct(classId, studentId, from, to) : null;

        Map<String, BigDecimal> values = new HashMap<>();
        for (Item item : autoItems) {
            BigDecimal value = switch (item.source() == null ? "" : item.source()) {
                case AutoSources.ATTENDANCE_PRESENT_COUNT -> sessions == 0 ? null : BigDecimal.valueOf(present);
                case AutoSources.ATTENDANCE_ABSENT_COUNT -> sessions == 0 ? null : BigDecimal.valueOf(absent);
                case AutoSources.ATTENDANCE_EXCUSED_COUNT -> sessions == 0 ? null : BigDecimal.valueOf(excused);
                case AutoSources.ATTENDANCE_SESSIONS_COUNT -> sessions == 0 ? null : BigDecimal.valueOf(sessions);
                case AutoSources.ATTENDANCE_PRESENT_PCT -> present + absent == 0 ? null
                        : BigDecimal.valueOf(present * 100).divide(BigDecimal.valueOf(present + absent), 2, RoundingMode.HALF_UP);
                case AutoSources.HOMEWORK_SUBMITTED_PCT -> homeworkPct;
                default -> null;
            };
            if (value != null) values.put(item.code(), value);
        }
        return values;
    }

    private static void collect(List<Item> items, List<Item> out) {
        for (Item item : items) {
            if (item.type() == ItemType.AUTO) out.add(item);
            collect(item.children(), out);
        }
    }
}
