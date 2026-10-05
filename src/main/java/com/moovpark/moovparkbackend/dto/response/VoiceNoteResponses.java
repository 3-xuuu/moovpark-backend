package com.moovpark.moovparkbackend.dto.response;

import java.util.List;

public final class VoiceNoteResponses {
    private VoiceNoteResponses() {}
    public record Draft(Integer scheduleId, String transcript, List<Item> notes) {}
    public record Item(Integer studentId, String studentName, String note) {}
}
