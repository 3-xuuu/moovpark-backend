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
        return summaries(meetingRepository.findByClassIdOrderByMeetingAtDesc(classId), viewerUserId);
    }

    /**
     * Bản batch của {@link #toSummary}, giữ thứ tự đầu vào: đếm RSVP, "tôi có đi không" và tên GV
     * mỗi loại 1 câu cho cả danh sách thay vì 2–3 câu mỗi lịch
     * (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.8).
     */
    public List<MeetingSummary> summaries(List<ClassMeeting> meetings, Integer viewerUserId) {
        if (meetings.isEmpty()) return List.of();
        List<Integer> ids = meetings.stream().map(ClassMeeting::getId).distinct().toList();
        java.util.Map<Integer, Long> going = new java.util.HashMap<>();
        for (Object[] row : rsvpRepository.countGroupedByMeetingIdIn(ids)) {
            going.put((Integer) row[0], ((Number) row[1]).longValue());
        }
        java.util.Set<Integer> mine = viewerUserId == null ? java.util.Set.of()
                : new java.util.HashSet<>(rsvpRepository.findMeetingIdsByUserIdAndMeetingIdIn(viewerUserId, ids));
        java.util.Map<Integer, String> teacherNames = new java.util.HashMap<>();
        List<Integer> teacherIds = meetings.stream().map(ClassMeeting::getTeacherId)
                .filter(java.util.Objects::nonNull).distinct().toList();
        for (var t : teacherRepository.findAllById(teacherIds)) {
            if (t.getFullName() != null) teacherNames.put(t.getId(), t.getFullName());
        }
        return meetings.stream()
                .map(m -> new MeetingSummary(
                        m.getId(), m.getClassId(), m.getTitle(), m.getDescription(), m.getLocation(),
                        m.getMeetingAt(),
                        m.getTeacherId() == null ? "" : teacherNames.getOrDefault(m.getTeacherId(), ""),
                        going.getOrDefault(m.getId(), 0L), mine.contains(m.getId())))
                .toList();
    }

    /** {@link #summaries} theo id lịch họp (bỏ qua id không tồn tại) — cho thẻ lịch trong lịch sử chat. */
    public java.util.Map<Integer, MeetingSummary> summariesByIds(java.util.Collection<Integer> meetingIds,
                                                                 Integer viewerUserId) {
        List<Integer> ids = meetingIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return java.util.Map.of();
        java.util.Map<Integer, MeetingSummary> out = new java.util.HashMap<>();
        for (MeetingSummary s : summaries(meetingRepository.findAllById(ids), viewerUserId)) out.put(s.id(), s);
        return out;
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
        java.util.Map<Integer, String> names = userNames(rsvps.stream().map(ClassMeetingRsvp::getUserId).toList());
        List<MeetingAttendee> people = rsvps.stream()
                .map(r -> new MeetingAttendee(r.getUserId(), names.getOrDefault(r.getUserId(), "Unknown"), r.getCreatedAt()))
                .toList();
        return new MeetingAttendees(meetingId, people.size(), people);
    }

    @Transactional(readOnly = true)
    public MeetingBrief brief(Integer meetingId) {
        ClassMeeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("Meeting not found."));
        var enrolled = studentClassRepository.findByClassIdWithStudent(meeting.getClassId()).stream()
                .filter(sc -> !sc.isWithdrawn())
                .toList();
        // Hồ sơ APPROVED mới nhất của mỗi học sinh — 1 câu cho cả lớp (trước: 1 câu mỗi học sinh).
        // Danh sách đã sắp approvedAt DESC → putIfAbsent giữ bản đầu tiên = bản findFirst() cũ.
        java.util.Map<Integer, com.moovpark.moovparkbackend.models.StudentGrowthProfile> latestApproved = new java.util.HashMap<>();
        List<Integer> studentIds = enrolled.stream().map(sc -> sc.getStudent().getId()).distinct().toList();
        if (!studentIds.isEmpty()) {
            for (var gp : growthProfileRepository.findByStudentIdInAndStatusOrderByApprovedAtDesc(studentIds, "APPROVED")) {
                latestApproved.putIfAbsent(gp.getStudentId(), gp);
            }
        }
        List<StudentBrief> students = enrolled.stream()
                .map(sc -> {
                    var student = sc.getStudent();
                    var profile = latestApproved.get(student.getId());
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

    /**
     * Tên hiển thị theo User.id (GV trước, rồi phụ huynh); không có trong map = "Unknown".
     * Bản batch: 2 câu cho cả danh sách RSVP thay vì 1–2 câu mỗi người.
     */
    private java.util.Map<Integer, String> userNames(List<Integer> userIds) {
        List<Integer> ids = userIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
        java.util.Map<Integer, String> names = new java.util.HashMap<>();
        if (ids.isEmpty()) return names;
        for (var t : teacherRepository.findByUserIdInOrderByIdAsc(ids)) {
            if (t.getFullName() != null) names.putIfAbsent(t.getUserId(), t.getFullName());
        }
        List<Integer> rest = ids.stream().filter(id -> !names.containsKey(id)).toList();
        if (!rest.isEmpty()) {
            for (var p : parentRepository.findByUserIdInOrderByIdAsc(rest)) {
                if (p.getFullName() != null) names.putIfAbsent(p.getUserId(), p.getFullName());
            }
        }
        return names;
    }
}
