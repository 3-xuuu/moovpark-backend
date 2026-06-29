package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ParentClassRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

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
    private final ParentClassRepository parentClassRepository;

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

    /** GV của lớp HOẶC phụ huynh (chưa rút) trong lớp → được vào group. */
    public boolean isClassMember(Integer userId, Integer classId) {
        if (userId == null || classId == null) return false;

        boolean isTeacher = teacherRepository.findByUserId(userId)
                .flatMap(t -> classRepository.findById(classId)
                        .map(c -> c.getTeacherId() != null && c.getTeacherId().equals(t.getId())))
                .orElse(false);
        if (isTeacher) return true;

        return parentRepository.findByUserId(userId)
                .map(p -> parentClassRepository.existsByParentIdAndClassIdAndIsWithdrawnFalse(p.getId(), classId))
                .orElse(false);
    }
}
