package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.ClassMeetingRequests.CreateMeetingRequest;
import com.moovpark.moovparkbackend.dto.response.ClassMeetingResponses.*;
import com.moovpark.moovparkbackend.models.ClassMeeting;
import com.moovpark.moovparkbackend.models.ClassMeetingRsvp;
import com.moovpark.moovparkbackend.repositories.ClassMeetingRepository;
import com.moovpark.moovparkbackend.repositories.ClassMeetingRsvpRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * ClassMeetingService — CRUD lịch họp lớp + RSVP.
 * <p>Chỉ lo dữ liệu; việc nhúng card vào chat lớp + broadcast/push do
 * {@code ChatController} đảm nhiệm (tái dùng helper chat sẵn có).</p>
 */
@Service
@RequiredArgsConstructor
public class ClassMeetingService {

    private final ClassMeetingRepository meetingRepository;
    private final ClassMeetingRsvpRepository rsvpRepository;
    private final TeacherRepository teacherRepository;
    private final ParentRepository parentRepository;
    private final com.moovpark.moovparkbackend.repositories.StudentClassRepository studentClassRepository;
    private final com.moovpark.moovparkbackend.repositories.StudentGrowthProfileRepository growthProfileRepository;

    /**
     * Tạo lịch. {@code teacherUserId} = User.id của GV (từ JWT/param); lưu
     * {@code teacher_id} = Teacher.id. Trả entity đã lưu để controller nhúng card.
     */
    @Transactional
    public ClassMeeting create(Integer classId, Integer teacherUserId, Integer partnerId, CreateMeetingRequest req) {
        Integer teacherId = teacherRepository.findByUserId(teacherUserId)
                .map(t -> t.getId())
                .orElse(null);
        ClassMeeting m = ClassMeeting.builder()
                .classId(classId)
                .teacherId(teacherId)
                .partnerId(partnerId)
                .title(req.title().strip())
                .description(req.description())
                .location(req.location())
                .meetingAt(req.meetingAt())
                .build();
        return meetingRepository.save(m);
    }

    public ClassMeeting find(Integer meetingId) {
        return meetingRepository.findById(meetingId).orElse(null);
    }

    /** Lịch của lớp cho 1 người xem (kèm goingCount + iAmGoing của người đó). */
    public List<MeetingSummary> list(Integer classId, Integer viewerUserId) {
        return meetingRepository.findByClassIdOrderByMeetingAtDesc(classId).stream()
                .map(m -> toSummary(m, viewerUserId))
                .toList();
    }

    public MeetingSummary toSummary(ClassMeeting m, Integer viewerUserId) {
        long going = rsvpRepository.countByMeetingId(m.getId());
        boolean iAmGoing = viewerUserId != null
                && rsvpRepository.existsByMeetingIdAndUserId(m.getId(), viewerUserId);
        return new MeetingSummary(
                m.getId(), m.getClassId(), m.getTitle(), m.getDescription(), m.getLocation(),
                m.getMeetingAt(), teacherName(m.getTeacherId()), going, iAmGoing);
    }

    /** RSVP idempotent — có sẵn thì giữ nguyên. */
    @Transactional
    public void rsvp(Integer meetingId, Integer userId) {
        if (rsvpRepository.existsByMeetingIdAndUserId(meetingId, userId)) return;
        rsvpRepository.save(ClassMeetingRsvp.builder().meetingId(meetingId).userId(userId).build());
    }

    /** Huỷ RSVP — idempotent. */
    @Transactional
    public void unrsvp(Integer meetingId, Integer userId) {
        rsvpRepository.findByMeetingIdAndUserId(meetingId, userId)
                .ifPresent(rsvpRepository::delete);
    }

    /** Danh sách ai sẽ đi — GV xem. */
    public MeetingAttendees attendees(Integer meetingId) {
        List<ClassMeetingRsvp> rsvps = rsvpRepository.findByMeetingId(meetingId);
        List<MeetingAttendee> people = rsvps.stream()
                .map(r -> new MeetingAttendee(r.getUserId(), userName(r.getUserId()), r.getCreatedAt()))
                .toList();
        return new MeetingAttendees(meetingId, people.size(), people);
    }

    @Transactional(readOnly = true)
    public MeetingBrief brief(Integer meetingId) {
        ClassMeeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("Meeting not found."));
        List<StudentBrief> students = studentClassRepository.findByClassIdWithStudent(meeting.getClassId()).stream()
                .filter(sc -> !sc.isWithdrawn())
                .map(sc -> {
                    var student = sc.getStudent();
                    var profile = growthProfileRepository.findByStudentIdAndStatusOrderByApprovedAtDesc(student.getId(), "APPROVED")
                            .stream().findFirst().orElse(null);
                    if (profile == null) return new StudentBrief(student.getId(), student.getFullName(), false, List.of(), null);
                    List<String> highlights = profile.getSkillInsights().stream()
                            .filter(item -> "UP".equalsIgnoreCase(item.getDirection()) || "GOOD".equalsIgnoreCase(item.getDirection()))
                            .map(com.moovpark.moovparkbackend.models.StudentGrowthProfile.SkillInsight::getNarrative)
                            .filter(text -> text != null && !text.isBlank()).limit(2).toList();
                    if (highlights.isEmpty()) highlights = List.of(profile.getOverview());
                    String discussion = profile.getSkillInsights().stream()
                            .filter(item -> "DOWN".equalsIgnoreCase(item.getDirection()) || "WATCH".equalsIgnoreCase(item.getDirection()))
                            .map(com.moovpark.moovparkbackend.models.StudentGrowthProfile.SkillInsight::getNarrative)
                            .filter(text -> text != null && !text.isBlank()).findFirst()
                            .orElseGet(() -> profile.getParentTips().stream().findFirst().orElse(profile.getOverview()));
                    return new StudentBrief(student.getId(), student.getFullName(), true, highlights, discussion);
                }).toList();
        return new MeetingBrief(meetingId, meeting.getClassId(), students);
    }

    /** Tên GV theo Teacher.id. */
    private String teacherName(Integer teacherId) {
        if (teacherId == null) return "";
        return teacherRepository.findById(teacherId).map(t -> t.getFullName()).orElse("");
    }

    /** Tên hiển thị theo User.id (GV hoặc phụ huynh). */
    private String userName(Integer userId) {
        return teacherRepository.findByUserId(userId).map(t -> t.getFullName())
                .or(() -> parentRepository.findByUserId(userId).map(p -> p.getFullName()))
                .orElse("Unknown");
    }
}
