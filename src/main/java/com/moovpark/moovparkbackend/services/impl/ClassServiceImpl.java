package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.ClassCreateRequest;
import com.moovpark.moovparkbackend.dto.response.ClassResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.services.ClassService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * ClassService — CRUD cho lớp học.
 * Story-telling: mỗi method public đọc như 1 câu chuyện ngắn gọn,
 * chi tiết mapping nằm trong private helpers.
 */
@Service
@RequiredArgsConstructor
public class ClassServiceImpl implements ClassService {

    private final ClassRepository classRepository;
    private final StudentClassRepository studentClassRepository;

    @Override
    @Transactional(readOnly = true)
    public List<ClassResponse.ClassSummary> listClasses(Integer partnerId) {
        return classRepository.findByPartnerIdWithTeacher(partnerId)
                .stream()
                .map(this::toSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ClassResponse.ClassDetail getClass(Integer classId, Integer partnerId) {
        var clazz = findOwnedClass(classId, partnerId);
        var students = studentClassRepository.findByClassId(classId)
                .stream()
                .map(sc -> new ClassResponse.StudentInClass(
                        sc.getStudentId(),
                        sc.getStudent() != null ? sc.getStudent().getFullName() : null,
                        sc.isWithdrawn(),
                        sc.getRegistrationDate()
                ))
                .toList();

        return new ClassResponse.ClassDetail(
                clazz.getId(),
                clazz.getClassName(),
                clazz.getNote(),
                clazz.getCapacity(),
                clazz.getTeacherId(),
                clazz.getTeacher() != null ? clazz.getTeacher().getFullName() : null,
                clazz.getPartnerId(),
                students,
                clazz.getCreatedAt()
        );
    }

    @Override
    @Transactional
    public ClassResponse.ClassSummary createClass(ClassCreateRequest request, Integer partnerId) {
        guardDuplicateClassName(request.className(), partnerId);

        var clazz = ClassEntity.builder()
                .partnerId(partnerId)
                .className(request.className())
                .note(request.note())
                .capacity(request.capacity())
                .teacherId(request.teacherId())
                .build();

        return toSummary(classRepository.save(clazz));
    }

    @Override
    @Transactional
    public ClassResponse.ClassSummary updateClass(Integer classId, ClassCreateRequest request, Integer partnerId) {
        var clazz = findOwnedClass(classId, partnerId);

        // WHY: Chỉ check duplicate nếu tên thực sự thay đổi
        if (!clazz.getClassName().equals(request.className())) {
            guardDuplicateClassName(request.className(), partnerId);
        }

        clazz.setClassName(request.className());
        clazz.setNote(request.note());
        clazz.setCapacity(request.capacity());
        clazz.setTeacherId(request.teacherId());

        return toSummary(classRepository.save(clazz));
    }

    @Override
    @Transactional
    public void deleteClass(Integer classId, Integer partnerId) {
        var clazz = findOwnedClass(classId, partnerId);
        classRepository.delete(clazz);
    }

    // ──────────────────── Private helpers ────────────────────

    private ClassEntity findOwnedClass(Integer classId, Integer partnerId) {
        return classRepository.findByIdAndPartnerId(classId, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));
    }

    private void guardDuplicateClassName(String className, Integer partnerId) {
        if (classRepository.existsByClassNameAndPartnerId(className, partnerId)) {
            throw new BusinessException("A class with name '%s' already exists.".formatted(className));
        }
    }

    private ClassResponse.ClassSummary toSummary(ClassEntity c) {
        int studentCount = studentClassRepository.countActiveByClassId(c.getId());
        return new ClassResponse.ClassSummary(
                c.getId(),
                c.getClassName(),
                c.getNote(),
                c.getCapacity(),
                studentCount,
                c.getTeacher() != null ? c.getTeacher().getFullName() : null,
                c.getCreatedAt()
        );
    }
}
