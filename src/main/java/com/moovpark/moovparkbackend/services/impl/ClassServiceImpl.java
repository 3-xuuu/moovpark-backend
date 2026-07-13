package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.ClassCreateRequest;
import com.moovpark.moovparkbackend.dto.response.ClassResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.services.ClassService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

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
    private final PlanQuotaValidator quotaValidator;

    /**
     * WHY batch resolve studentCount truoc khi map?
     *   → toSummary() cu goi countActiveByClassId() per row → N+1 (50 class = 50 query).
     *   → Gio: 1 query findByPartnerIdWithTeacher + 1 batch GROUP BY count = 2 query total.
     */
    @Override
    @Transactional(readOnly = true)
    public List<ClassResponse.ClassSummary> listClasses(Integer partnerId) {
        var classes = classRepository.findByPartnerIdWithTeacher(partnerId);
        if (classes.isEmpty()) return List.of();

        List<Integer> classIds = classes.stream().map(ClassEntity::getId).toList();
        Map<Integer, Long> countMap = studentClassRepository.countActiveGroupedByClassIdIn(classIds).stream()
                .collect(Collectors.toMap(
                        row -> (Integer) row[0],
                        row -> (Long) row[1]));

        return classes.stream()
                .map(c -> toSummaryWithCount(c, countMap.getOrDefault(c.getId(), 0L).intValue()))
                .toList();
    }

    /**
     * Paginated class list — 2-query pattern + batch student count.
     * WHY: Same problem as students — Pageable + JOIN FETCH gây multiplication.
     *      Tach 2 query: page IDs (no fetch) → fetch detail + batch count.
     */
    @Override
    @Transactional(readOnly = true)
    public Page<ClassResponse.ClassSummary> pageClasses(Integer partnerId, String search, Pageable pageable) {
        String normalizedSearch = (search == null) ? "" : search.trim();
        Page<Integer> idPage = classRepository.pageClassIds(partnerId, normalizedSearch, pageable);
        if (idPage.isEmpty()) return new PageImpl<>(List.of(), pageable, idPage.getTotalElements());

        List<Integer> orderedIds = idPage.getContent();
        List<ClassEntity> classes = classRepository.findByIdInWithTeacher(orderedIds);

        // Batch count students cho cac class trong page (re-use query đã có từ đợt 1).
        Map<Integer, Long> countMap = studentClassRepository.countActiveGroupedByClassIdIn(orderedIds).stream()
                .collect(Collectors.toMap(
                        row -> (Integer) row[0],
                        row -> (Long) row[1]));

        Map<Integer, ClassEntity> byId = classes.stream()
                .collect(Collectors.toMap(ClassEntity::getId, c -> c, (a, b) -> a));

        List<ClassResponse.ClassSummary> summaries = orderedIds.stream()
                .map(byId::get)
                .filter(Objects::nonNull)
                .map(c -> toSummaryWithCount(c, countMap.getOrDefault(c.getId(), 0L).intValue()))
                .toList();

        return new PageImpl<>(summaries, pageable, idPage.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public ClassResponse.ClassDetail getClass(Integer classId, Integer partnerId) {
        var clazz = findOwnedClass(classId, partnerId);
        // JOIN FETCH variant → tranh N+1 khi map sc.getStudent().getFullName() trong loop.
        var students = studentClassRepository.findByClassIdWithStudent(classId)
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
                clazz.getNumberOfSessions(),
                clazz.getTeacherId(),
                clazz.getTeacher() != null ? clazz.getTeacher().getFullName() : null,
                clazz.getPartnerId(),
                students,
                clazz.getClosedAt(),
                clazz.getCreatedAt()
        );
    }

    @Override
    @Transactional
    public ClassResponse.ClassSummary createClass(ClassCreateRequest request, Integer partnerId) {
        // Quota gate (plan_limits): chan khi cham tran so lop cua goi.
        quotaValidator.assertCanAdd(QuotaResource.CLASS, partnerId);
        guardDuplicateClassName(request.className(), partnerId);

        var clazz = ClassEntity.builder()
                .partnerId(partnerId)
                .className(request.className())
                .note(request.note())
                .capacity(request.capacity())
                .numberOfSessions(request.numberOfSessions())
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
        clazz.setNumberOfSessions(request.numberOfSessions());
        clazz.setTeacherId(request.teacherId());

        return toSummary(classRepository.save(clazz));
    }

    @Override
    @Transactional
    public void deleteClass(Integer classId, Integer partnerId) {
        var clazz = findOwnedClass(classId, partnerId);
        classRepository.delete(clazz);
    }

    @Override
    @Transactional
    public void closeClass(Integer classId, Integer partnerId) {
        var clazz = findOwnedClass(classId, partnerId);
        clazz.close();
        classRepository.save(clazz);
    }

    @Override
    @Transactional
    public void reopenClass(Integer classId, Integer partnerId) {
        var clazz = findOwnedClass(classId, partnerId);
        clazz.reopen();
        classRepository.save(clazz);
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

    /**
     * Per-row toSummary cho tao/update — single class, OK 1 query count.
     * WHY giu method nay: createClass/updateClass tra ve summary cua 1 entity moi save,
     *   khong nam trong list → batch overhead khong giup gi.
     */
    private ClassResponse.ClassSummary toSummary(ClassEntity c) {
        return toSummaryWithCount(c, studentClassRepository.countActiveByClassId(c.getId()));
    }

    private ClassResponse.ClassSummary toSummaryWithCount(ClassEntity c, int studentCount) {
        return new ClassResponse.ClassSummary(
                c.getId(),
                c.getClassName(),
                c.getNote(),
                c.getCapacity(),
                c.getNumberOfSessions(),
                studentCount,
                // teacherId đọc trực tiếp từ cột FK (không lazy-load entity Teacher).
                c.getTeacherId(),
                c.getTeacher() != null ? c.getTeacher().getFullName() : null,
                // partner được JOIN FETCH ở query list/page (findByPartnerIdWithTeacher /
                // findByIdInWithTeacher) → getName() không gây N+1. Create/update single-row
                // dùng lazy load 1 query, chấp nhận được.
                c.getPartnerId(),
                c.getPartner() != null ? c.getPartner().getName() : null,
                c.getClosedAt(),
                c.getCreatedAt()
        );
    }
}
