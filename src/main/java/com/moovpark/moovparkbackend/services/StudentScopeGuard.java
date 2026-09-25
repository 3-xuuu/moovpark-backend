package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * StudentScopeGuard — chặn IDOR ở các write-path cấp tài liệu cho học sinh
 * (cert / report). Đảm bảo {@code studentId} client gửi lên THỰC SỰ nằm trong
 * phạm vi của caller, không chỉ dựa vào việc FE đã lọc dropdown theo lớp.
 *
 * <p>WHY tách component thay vì nhét private method vào từng service?
 * -> Cả CertificateServiceImpl lẫn ReportServiceImpl đều cần CÙNG một quy luật
 *    "HS này có thuộc scope caller không". Gom 1 chỗ (DRY) + dễ test + sửa
 *    quy luật 1 lần áp cho cả hai. Tận dụng đúng 2 query scope sẵn có của P5,
 *    không phát sinh query mới.</p>
 *
 * <p>Scope đầu vào lấy từ {@link CallerContextService#templateScope} (staff-aware) ở controller:
 * <ul>
 *   <li>{@code branchId != null} (zone caller) → HS phải là "nhà" (branch_id=zone)
 *       hoặc "khách" (đang enroll lớp của zone) — {@code findByIdInZoneScope}.</li>
 *   <li>{@code branchId == null} (root / teacher) → HS chỉ cần thuộc root pool —
 *       {@code findByIdAndRootTenantId}.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class StudentScopeGuard {

    private final StudentRepository studentRepository;

    /**
     * Ném {@link BusinessException} (advice map 400) nếu HS ngoài phạm vi caller.
     *
     * @param studentId    HS client yêu cầu cấp cert/report.
     * @param rootTenantId root tenant của caller (Complex/Center).
     * @param branchId     zone id nếu caller là chi nhánh; null nếu root/teacher.
     */
    public void assertInScope(Integer studentId, Integer rootTenantId, Integer branchId) {
        boolean ok = (branchId != null)
                ? studentRepository.findByIdInZoneScope(studentId, branchId).isPresent()
                : studentRepository.findByIdAndRootTenantId(studentId, rootTenantId).isPresent();
        if (!ok) {
            throw new BusinessException("The student is outside your management scope.");
        }
    }
}
