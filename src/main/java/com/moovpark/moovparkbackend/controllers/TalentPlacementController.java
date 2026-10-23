package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.talentwallet.TalentPlacementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Gia sư tuyển qua Talent đang được giao lớp (placement — căn cứ tính phí ví): xem và kết thúc hợp tác. Chỉ chủ trung tâm gốc,
 * cùng quyền với ví phí Talent.
 */
@RestController
@RequestMapping("/api/partner/talent-placements")
@RequiredArgsConstructor
@Tag(name = "Talent placements", description = "Tutors hired through Talent and assigned to classes")
public class TalentPlacementController {

    private final TalentPlacementService placements;
    private final CallerContextService callerContextService;

    @Operation(summary = "Placements of the center, newest first")
    @GetMapping
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public List<TalentPlacementService.PlacementRow> list(@AuthenticationPrincipal User user) {
        return placements.list(rootOf(user));
    }

    @Operation(summary = "End the collaboration: stop the fee and unassign the tutor from the class's upcoming sessions")
    @PostMapping("/{id}/end")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public Map<String, Object> end(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        var ended = placements.end(rootOf(user), id);
        return Map.of("id", ended.getId(), "endedAt", ended.getEndedAt());
    }

    private Integer rootOf(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isOwner() || !ctx.isRootNode()) {
            throw new ForbiddenException("Only the center owner can manage Talent placements.");
        }
        return ctx.rootId();
    }
}
