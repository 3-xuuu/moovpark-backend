package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Student;

import java.time.LocalDate;

/**
 * ParentResponses — DTOs trả về từ Parent domain.
 * WHY tách riêng: tránh leak entity Parent ra Controller và giữ nguyên
 *   quy ước *Responses.java như các domain khác (AuthResponses, TeacherResponses...).
 */
public class ParentResponses {

    private ParentResponses() {}

    /**
     * StudentOfParentDto — Thông tin tối giản của 1 học sinh trả về cho app phụ huynh.
     * WHY tối giản: mobile chỉ cần hiển thị tên + thông tin cơ bản, không cần full entity.
     */
    public record StudentOfParentDto(
            Integer id,
            Integer parentId,
            Integer partnerId,
            String fullName,
            String gender,
            LocalDate dateOfBirth,
            String status
    ) {
        public static StudentOfParentDto from(Student s) {
            // WHY: mobile contract giu key "partnerId"; value = rootTenantId
            // (Complex/Center) sau V20260514. Mobile chi can biet "tenant cua HS".
            return new StudentOfParentDto(
                    s.getId(),
                    s.getParentId(),
                    s.getRootTenantId(),
                    s.getFullName(),
                    s.getGender() != null ? s.getGender().name() : null,
                    s.getDateOfBirth(),
                    s.getStatus()
            );
        }
    }

    /**
     * ParentDto — Thông tin cơ bản của 1 phụ huynh.
     * WHY dùng record: immutable, compact, gọn gàng cho JSON serialization.
     */
    public record ParentDto(
            Integer id,
            Integer userId,
            Integer partnerId,
            String fullName,
            String phone,
            String email,
            String address,
            /** Ngôn ngữ PH tự chọn ở family-web — xem Parent.preferredLang. */
            String preferredLang
    ) {
        /**
         * WHY expose rootTenantId qua key "partnerId" (V20260516):
         *   Mobile app_family contract giu key "partnerId" — value sau migration
         *   la rootTenantId (Complex/Center) thay vi zone.id. Cung pattern voi
         *   {@link StudentOfParentDto} va AppTeacherController (xem
         *   {@link com.moovpark.moovparkbackend.controllers.AppTeacherController}
         *   ket xuat teacher.rootTenantId qua key "partnerId").
         *
         * <p>Resolve rule: parent.partner.parentId neu co (parent o zone leaf,
         * promote len chain root); else parent.partnerId (parent o root truc tiep
         * hoac legacy data). Tuong ung resolveRootTenantId trong cac controller.</p>
         */
        public static ParentDto from(Parent p) {
            Integer effectiveRootTenantId = (p.getPartner() != null && p.getPartner().getParentId() != null)
                    ? p.getPartner().getParentId()
                    : p.getPartnerId();
            return new ParentDto(
                    p.getId(),
                    p.getUserId(),
                    effectiveRootTenantId,
                    p.getFullName(),
                    p.getPhone(),
                    p.getEmail(),
                    p.getAddress(),
                    p.getPreferredLang()
            );
        }
    }
}
