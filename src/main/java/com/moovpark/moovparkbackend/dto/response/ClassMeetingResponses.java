package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Response DTOs cho lịch họp lớp (ClassMeeting).
 */
public class ClassMeetingResponses {

    /** 1 dòng lịch — dùng cả trong list tab lịch lẫn card chat. */
    public record MeetingSummary(
            Integer id,
            Integer classId,
            String title,
            String description,
            String location,
            LocalDateTime meetingAt,
            String createdByName,
            long goingCount,
            boolean iAmGoing
    ) {}

    /** 1 người đã RSVP — GV xem "ai sẽ đi". */
    public record MeetingAttendee(
            Integer userId,
            String name,
            LocalDateTime rsvpAt
    ) {}

    /** Danh sách RSVP của 1 meeting. */
    public record MeetingAttendees(
            Integer meetingId,
            long goingCount,
            List<MeetingAttendee> attendees
    ) {}

    public record MeetingBrief(Integer meetingId, Integer classId, List<StudentBrief> students) {}

    public record StudentBrief(Integer studentId, String studentName, boolean ready,
                               List<String> highlights, String discussionPoint) {}
}
