package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.VoiceNoteResponses.Draft;

public interface VoiceNoteService {
    Draft draft(Integer rootId, Integer teacherId, Integer scheduleId, String transcript);
}
