package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.ParentProfileResponses.InvoiceSummary;
import com.moovpark.moovparkbackend.dto.response.ParentProfileResponses.ParentProfileResponse;
import com.moovpark.moovparkbackend.dto.response.ParentProfileResponses.RelatedLead;
import com.moovpark.moovparkbackend.dto.response.ParentProfileResponses.StudentSummary;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Dựng hồ sơ 360° của phụ huynh đứng sau một lead.
 *
 * <p>WHY service riêng: gom được câu chuyện đầy đủ cần bảy repository (parent,
 * student, student_classes, classes, registration_requests, invoices, leads).
 * Nhồi hết vào {@code LeadServiceImpl} biến nó thành cái tủ chứa đồ. Ở đây phạm vi
 * đã được {@code LeadServiceImpl.loadAccessible} kiểm tra rồi — service này nhận
 * một {@link Lead} ĐÃ hợp lệ và chỉ lo lắp dữ liệu.</p>
 */
@Service
@RequiredArgsConstructor
public class LeadParentProfileService {

    private final ParentRepository parentRepository;
    private final StudentRepository studentRepository;
    private final StudentClassRepository studentClassRepository;
    private final ClassRepository classRepository;
    private final RegistrationRequestRepository registrationRequestRepository;
    private final InvoiceRepository invoiceRepository;
    private final LeadRepository leadRepository;

    /**
     * @param lead lead ĐÃ qua kiểm tra phạm vi ở tầng gọi.
     * @param ctx  ngữ cảnh caller — dùng để giới hạn lead anh em trong đúng tenant.
     */
    @Transactional(readOnly = true)
    public ParentProfileResponse build(Lead lead, CallerContext ctx) {
        List<RelatedLead> related = siblingLeads(lead, ctx);
        Parent parent = resolveParent(lead, ctx).orElse(null);

        if (parent == null) {
            // Phụ huynh mới hoàn toàn: chưa có hồ sơ, chưa có hoá đơn. Vẫn trả lead
            // anh em — hai lần hỏi cách nhau ba tháng vẫn là cùng một người.
            return ParentProfileResponse.builder()
                    .linked(false)
                    .fullName(lead.getParentName())
                    .phone(lead.getParentPhone())
                    .email(lead.getParentEmail())
                    .students(List.of())
                    .invoices(List.of())
                    .relatedLeads(related)
                    .lifetimeValue(BigDecimal.ZERO)
                    .build();
        }

        List<Student> students = studentRepository.findByParentId(parent.getId());
        List<Invoice> invoices = invoicesOf(students);

        BigDecimal lifetime = invoices.stream()
                .filter(i -> i.getStatus() == InvoiceStatus.CONFIRMED && i.getAmount() != null)
                .map(Invoice::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return ParentProfileResponse.builder()
                .linked(true)
                .parentId(parent.getId())
                .parentUserId(parent.getUserId())
                .fullName(parent.getFullName() != null ? parent.getFullName() : lead.getParentName())
                .phone(parent.getPhone() != null ? parent.getPhone() : lead.getParentPhone())
                .email(parent.getEmail() != null ? parent.getEmail() : lead.getParentEmail())
                .students(studentSummaries(students))
                .invoices(invoices.stream()
                        .sorted(Comparator.comparing(Invoice::getCreatedAt,
                                Comparator.nullsLast(Comparator.reverseOrder())))
                        .map(LeadParentProfileService::toInvoiceSummary)
                        .toList())
                .relatedLeads(related)
                .lifetimeValue(lifetime)
                .build();
    }

    // ─────────────────────────── Resolve ───────────────────────────

    /**
     * Tìm hồ sơ phụ huynh theo thứ tự tin cậy giảm dần:
     * <ol>
     *   <li>Học viên đã nối lúc convert → phụ huynh của học viên đó (chắc chắn nhất).</li>
     *   <li>Email — khoá dedupe của cả hệ thống ({@code users.username} = email, unique).</li>
     * </ol>
     *
     * <p>KHÔNG dò theo tên: hai "Nguyễn Thị Hương" khác nhau sẽ bị gộp hồ sơ, và SALES
     * sẽ gọi cho người này bằng thông tin của người kia.</p>
     */
    private Optional<Parent> resolveParent(Lead lead, CallerContext ctx) {
        if (lead.getConvertedStudentId() != null) {
            Optional<Parent> viaStudent = studentRepository.findById(lead.getConvertedStudentId())
                    .map(Student::getParentId)
                    .flatMap(pid -> pid == null ? Optional.empty() : parentRepository.findById(pid));
            if (viaStudent.isPresent()) return viaStudent;
        }

        String email = lead.getParentEmail();
        if (email == null || email.isBlank()) return Optional.empty();

        // Phụ huynh neo ở root; chấp nhận cả legacy neo ở chi nhánh con. Cùng phép lọc
        // với LeadServiceImpl.resolveParentForLead — lệch nhau là convert và hồ sơ 360
        // sẽ chỉ về hai phụ huynh khác nhau.
        return parentRepository.findByEmail(email)
                .filter(p -> p.getPartnerId() == ctx.rootId()
                        || (p.getPartner() != null && ctx.rootId().equals(p.getPartner().getParentId())));
    }

    private List<RelatedLead> siblingLeads(Lead lead, CallerContext ctx) {
        String email = lead.getParentEmail() != null ? lead.getParentEmail() : "";
        String phone = lead.getParentPhone() != null ? lead.getParentPhone() : "";
        if (email.isBlank() && phone.isBlank()) return List.of();

        List<Lead> siblings = ctx.isRootOwner()
                ? leadRepository.findSiblingLeads(ctx.partnerId(), lead.getId(), email, phone)
                : leadRepository.findSiblingLeadsAtNode(ctx.partnerId(), lead.getId(), email, phone);
        return siblings
                .stream()
                .map(l -> RelatedLead.builder()
                        .id(l.getId())
                        .stage(l.getStage().name())
                        .source(l.getSource() != null ? l.getSource().name() : null)
                        .childName(l.getChildName())
                        .expectedValue(l.getExpectedValue())
                        .createdAt(fmt(l.getCreatedAt()))
                        .build())
                .toList();
    }

    // ─────────────────────────── Assemble ───────────────────────────

    /** Học viên + tên lớp đang theo. Ba query cho N học viên, không phải 2N + 1. */
    private List<StudentSummary> studentSummaries(List<Student> students) {
        if (students.isEmpty()) return List.of();

        Map<Integer, List<Integer>> classIdsByStudent = students.stream()
                .collect(Collectors.toMap(
                        Student::getId,
                        s -> studentClassRepository.findByStudentId(s.getId()).stream()
                                .filter(sc -> !sc.isWithdrawn())
                                .map(StudentClass::getClassId)
                                .toList()));

        List<Integer> allClassIds = classIdsByStudent.values().stream()
                .flatMap(List::stream).distinct().toList();
        Map<Integer, String> classNames = allClassIds.isEmpty()
                ? Map.of()
                : classRepository.findAllById(allClassIds).stream()
                        .collect(Collectors.toMap(ClassEntity::getId, ClassEntity::getClassName,
                                (a, b) -> a));

        return students.stream()
                .map(s -> StudentSummary.builder()
                        .id(s.getId())
                        .fullName(s.getFullName())
                        .status(s.getStatus())
                        .classNames(classIdsByStudent.getOrDefault(s.getId(), List.of()).stream()
                                .map(classNames::get)
                                .filter(java.util.Objects::nonNull)
                                .toList())
                        .build())
                .toList();
    }

    /**
     * Hoá đơn học phí của mọi học viên thuộc phụ huynh.
     *
     * <p>Bỏ qua hoá đơn top-up MoovPass ({@code registrationRequestId} null): chúng
     * không phải học phí và sẽ thổi phồng "giá trị khách hàng".</p>
     */
    private List<Invoice> invoicesOf(List<Student> students) {
        if (students.isEmpty()) return List.of();

        List<Integer> regIds = students.stream()
                .map(Student::getId)
                .flatMap(sid -> registrationRequestRepository.findByStudentId(sid).stream())
                .map(RegistrationRequest::getId)
                .toList();
        if (regIds.isEmpty()) return List.of();

        return invoiceRepository.findByRegistrationRequestIdIn(regIds);
    }

    private static InvoiceSummary toInvoiceSummary(Invoice i) {
        return InvoiceSummary.builder()
                .id(i.getId())
                .amount(i.getAmount())
                .status(i.getStatus() != null ? i.getStatus().name() : null)
                .createdAt(fmt(i.getCreatedAt()))
                .confirmedAt(fmt(i.getConfirmedAt()))
                .build();
    }

    private static String fmt(LocalDateTime t) {
        return t != null ? t.toString() : null;
    }
}
