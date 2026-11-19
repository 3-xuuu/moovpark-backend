package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CenterHoliday;
import com.moovpark.moovparkbackend.repositories.CenterHolidayRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Lịch ngày nghỉ của trung tâm (A6-01/Q29): trung tâm tự thêm, hoặc áp danh sách gợi ý theo quốc gia. Bộ tạo lịch theo tuần
 * bỏ qua các ngày này.
 *
 * <p>WHY danh sách gợi ý chỉ là gợi ý: ngày lễ âm lịch và ngày nghỉ bù do cơ quan nhà nước công bố từng năm, nên mã không
 * giữ danh sách "đúng". Trung tâm xem, sửa rồi mới áp.</p>
 */
@Service
@RequiredArgsConstructor
public class HolidayCalendarService {

    private final CenterHolidayRepository repository;
    private final com.moovpark.moovparkbackend.repositories.ClassScheduleRepository scheduleRepository;

    public record Suggestion(LocalDate date, String name) {}

    /** Gợi ý ngày nghỉ Việt Nam năm 2026 (ngày cố định, Tết Bính Ngọ, Giỗ Tổ). CẦN đối chiếu thông báo chính thức mỗi năm. */
    private static final Map<Integer, List<Suggestion>> VN = Map.of(2026, vn2026());

    private static List<Suggestion> vn2026() {
        List<Suggestion> list = new ArrayList<>();
        list.add(new Suggestion(LocalDate.of(2026, 1, 1), "New Year's Day"));
        for (LocalDate d = LocalDate.of(2026, 2, 14); !d.isAfter(LocalDate.of(2026, 2, 22)); d = d.plusDays(1)) {
            list.add(new Suggestion(d, "Tết Nguyên Đán"));
        }
        list.add(new Suggestion(LocalDate.of(2026, 4, 27), "Giỗ Tổ Hùng Vương (observed)"));
        list.add(new Suggestion(LocalDate.of(2026, 4, 30), "Reunification Day"));
        list.add(new Suggestion(LocalDate.of(2026, 5, 1), "Labour Day"));
        list.add(new Suggestion(LocalDate.of(2026, 9, 2), "National Day"));
        return List.copyOf(list);
    }

    /** Ngày nghỉ của trung tâm trong khoảng — bộ tạo lịch gọi. */
    @Transactional(readOnly = true)
    public Set<LocalDate> datesBetween(Integer rootTenantId, LocalDate from, LocalDate to) {
        if (rootTenantId == null || from == null || to == null || to.isBefore(from)) return Set.of();
        return repository.findByRootTenantIdAndHolidayDateBetweenOrderByHolidayDate(rootTenantId, from, to).stream()
                .map(CenterHoliday::getHolidayDate).collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public List<CenterHoliday> list(Integer rootTenantId, int year) {
        return repository.findByRootTenantIdAndHolidayDateBetweenOrderByHolidayDate(
                rootTenantId, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    /** Thêm một ngày nghỉ; ngày đã có thì cập nhật tên. */
    @Transactional
    public CenterHoliday add(Integer rootTenantId, LocalDate date, String name, Integer userId) {
        if (date == null || name == null || name.isBlank()) {
            throw new BusinessException("HOLIDAY_INVALID", "A holiday needs a date and a name.");
        }
        CenterHoliday holiday = repository.findByRootTenantIdAndHolidayDate(rootTenantId, date)
                .orElseGet(() -> CenterHoliday.builder().rootTenantId(rootTenantId).holidayDate(date)
                        .createdByUserId(userId).build());
        String trimmed = name.trim();
        holiday.setName(trimmed.length() > 160 ? trimmed.substring(0, 160) : trimmed);
        return repository.save(holiday);
    }

    /**
     * Buổi đang xếp lịch (SCHEDULED) của cả cây trung tâm rơi vào {@code date} (TC-B-04). Thêm ngày nghỉ KHÔNG tự huỷ hay
     * dời buổi: báo để trung tâm chọn dời hoặc huỷ từng buổi, vì tự huỷ sẽ ảnh hưởng điểm danh và học phí.
     */
    @Transactional(readOnly = true)
    public List<Integer> affectedSessionIds(Integer rootTenantId, LocalDate date) {
        if (rootTenantId == null || date == null) return List.of();
        return scheduleRepository.findByPartnerIdAndDateBetween(rootTenantId, date, date).stream()
                .filter(s -> s.getStatus() == com.moovpark.moovparkbackend.models.enums.ScheduleStatus.SCHEDULED)
                .map(com.moovpark.moovparkbackend.models.ClassSchedule::getId).toList();
    }

    @Transactional(readOnly = true)
    public CenterHoliday get(Integer rootTenantId, Integer id) {
        return repository.findByIdAndRootTenantId(id, rootTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Holiday not found."));
    }

    @Transactional
    public void remove(Integer rootTenantId, Integer id) {
        CenterHoliday holiday = repository.findByIdAndRootTenantId(id, rootTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Holiday not found."));
        repository.delete(holiday);
    }

    @Transactional(readOnly = true)
    public List<Suggestion> suggestions(String country, int year) {
        if (!"VN".equalsIgnoreCase(country)) return List.of();
        return VN.getOrDefault(year, List.of());
    }

    /** Áp danh sách gợi ý: chỉ thêm ngày chưa có, không đè tên trung tâm đã đặt. @return số ngày vừa thêm */
    @Transactional
    public int applySuggestions(Integer rootTenantId, String country, int year, Integer userId) {
        Set<LocalDate> existing = list(rootTenantId, year).stream()
                .map(CenterHoliday::getHolidayDate).collect(Collectors.toSet());
        int added = 0;
        for (Suggestion s : suggestions(country, year)) {
            if (existing.contains(s.date())) continue;
            add(rootTenantId, s.date(), s.name(), userId);
            added++;
        }
        return added;
    }
}
