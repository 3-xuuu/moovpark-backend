package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.MoovPassScanLog;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassScanLogRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public interface DashboardService {
    DashboardData getDashboardData(Integer partnerId,
                                          LocalDateTime fromDate, LocalDateTime toDate,
                                          Integer staffId);

}
