package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

public final class PickupResponses {
    private PickupResponses() {}

    public record PersonDto(Integer id, String fullName, String relationship, String phone, String photoUrl) {}

    /**
     * @param listRequired học viên thuộc độ tuổi bắt buộc có danh sách người đón (Q24)
     * @param listMissing  {@code listRequired} mà chưa có người nào trong danh sách
     */
    public record StatusDto(Integer studentId, List<PersonDto> persons, String restrictionNote,
                            boolean listRequired, boolean listMissing) {}

    public record PickupDto(Integer id, Integer studentId, Integer classId, Integer scheduleId, Integer personId,
                            String pickedUpByName, String relationship, boolean listed, String note,
                            LocalDateTime pickedUpAt) {}

    /** {@code restrictionNote} nhắc nhân viên ngay khi ghi nhận để đối chiếu hạn chế của bé. */
    public record RecordResult(PickupDto pickup, String restrictionNote, boolean listRequired, boolean listMissing) {}
}
