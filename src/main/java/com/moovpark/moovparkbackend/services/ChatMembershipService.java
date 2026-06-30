package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * ChatMembershipService — nguồn chân lý kiểm tra quyền vào group chat lớp.
 * <p>Dùng chung bởi {@code ChatController} (guard REST) và
 * {@code ChatChannelInterceptor} (guard WS subscribe/send) để không lệch logic.</p>
 */
@Service
@RequiredArgsConstructor
public class ChatMembershipService {

    public static final String CLASS_ROOM_PREFIX = "class_";

    private final TeacherRepository teacherRepository;
    private final ParentRepository parentRepository;
    private final ClassRepository classRepository;
    private final StudentRepository studentRepository;
    private final StudentClassRepository studentClassRepository;

    public boolean isClassRoom(String room) {
        return room != null && room.startsWith(CLASS_ROOM_PREFIX);
    }

    /** Parse classId từ room "class_<id>". Null nếu sai format. */
    public Integer parseClassId(String room) {
        if (!isClassRoom(room)) return null;
        try {
            return Integer.parseInt(room.substring(CLASS_ROOM_PREFIX.length()));
        } catch (NumberFormatException | IndexOutOfBoundsException e) {
            return null;
        }
    }

    /**
     * GV của lớp HOẶC phụ huynh có con đang học trong lớp → được vào group.
     *
     * <p>WHY phụ huynh check qua CON (Student.parentId + student_classes) chứ
     * không qua bảng {@code parent_classes}: bảng đó không được code nào ghi
     * (luôn rỗng). Enrollment thực = student → student_classes.</p>
     */
    public boolean isClassMember(Integer userId, Integer classId) {
        if (userId == null || classId == null) return false;

        if (isClassTeacher(userId, classId)) return true;

        return parentRepository.findByUserId(userId)
                .map(p -> classIdsOfParent(p.getId()).contains(classId))
                .orElse(false);
    }

    /**
     * userId là GV phụ trách lớp classId.
     *
     * <p>WHY tách riêng: group chat lớp chỉ cho GV GỬI tin; phụ huynh chỉ ĐỌC.
     * Guard send (REST + WS) gọi method này; guard subscribe/đọc vẫn dùng
     * {@link #isClassMember} để phụ huynh xem được.</p>
     */
    public boolean isClassTeacher(Integer userId, Integer classId) {
        if (userId == null || classId == null) return false;
        return teacherRepository.findByUserId(userId)
                .flatMap(t -> classRepository.findById(classId)
                        .map(c -> c.getTeacherId() != null && c.getTeacherId().equals(t.getId())))
                .orElse(false);
    }

    /** ClassId các lớp con (đang học) của 1 phụ huynh — qua Student.parentId + student_classes. */
    public List<Integer> classIdsOfParent(Integer parentId) {
        List<Integer> studentIds = studentRepository.findByParentId(parentId).stream()
                .map(s -> s.getId())
                .toList();
        if (studentIds.isEmpty()) return List.of();
        return studentClassRepository.findActiveClassIdsByStudentIdIn(studentIds);
    }

    /**
     * userId mọi thành viên 1 lớp = GV của lớp + phụ huynh các HS trong lớp.
     * Dùng để push realtime "có tin mới" cho từng thành viên group.
     */
    public List<Integer> classMemberUserIds(Integer classId) {
        java.util.LinkedHashSet<Integer> userIds = new java.util.LinkedHashSet<>();

        classRepository.findById(classId).ifPresent(c -> {
            if (c.getTeacherId() != null) {
                teacherRepository.findById(c.getTeacherId())
                        .map(t -> t.getUserId()).ifPresent(uid -> { if (uid != null) userIds.add(uid); });
            }
        });

        List<Integer> studentIds = studentClassRepository.findByClassId(classId).stream()
                .filter(sc -> !sc.isWithdrawn())
                .map(sc -> sc.getStudentId())
                .toList();
        if (!studentIds.isEmpty()) {
            List<Integer> parentIds = studentRepository.findAllById(studentIds).stream()
                    .map(s -> s.getParentId())
                    .filter(java.util.Objects::nonNull)
                    .distinct()
                    .toList();
            parentRepository.findAllById(parentIds).forEach(p -> {
                if (p.getUserId() != null) userIds.add(p.getUserId());
            });
        }
        return List.copyOf(userIds);
    }
}
