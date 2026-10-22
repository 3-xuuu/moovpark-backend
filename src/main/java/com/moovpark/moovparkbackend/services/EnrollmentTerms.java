package com.moovpark.moovparkbackend.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Điều khoản của một ghi danh (A11-02 / A7-02 / C3): ghi danh là một hợp đồng, luật của nó là chính sách lúc phụ huynh đăng ký.
 *
 * <p>WHY: {@code registration_requests.policy_snapshot} được ghi từ V62 nhưng không ai đọc; mọi quyết định (tín dụng rút lớp,
 * học bù, bảo lưu, cam kết đầu ra, vắng trừ buổi) dùng chính sách HIỆN HÀNH. Trung tâm đổi {@code withdrawal.creditMinRemainingPercent}
 * từ 50% lên 70% giữa khoá thì bé đang học bị gợi ý 0đ dù lúc đăng ký điều khoản là 50%. Nay các quyết định theo ghi danh đọc
 * từ bản chụp của đơn; chính sách mới chỉ áp cho đơn mới.</p>
 *
 * <p>Ghi danh không có đơn hoặc đơn từ trước V62 (không có bản chụp) dùng chính sách hiện hành và được đánh dấu
 * {@link View#preContract()} — "trước khi có điều khoản". Khoá thiếu trong bản chụp (khoá thêm về sau) rơi về mặc định của code.</p>
 */
@Component
@RequiredArgsConstructor
public class EnrollmentTerms {

    private final StudentClassRepository studentClassRepository;
    private final RegistrationRequestRepository registrationRepository;
    private final AcademicPolicyService academicPolicies;

    /** Chính sách áp cho một ghi danh và nguồn của nó. */
    public record View(JsonNode policy, boolean preContract, String termsVersion, Integer registrationRequestId) {

        public int intValue(String group, String key, int fallback) {
            JsonNode value = policy.path(group).path(key);
            return value.isIntegralNumber() ? value.asInt() : fallback;
        }

        public boolean boolValue(String group, String key, boolean fallback) {
            JsonNode value = policy.path(group).path(key);
            return value.isBoolean() ? value.asBoolean() : fallback;
        }

        public String textValue(String fallback, String... path) {
            JsonNode node = policy;
            for (String part : path) node = node.path(part);
            return node.isTextual() ? node.asText() : fallback;
        }

        public List<String> stringList(String group, String key) {
            JsonNode value = policy.path(group).path(key);
            List<String> out = new ArrayList<>();
            if (value.isArray()) value.forEach(item -> {
                if (item.isTextual() && !item.asText().isBlank()) out.add(item.asText().strip());
            });
            return out;
        }
    }

    /** Điều khoản của ghi danh (học viên, lớp); chưa có bản chụp thì chính sách hiện hành. */
    @Transactional(readOnly = true)
    public View of(Integer studentId, Integer classId, Integer rootId, Integer branchId, Integer courseId) {
        if (studentId != null && classId != null) {
            var enrollment = studentClassRepository.findByStudentIdAndClassId(studentId, classId).orElse(null);
            if (enrollment != null && enrollment.getTransferPolicySnapshot() != null) {
                return new View(enrollment.getTransferPolicySnapshot(), false, enrollment.getTransferTermsVersion(), null);
            }
            Integer registrationId = enrollment == null ? null : enrollment.getRegistrationRequestId();
            if (registrationId != null) {
                RegistrationRequest registration = registrationRepository.findById(registrationId).orElse(null);
                if (registration != null && registration.getPolicySnapshot() != null
                        && registration.getPolicySnapshot().isObject()) {
                    return new View(registration.getPolicySnapshot(), false, registration.getTermsVersion(), registrationId);
                }
            }
        }
        return new View(academicPolicies.resolve(rootId, branchId, courseId).policy(), true, null, null);
    }
}
