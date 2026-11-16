package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.StatisticsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** TC-H-01: bộ lọc chi nhánh của dashboard phải đổi phạm vi thống kê, nhưng không vượt phạm vi của người gọi. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StatisticsBranchScopeTest {

    @Mock StatisticsService statisticsService;
    @Mock CallerContextService callerContextService;
    @InjectMocks StatisticsController controller;

    private final User user = User.builder().id(1).username("owner").password("x").build();
    private final CallerContext ctx = org.mockito.Mockito.mock(CallerContext.class);
    private final LocalDate from = LocalDate.of(2026, 10, 1);
    private final LocalDate to = LocalDate.of(2026, 11, 1);

    @BeforeEach
    void setUp() {
        when(callerContextService.resolve(user)).thenReturn(ctx);
        when(ctx.partnerId()).thenReturn(56);
        when(callerContextService.requireNodeInScope(ctx, null)).thenReturn(56);
        when(callerContextService.requireNodeInScope(ctx, 72)).thenReturn(72);
        when(callerContextService.requireNodeInScope(ctx, 999)).thenThrow(new ForbiddenException("outside scope"));
    }

    @Test
    void chosenBranchInsideScopeIsUsed() {
        controller.getCenterDashboard(72, from, to, user);
        verify(statisticsService).getCenterDashboard(72, from, to);
    }

    @Test
    void noBranchMeansTheCallersOwnNode() {
        controller.getCenterDashboard(null, from, to, user);
        verify(statisticsService).getCenterDashboard(56, from, to);
    }

    @Test
    void branchOutsideScopeIsForbidden() {
        assertThrows(ForbiddenException.class, () -> controller.getCenterDashboard(999, from, to, user));
    }
}
