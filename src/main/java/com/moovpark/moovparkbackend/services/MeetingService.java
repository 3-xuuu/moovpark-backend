package com.moovpark.moovparkbackend.services;

import java.time.LocalDateTime;

public interface MeetingService {
    String scheduleMeeting(String topic, LocalDateTime startTime, int durationMinutes,
                                  boolean hostVideo, boolean participantVideo);

}
