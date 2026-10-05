package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class VoiceNoteRequests {
    private VoiceNoteRequests() {}
    public record Draft(@NotNull Integer scheduleId, @NotBlank @Size(max = 4000) String transcript) {}
}
