package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.AdminResponses;
import java.time.LocalDateTime;

public interface DashboardService {
    AdminResponses.PartnerDashboardData getDashboardData(Integer partnerId,
                                          LocalDateTime fromDate, LocalDateTime toDate,
                                          Integer staffId);

}
