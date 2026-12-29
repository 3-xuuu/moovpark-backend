package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.utils.AuditChangeContext;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.DataDeletionRequest;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.enums.DataDeletionRequestStatus;
import com.moovpark.moovparkbackend.repositories.DataDeletionRequestRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.services.DataDeletionRequestService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class DataDeletionRequestServiceImpl implements DataDeletionRequestService {

    private final DataDeletionRequestRepository requestRepository;
    private final ParentRepository parentRepository;
    private final StudentRepository studentRepository;
    private final com.moovpark.moovparkbackend.repositories.TuitionChargeRepository tuitionChargeRepository;
    /** B7 (plan AI_SERVICE): xoá luôn lịch sử chat Moov AI của phụ huynh (customer_id = parent.id). */
    private final com.moovpark.moovparkbackend.services.AiServiceClient aiServiceClient;
    private final com.moovpark.moovparkbackend.services.FileService fileService;

    /** Số ngày tối đa để xử lý một yêu cầu quyền dữ liệu. CẦN đối chiếu thời hạn luật định (Luật 91/2025/QH15, NĐ 356/2025). */
    @org.springframework.beans.factory.annotation.Value("${app.privacy.request-sla-days:30}")
    private int requestSlaDays;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public DataDeletionRequest submit(Integer parentUserId, Integer studentId, String reason) {
        Parent parent = parentRepository.findByUserId(parentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent not found for user: " + parentUserId));

        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));

        if (!parent.getId().equals(student.getParentId())) {
            throw new ForbiddenException("You can only request data deletion for your own child.");
        }

        if (requestRepository.existsByStudentIdAndStatus(studentId, DataDeletionRequestStatus.PENDING)) {
            throw new BusinessException("There is already a pending data deletion request for this student.");
        }

        DataDeletionRequest request = DataDeletionRequest.builder()
                .studentId(studentId)
                .rootTenantId(student.getRootTenantId())
                .requestedByParentId(parent.getId())
                .reason(reason)
                .status(DataDeletionRequestStatus.PENDING)
                .dueAt(LocalDateTime.now().plusDays(Math.max(1, requestSlaDays)))
                .build();

        return requestRepository.save(request);
    }

    @Override
    @Transactional
    public DataDeletionRequest cancel(Integer parentUserId, Integer requestId) {
        Parent parent = parentRepository.findByUserId(parentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent not found for user: " + parentUserId));
        DataDeletionRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Data deletion request not found: " + requestId));
        if (!parent.getId().equals(request.getRequestedByParentId())) {
            throw new ForbiddenException("You can only cancel your own data deletion request.");
        }
        if (request.getStatus() != DataDeletionRequestStatus.PENDING) {
            throw new BusinessException("The request has already been processed (status: " + request.getStatus() + ").");
        }
        request.setStatus(DataDeletionRequestStatus.CANCELLED);
        request.setResolvedAt(LocalDateTime.now());
        request.setResolutionNote("Cancelled by parent");
        return requestRepository.save(request);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DataDeletionRequest> listForParent(Integer parentUserId) {
        Parent parent = parentRepository.findByUserId(parentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent not found for user: " + parentUserId));
        return requestRepository.findByRequestedByParentIdOrderByCreatedAtDesc(parent.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DataDeletionRequest> listForTenant(Integer rootTenantId, String statusFilter, Pageable pageable) {
        if (statusFilter == null || statusFilter.isBlank()) {
            return requestRepository.findByRootTenantIdOrderByCreatedAtDesc(rootTenantId, pageable);
        }
        DataDeletionRequestStatus status;
        try {
            status = DataDeletionRequestStatus.valueOf(statusFilter.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Invalid status: " + statusFilter);
        }
        return requestRepository.findByRootTenantIdAndStatusOrderByCreatedAtDesc(rootTenantId, status, pageable);
    }

    @Override
    @Transactional
    public DataDeletionRequest approveAndAnonymize(Integer requestId, Integer callerRootTenantId, Integer adminUserId, String note,
                                                  boolean acknowledgeOpenCharges) {
        DataDeletionRequest request = loadOwnedPendingRequest(requestId, callerRootTenantId);
        if (!acknowledgeOpenCharges) {
            rejectIfOpenCharges(request.getStudentId());
        }

        // WHY chỉ xoá fullName/cccd/mô tả, GIỮ dateOfBirth/gender/enrollment/hoá đơn?
        // -> PRD yêu cầu xoá "dữ liệu cá nhân/hình ảnh" — tên và CCCD là định
        //    danh trực tiếp, phải xoá. dateOfBirth/gender không tự định danh 1
        //    mình và còn dùng cho thống kê. Hoá đơn/report/enrollment PHẢI giữ
        //    nguyên FK (studentId) vì luật kế toán bắt buộc lưu chứng từ tài
        //    chính — chúng tự động hiện "Học viên đã xoá #<id>" khi join tới
        //    Student vì fullName đã bị ghi đè ở đây, không cần sửa nơi khác.
        // PDF report ĐÃ XUẤT và ảnh người đón bị xoá file (TC-I-14);
        //    PDF hoá đơn/chứng chỉ giữ theo nghĩa vụ lưu chứng từ. Ảnh học sinh trong tin nhắn chat/đính kèm cũng
        //    KHÔNG bị xoá ở bước này (nằm ngoài phạm vi entity Student).
        Student student = studentRepository.findById(request.getStudentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + request.getStudentId()));
        student.setFullName("Học viên đã xoá #" + student.getId());
        student.setCccd(null);
        student.setDescriptionJson(null);
        // A13-03: ngày sinh đầy đủ cùng dữ liệu khác vẫn định danh được; giữ năm sinh cho thống kê độ tuổi.
        if (student.getDateOfBirth() != null) student.setDateOfBirth(student.getDateOfBirth().withDayOfYear(1));
        student.setPickupRestrictionNote(null);
        studentRepository.save(student);
        purgeAiDerivedData(student.getId());
        purgeLearningRecords(student.getId());

        // TC-A-14: status only; the erased personal data must not be copied into the append-only log.
        AuditChangeContext.record("dataDeletion.status", request.getStatus(), DataDeletionRequestStatus.COMPLETED);
        request.setStatus(DataDeletionRequestStatus.COMPLETED);
        request.setResolvedAt(LocalDateTime.now());
        request.setResolvedByUserId(adminUserId);
        request.setResolutionNote(note);
        DataDeletionRequest saved = requestRepository.save(request);

        // Chat AI (family-web) lưu ở ai-service theo (partner_id root, customer_id = parent.id).
        // Fire-and-forget + log; không chặn flow duyệt xoá của BE.
        aiServiceClient.deleteCustomerChatsAsync(request.getRootTenantId(), request.getRequestedByParentId());

        log.info("DataDeletionRequest {} COMPLETED: studentId={} anonymized by adminUserId={}",
                requestId, student.getId(), adminUserId);
        return saved;
    }

    @Override
    @Transactional
    public DataDeletionRequest reject(Integer requestId, Integer callerRootTenantId, Integer adminUserId, String note) {
        DataDeletionRequest request = loadOwnedPendingRequest(requestId, callerRootTenantId);
        request.setStatus(DataDeletionRequestStatus.REJECTED);
        request.setResolvedAt(LocalDateTime.now());
        request.setResolvedByUserId(adminUserId);
        request.setResolutionNote(note);
        return requestRepository.save(request);
    }

    /** TC-C-17: còn khoản thu DUE thì không ẩn danh hoá trừ khi admin xác nhận; trả danh sách nợ để UI cảnh báo. */
    private void rejectIfOpenCharges(Integer studentId) {
        List<Object[]> rows = tuitionChargeRepository.summarizeDueByStudent(studentId);
        if (rows == null || rows.isEmpty()) return;
        List<Map<String, Object>> openCharges = new ArrayList<>();
        long count = 0;
        for (Object[] r : rows) {
            long n = ((Number) r[1]).longValue();
            count += n;
            // Map.of rejects null values and a legacy DUE charge may have no currency_code, which turned the warning into a
            // 500 (code review 25/11). LinkedHashMap keeps the null and the SUM may come back as any Number type.
            Map<String, Object> line = new java.util.LinkedHashMap<>();
            line.put("currencyCode", r[0]);
            line.put("count", n);
            line.put("total", r[2] == null ? BigDecimal.ZERO : new BigDecimal(r[2].toString()));
            openCharges.add(line);
        }
        throw new BusinessException("OPEN_CHARGES_REQUIRE_CONFIRMATION",
                "Student has " + count + " open (DUE) tuition charge(s). Resend with acknowledgeOpenCharges=true to anonymise anyway.",
                Map.of("openChargeCount", count, "openCharges", openCharges));
    }

    private DataDeletionRequest loadOwnedPendingRequest(Integer requestId, Integer callerRootTenantId) {
        DataDeletionRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Data deletion request not found: " + requestId));

        if (request.getRootTenantId() == null || !request.getRootTenantId().equals(callerRootTenantId)) {
            throw new ForbiddenException("This request does not belong to your tenant.");
        }
        if (request.getStatus() != DataDeletionRequestStatus.PENDING) {
            throw new BusinessException("The request has already been processed (status: " + request.getStatus() + ").");
        }
        return request;
    }

    private void deleteStoredFiles(String selectSql, Integer studentId) {
        @SuppressWarnings("unchecked")
        List<String> urls = entityManager.createNativeQuery(selectSql).setParameter("id", studentId).getResultList();
        for (String url : urls) {
            try {
                fileService.deleteFile(url);
            } catch (Exception ex) {
                log.warn("Could not delete stored file of student {}: {}", studentId, ex.getMessage());
            }
        }
    }

    /**
     * A13-03 / C9 — bản đồ xoá theo loại dữ liệu của MỘT học viên (ngoài tên/CCCD/mô tả và dữ liệu AI ở trên):
     * <ul>
     *   <li>Ghi chú tự do của giáo viên ở điểm danh (nhận xét "bé hay khóc…"): xoá chữ, giữ trạng thái có mặt/vắng.</li>
     *   <li>Đơn nghỉ: xoá lý do tự do và ảnh đính kèm (thường là giấy khám bệnh) kể cả file; giữ trạng thái đơn.</li>
     *   <li>Người đón: xoá danh sách (tên, SĐT, ảnh của bên thứ ba); sổ đón về giữ dòng nhưng bỏ tên và ghi chú.</li>
     * </ul>
     * GIỮ vì có nghĩa vụ lưu: chứng từ kế toán (hoá đơn, phiếu thu), sổ buổi học, điểm danh dạng trạng thái, sổ đồng ý. CHƯA xử lý:
     * học bạ đã ký/phát hành (bản bất biến có mã băm — cần quyết định pháp lý về lưu hồ sơ học tập), tin nhắn và ảnh chat, bài nộp.
     */
    void purgeLearningRecords(Integer studentId) {
        // TC-I-14: exported report PDFs and pickup-person photos are files outside the DB; remove the file, then the reference.
        deleteStoredFiles("SELECT attachment_url FROM leave_requests WHERE student_id = :id AND attachment_url IS NOT NULL", studentId);
        deleteStoredFiles("SELECT file_url FROM reports WHERE student_id = :id AND file_url IS NOT NULL", studentId);
        deleteStoredFiles("SELECT photo_url FROM student_pickup_persons WHERE student_id = :id AND photo_url IS NOT NULL", studentId);
        entityManager.createNativeQuery("UPDATE reports SET file_url = NULL WHERE student_id = :id")
                .setParameter("id", studentId).executeUpdate();
        int attendance = entityManager.createNativeQuery(
                        "UPDATE attendances SET note = NULL, teacher_comment = NULL WHERE student_id = :id")
                .setParameter("id", studentId).executeUpdate();
        int leaves = entityManager.createNativeQuery(
                        "UPDATE leave_requests SET custom_reason = NULL, attachment_url = NULL WHERE student_id = :id")
                .setParameter("id", studentId).executeUpdate();
        int pickups = entityManager.createNativeQuery(
                        "UPDATE student_pickups SET picked_up_by_name = 'Deleted', note = NULL WHERE student_id = :id")
                .setParameter("id", studentId).executeUpdate();
        int persons = entityManager.createNativeQuery("DELETE FROM student_pickup_persons WHERE student_id = :id")
                .setParameter("id", studentId).executeUpdate();
        log.info("Purged learning records for student {}: attendanceNotes={}, leaveRequests={}, pickupLog={}, pickupPersons={}",
                studentId, attendance, leaves, pickups, persons);
    }

    /**
     * AI_INSIGHTS_PROPOSAL §5.5: văn bản AI viết về trẻ là dữ liệu cá nhân, phải xoá cùng tên.
     *
     * WHY xoá hồ sơ phát triển nhưng chỉ XOÁ CHỮ ở churn/satisfaction?
     * -> Hồ sơ phát triển là mô tả cá nhân thuần (tổng quan, phong cách học, lộ trình) —
     *    không có số liệu nào khác cần giữ; consultation con bị xoá theo ON DELETE CASCADE,
     *    lead CRM đã tạo vẫn giữ như mọi lead khác.
     * -> Snapshot churn còn điểm/tín hiệu/outcome 60 ngày dùng cho thống kê giữ chân; chỉ
     *    lý do, cách tiếp cận, nháp tin và ghi chú xử lý là văn bản về trẻ.
     * -> Phân loại hài lòng giữ topic/sentiment cho thống kê tháng; chỉ bỏ câu tóm tắt AI.
     * Nháp ghi chú giọng nói chứa tên + nhận xét của cả buổi → xoá cả bản nháp; ghi chú thật
     * đã nằm ở attendance (ngoài phạm vi AI, giống report/hoá đơn ở trên).
     */
    private void purgeAiDerivedData(Integer studentId) {
        int profiles = entityManager.createNativeQuery(
                        "DELETE FROM student_growth_profiles WHERE student_id = :studentId")
                .setParameter("studentId", studentId).executeUpdate();
        int churn = entityManager.createNativeQuery("""
                        UPDATE student_churn_risk_snapshots
                        SET reason = NULL, approach = '[]', message_draft = NULL, handling_note = NULL,
                            updated_at = CURRENT_TIMESTAMP
                        WHERE student_id = :studentId
                        """)
                .setParameter("studentId", studentId).executeUpdate();
        int satisfaction = entityManager.createNativeQuery("""
                        UPDATE satisfaction_feedback_classifications c
                        SET summary = NULL, updated_at = CURRENT_TIMESTAMP
                        FROM reviews r
                        WHERE c.source_type = 'REVIEW' AND c.source_id = CAST(r.id AS varchar)
                          AND r.student_id = :studentId
                        """)
                .setParameter("studentId", studentId).executeUpdate();
        int voice = entityManager.createNativeQuery("""
                        DELETE FROM voice_note_drafts
                        WHERE notes_json @> CAST(:match AS jsonb)
                        """)
                .setParameter("match", "[{\"studentId\":" + studentId + "}]").executeUpdate();
        // Khảo sát cuối khóa: giữ điểm cho thống kê, bỏ góp ý tự do; khảo sát chưa trả lời thì huỷ luôn.
        int surveys = entityManager.createNativeQuery("""
                        UPDATE course_end_surveys
                        SET comment = NULL, status = CASE WHEN status = 'PENDING' THEN 'EXPIRED' ELSE status END
                        WHERE student_id = :studentId
                        """)
                .setParameter("studentId", studentId).executeUpdate();
        int surveySummaries = entityManager.createNativeQuery("""
                        UPDATE satisfaction_feedback_classifications c
                        SET summary = NULL, updated_at = CURRENT_TIMESTAMP
                        FROM course_end_surveys s
                        WHERE c.source_type = 'COURSE_SURVEY' AND c.source_id = CAST(s.id AS varchar)
                          AND s.student_id = :studentId
                        """)
                .setParameter("studentId", studentId).executeUpdate();
        log.info("Purged AI data for student {}: growthProfiles={}, churnSnapshots={}, satisfaction={}, voiceDrafts={}, surveys={}",
                studentId, profiles, churn, satisfaction + surveySummaries, voice, surveys);
    }
}
