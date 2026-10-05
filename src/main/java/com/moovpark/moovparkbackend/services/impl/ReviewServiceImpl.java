package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.ReviewResponses.*;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Review;
import com.moovpark.moovparkbackend.models.enums.ReviewTargetType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.ReviewService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * ReviewServiceImpl — upsert + list/aggregate review.
 *
 * <p>Guard enrollment: chong PH danh gia target ma con KHONG hoc (mirror logic
 * fix bug assignment submit). SESSION/CLASS check {@code student_classes};
 * TEACHER check giao lop GV ∩ lop con.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReviewServiceImpl implements ReviewService {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM");

    private final ReviewRepository reviewRepository;
    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final TeacherRepository teacherRepository;
    private final ClassRepository classRepository;
    private final ClassScheduleRepository scheduleRepository;
    private final StudentClassRepository studentClassRepository;
    private final PartnerRepository partnerRepository;

    @Override
    @Transactional
    public ReviewItem submit(Integer parentId, Integer studentId, ReviewTargetType targetType,
                             Integer targetId, int rating, String comment, Integer partnerId) {
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5.");
        }
        // Con phai thuoc parent (chong gan review cho con nguoi khac).
        var student = studentRepository.findById(studentId)
                .orElseThrow(() -> new IllegalArgumentException("Student not found."));
        if (student.getParentId() == null || !student.getParentId().equals(parentId)) {
            throw new IllegalArgumentException("The student does not belong to this parent.");
        }
        // Con phai HOC target moi duoc danh gia.
        if (!studentLearnsTarget(studentId, targetType, targetId)) {
            throw new IllegalArgumentException("The student is not enrolled in the item being reviewed.");
        }

        String normComment = (comment == null || comment.isBlank()) ? null : comment.trim();

        // Upsert: 1 con / 1 target = 1 review (sua duoc).
        Integer branchId = resolveBranch(targetType, targetId);
        Integer rootPartnerId = resolveRootPartnerId(branchId);
        Review r = reviewRepository
                .findByParentIdAndStudentIdAndTargetTypeAndTargetId(parentId, studentId, targetType, targetId)
                .orElseGet(() -> Review.builder()
                        .parentId(parentId).studentId(studentId)
                        .targetType(targetType).targetId(targetId)
                        .partnerId(rootPartnerId)
                        .build());
        r.setRating(rating);
        r.setComment(normComment);
        // Tenant scope luôn suy ra từ target đã qua enrollment guard; không tin
        // partnerId do mobile client gửi lên.
        r.setPartnerId(rootPartnerId);
        // branch_id = partner so huu target → admin zone con thay review cua minh.
        r.setBranchId(branchId);
        reviewRepository.save(r);
        return toItem(r, new HashCaches());
    }

    @Override
    @Transactional(readOnly = true)
    public MyReview getMine(Integer parentId, Integer studentId, ReviewTargetType targetType, Integer targetId) {
        return reviewRepository
                .findByParentIdAndStudentIdAndTargetTypeAndTargetId(parentId, studentId, targetType, targetId)
                .map(r -> new MyReview(r.getId(), r.getRating(), r.getComment()))
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public ReviewList forTarget(ReviewTargetType targetType, Integer targetId) {
        List<Review> rows = reviewRepository.findByTargetTypeAndTargetIdOrderByCreatedAtDesc(targetType, targetId);
        return toList(rows);
    }

    @Override
    @Transactional(readOnly = true)
    public ReviewList forTeacher(Integer teacherId) {
        List<Integer> classIds = classRepository.findByTeacherId(teacherId).stream()
                .map(c -> c.getId()).distinct().toList();
        List<Integer> scheduleIds = scheduleRepository.findIdsByTeacherId(teacherId);

        List<Review> rows = new ArrayList<>(
                reviewRepository.findByTargetTypeAndTargetIdOrderByCreatedAtDesc(ReviewTargetType.TEACHER, teacherId));
        if (!classIds.isEmpty()) {
            rows.addAll(reviewRepository.findByTargetTypeAndTargetIdInOrderByCreatedAtDesc(ReviewTargetType.CLASS, classIds));
        }
        if (!scheduleIds.isEmpty()) {
            rows.addAll(reviewRepository.findByTargetTypeAndTargetIdInOrderByCreatedAtDesc(ReviewTargetType.SESSION, scheduleIds));
        }
        rows.sort((a, b) -> {
            var ca = a.getCreatedAt();
            var cb = b.getCreatedAt();
            if (ca == null && cb == null) return 0;
            if (ca == null) return 1;
            if (cb == null) return -1;
            return cb.compareTo(ca);
        });
        return toList(rows);
    }

    @Override
    @Transactional(readOnly = true)
    public ReviewList forPartner(Integer partnerId) {
        // Root admin: partner_id = root → thấy hết. Zone admin: branch_id = zone → thấy của mình.
        return toList(reviewRepository.findVisibleToPartner(partnerId));
    }

    // ──────────────────── Guard ────────────────────

    /** Partner sở hữu target (zone/leaf) — null nếu không resolve được. */
    private Integer resolveBranch(ReviewTargetType type, Integer targetId) {
        switch (type) {
            case CLASS:
                return classRepository.findById(targetId).map(c -> c.getPartnerId()).orElse(null);
            case SESSION:
                return scheduleRepository.findById(targetId).map(cs -> cs.getPartnerId()).orElse(null);
            case TEACHER:
                // GV chỉ tồn tại ở root (rootTenantId) → review cấp GV thuộc root.
                return teacherRepository.findById(targetId).map(t -> t.getRootTenantId()).orElse(null);
            default:
                return null;
        }
    }

    private Integer resolveRootPartnerId(Integer branchId) {
        if (branchId == null) {
            throw new IllegalArgumentException("Could not determine the center of the reviewed content.");
        }
        return partnerRepository.findById(branchId)
                .map(p -> p.getParentId() != null ? p.getParentId() : p.getId())
                .orElseThrow(() -> new IllegalArgumentException("Center of the reviewed content not found."));
    }

    private boolean studentLearnsTarget(Integer studentId, ReviewTargetType type, Integer targetId) {
        switch (type) {
            case CLASS:
                return studentClassRepository.existsByStudentIdAndClassId(studentId, targetId);
            case SESSION: {
                ClassSchedule cs = scheduleRepository.findById(targetId).orElse(null);
                return cs != null && cs.getClassId() != null
                        && studentClassRepository.existsByStudentIdAndClassId(studentId, cs.getClassId());
            }
            case TEACHER: {
                List<Integer> studentClassIds = studentClassRepository.findByStudentId(studentId).stream()
                        .map(sc -> sc.getClassId()).toList();
                if (studentClassIds.isEmpty()) return false;
                // Giáo viên chủ nhiệm lớp, HOẶC giáo viên được xếp dạy một buổi của lớp (dạy thay / đổi GV từng buổi qua
                // ScheduleServiceImpl.updateSchedule) — màn Đánh giá của phụ huynh liệt kê GV theo lịch từng buổi.
                return classRepository.findByTeacherId(targetId).stream()
                        .anyMatch(c -> studentClassIds.contains(c.getId()))
                        || scheduleRepository.existsByTeacherIdAndClassIdIn(targetId, studentClassIds);
            }
            default:
                return false;
        }
    }

    // ──────────────────── Mapping ────────────────────

    /**
     * Cache ten trong 1 lan map list de tranh N+1. Nhãn KHÔNG có chữ (không "Buổi" / "Lớp" / "GV"): app đã hiện loại đối
     * tượng bằng nhãn dịch riêng, nên ở đây chỉ còn tên / ngày / mã — dùng được ở mọi ngôn ngữ.
     */
    private final class HashCaches {
        final Map<Integer, String> studentNames = new java.util.HashMap<>();
        final Map<Integer, String> parentNames = new java.util.HashMap<>();
        final Map<Integer, String> classNames = new java.util.HashMap<>();
        final Map<Integer, String> teacherNames = new java.util.HashMap<>();
        final Map<Integer, String> sessionLabels = new java.util.HashMap<>();

        String studentName(Integer id) {
            return studentNames.computeIfAbsent(id, k ->
                    studentRepository.findById(k).map(s -> s.getFullName()).orElse("—"));
        }
        String parentName(Integer id) {
            return parentNames.computeIfAbsent(id, k ->
                    parentRepository.findById(k).map(p -> p.getFullName()).orElse("—"));
        }
        String classLabel(Integer id) {
            return classNames.computeIfAbsent(id, k ->
                    classRepository.findById(k).map(c -> c.getClassName()).orElse("#" + k));
        }
        String teacherLabel(Integer id) {
            return teacherNames.computeIfAbsent(id, k ->
                    teacherRepository.findById(k).map(t -> t.getFullName()).orElse("#" + k));
        }
        String sessionLabel(Integer id) {
            return sessionLabels.computeIfAbsent(id, k ->
                    scheduleRepository.findById(k)
                            .map(cs -> cs.getDate() != null ? cs.getDate().format(DMY) : "#" + k)
                            .orElse("#" + k));
        }
    }

    private ReviewList toList(List<Review> rows) {
        HashCaches cache = new HashCaches();
        List<ReviewItem> items = rows.stream().map(r -> toItem(r, cache)).toList();
        long count = items.size();
        double avg = count == 0 ? 0.0
                : Math.round((items.stream().mapToInt(ReviewItem::rating).sum() / (double) count) * 10) / 10.0;
        return new ReviewList(new ReviewSummary(avg, count), items);
    }

    private ReviewItem toItem(Review r, HashCaches cache) {
        String label = switch (r.getTargetType()) {
            case CLASS -> cache.classLabel(r.getTargetId());
            case TEACHER -> cache.teacherLabel(r.getTargetId());
            case SESSION -> cache.sessionLabel(r.getTargetId());
        };
        return new ReviewItem(
                r.getId(),
                r.getTargetType(),
                r.getTargetId(),
                label,
                r.getRating(),
                r.getComment(),
                cache.studentName(r.getStudentId()),
                cache.parentName(r.getParentId()),
                r.getCreatedAt()
        );
    }
}
