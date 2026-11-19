package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.CenterHoliday;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.HolidayCalendarService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Lịch ngày nghỉ của trung tâm (A6-01). Ngày nghỉ thuộc trung tâm gốc và áp cho mọi chi nhánh; chủ trung tâm và học vụ
 * cấp gốc quản lý, các vai trò khác của trung tâm chỉ xem.
 */
@RestController
@RequestMapping("/api/partner/holidays")
@RequiredArgsConstructor
@Tag(name = "Holidays", description = "Center holiday calendar used by the schedule generator")
public class HolidayController {

    private static final String READ = "hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')";
    private static final String WRITE = "hasAnyRole('CENTER','COMPLEX','ACADEMIC')";

    private final HolidayCalendarService service;
    private final CallerContextService callerContextService;

    public record HolidayRequest(@NotNull LocalDate date, @NotBlank String name) {}

    /** {@code affectedSessionIds}: buổi SCHEDULED trùng ngày nghỉ (chỉ điền khi vừa thêm), để UI nhắc dời/huỷ. */
    public record HolidayDto(Integer id, LocalDate date, String name, List<Integer> affectedSessionIds) {
        static HolidayDto of(CenterHoliday h) {
            return new HolidayDto(h.getId(), h.getHolidayDate(), h.getName(), List.of());
        }
    }

    @Operation(summary = "Holidays of the center in a year")
    @GetMapping
    @PreAuthorize(READ)
    public List<HolidayDto> list(@RequestParam(required = false) Integer year, @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        return service.list(ctx.rootId(), year != null ? year : LocalDate.now().getYear())
                .stream()
                .map(h -> new HolidayDto(h.getId(), h.getHolidayDate(), h.getName(),
                        service.affectedSessionIds(ctx.rootId(), h.getHolidayDate())))
                .toList();
    }

    @Operation(summary = "Add (or rename) a holiday")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(WRITE)
    public HolidayDto add(@Valid @RequestBody HolidayRequest request, @AuthenticationPrincipal User user) {
        CallerContext ctx = rootOnly(user);
        CenterHoliday saved = service.add(ctx.rootId(), request.date(), request.name(), user.getId());
        return new HolidayDto(saved.getId(), saved.getHolidayDate(), saved.getName(),
                service.affectedSessionIds(ctx.rootId(), saved.getHolidayDate()));
    }

    @Operation(summary = "Remove a holiday; refuses while scheduled sessions still fall on it unless force=true")
    @DeleteMapping("/{id}")
    @PreAuthorize(WRITE)
    public ResponseEntity<?> remove(@PathVariable Integer id,
                                    @RequestParam(defaultValue = "false") boolean force,
                                    @AuthenticationPrincipal User user) {
        CallerContext ctx = rootOnly(user);
        CenterHoliday holiday = service.get(ctx.rootId(), id);
        if (!force) {
            List<Integer> affected = service.affectedSessionIds(ctx.rootId(), holiday.getHolidayDate());
            if (!affected.isEmpty()) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                        "errorCode", "HOLIDAY_HAS_SCHEDULED_SESSIONS",
                        "message", "Scheduled sessions still fall on this holiday. Move or cancel them, or retry with force=true.",
                        "affectedSessionIds", affected));
            }
        }
        service.remove(ctx.rootId(), id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "National holiday suggestions for a country and year; check them against the official announcement")
    @GetMapping("/suggestions")
    @PreAuthorize(READ)
    public List<HolidayCalendarService.Suggestion> suggestions(@RequestParam(defaultValue = "VN") String country,
                                                               @RequestParam int year) {
        return service.suggestions(country, year);
    }

    @Operation(summary = "Add the suggested national holidays that the center does not have yet")
    @PostMapping("/apply-suggestions")
    @PreAuthorize(WRITE)
    public Map<String, Object> apply(@RequestParam(defaultValue = "VN") String country, @RequestParam int year,
                                     @AuthenticationPrincipal User user) {
        int added = service.applySuggestions(rootOnly(user).rootId(), country, year, user.getId());
        return Map.of("added", added);
    }

    private CallerContext rootOnly(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isRootNode()) {
            throw new ForbiddenException("Holidays are managed by the center, not by a branch.");
        }
        return ctx;
    }
}
