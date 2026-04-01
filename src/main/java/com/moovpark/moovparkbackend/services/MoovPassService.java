package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.MoovPassResponses;
import com.moovpark.moovparkbackend.dto.response.MoovPassResponses.CheckInResult;

import java.util.List;

public interface MoovPassService {
    CheckInResult checkIn(String keyCode, Integer staffId, Integer classId);


    List<MoovPassResponses.ClassDto> getClassesForStaff(Integer staffId);

    MoovPassResponses.TodayHistoryResponse getTodayCheckInHistory(Integer staffId);
}
