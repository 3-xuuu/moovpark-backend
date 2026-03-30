package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.MoovPassResponses.CheckInResult;

public interface MoovPassService {
    CheckInResult checkIn(String keyCode, Integer staffId, Integer classId);

}
