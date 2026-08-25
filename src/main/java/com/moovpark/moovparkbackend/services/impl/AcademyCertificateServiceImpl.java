package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.AcademyCertificateResponse;
import com.moovpark.moovparkbackend.dto.response.CertificateResponses.CertificateTemplateDetail;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.AcademyCertificate;
import com.moovpark.moovparkbackend.models.AcademyCourse;
import com.moovpark.moovparkbackend.models.AcademyEnrollment;
import com.moovpark.moovparkbackend.models.CertificateTemplate;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AcademyEnrollmentStatus;
import com.moovpark.moovparkbackend.models.AcademyQuiz;
import com.moovpark.moovparkbackend.models.AcademyQuizAttempt;
import com.moovpark.moovparkbackend.repositories.AcademyCertificateRepository;
import com.moovpark.moovparkbackend.repositories.AcademyCourseRepository;
import com.moovpark.moovparkbackend.repositories.AcademyQuizAttemptRepository;
import com.moovpark.moovparkbackend.repositories.AcademyQuizRepository;
import com.moovpark.moovparkbackend.repositories.CertificateTemplateRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.AcademyCertificateService;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import com.moovpark.moovparkbackend.utils.AcademyCertificateI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static com.moovpark.moovparkbackend.services.PdfRenderSupport.esc;

/**
 * Cấp và render chứng chỉ Academy.
 *
 * <p>WHY có đường render riêng thay vì luôn dùng {@code certificate_templates}?
 * → Mẫu chứng chỉ hiện có gắn với {@code rootTenantId} (của từng trung tâm), còn
 * khoá Academy là tài sản toàn cục của MoovPark, không thuộc tenant nào. Ép dùng
 * mẫu tenant sẽ phải chọn bừa một trung tâm làm chủ sở hữu. Vì vậy: có
 * {@code certificateTemplateId} thì render bằng mẫu đó, không có thì dùng bố cục
 * Academy mặc định — cả hai đều đi qua {@link PdfRenderSupport} nên phần khó
 * (font Unicode, nhúng ảnh) vẫn dùng chung.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AcademyCertificateServiceImpl implements AcademyCertificateService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final AcademyCertificateRepository certificateRepository;
    private final AcademyCourseRepository courseRepository;
    private final AcademyQuizRepository quizRepository;
    private final AcademyQuizAttemptRepository quizAttemptRepository;
    private final CertificateTemplateRepository certificateTemplateRepository;
    private final UserRepository userRepository;
    private final CertificateTemplatePdfService templatePdfService;
    private final PdfRenderSupport pdf;

    @Override
    @Transactional
    public void issueIfCompleted(AcademyEnrollment enrollment) {
        if (enrollment == null || enrollment.getStatus() != AcademyEnrollmentStatus.COMPLETED) return;
        if (certificateRepository.findByEnrollmentId(enrollment.getId()).isPresent()) return;

        AcademyCourse course = courseRepository.findById(enrollment.getCourseId()).orElse(null);
        if (course == null) return;

        String recipient = userRepository.findById(enrollment.getUserId())
                .map(u -> firstNonBlank(u.getFullName(), u.getUsername(), u.getEmail()))
                .orElse("—");

        AcademyCertificate saved = certificateRepository.save(AcademyCertificate.builder()
                .enrollmentId(enrollment.getId())
                .userId(enrollment.getUserId())
                .courseId(course.getId())
                .certificateNo(nextCertificateNo(enrollment.getId()))
                .recipientName(recipient)
                .courseTitle(course.getTitle())
                .issuedAt(LocalDateTime.now())
                .finalScore(finalExamScore(course.getId(), enrollment.getId()))
                .build());

        log.info("Academy certificate {} issued to user #{} for course '{}'",
                saved.getCertificateNo(), enrollment.getUserId(), course.getSlug());
    }

    @Override
    @Transactional
    public void revokeIfIncomplete(AcademyEnrollment enrollment) {
        if (enrollment == null || enrollment.getStatus() == AcademyEnrollmentStatus.COMPLETED) return;
        certificateRepository.findByEnrollmentId(enrollment.getId()).ifPresent(cert -> {
            certificateRepository.delete(cert);
            log.info("Academy certificate {} revoked from user #{} — course '{}' no longer 100% complete",
                    cert.getCertificateNo(), enrollment.getUserId(), cert.getCourseTitle());
        });
    }

    @Override
    @Transactional(readOnly = true)
    public List<AcademyCertificateResponse> listMine(Integer userId) {
        return certificateRepository.findByUserIdOrderByIssuedAtDesc(userId).stream()
                .map(c -> new AcademyCertificateResponse(
                        c.getId(), c.getCourseId(),
                        courseRepository.findById(c.getCourseId())
                                .map(AcademyCourse::getSlug).orElse(null),
                        c.getCertificateNo(), c.getRecipientName(), c.getCourseTitle(),
                        c.getIssuedAt(), c.getFinalScore()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] renderPdf(Integer certificateId, Integer userId, String lang) {
        AcademyCertificate cert = certificateRepository.findById(certificateId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chứng chỉ #" + certificateId));

        // Server-authoritative: chứng chỉ mang tên người khác không được tải về.
        if (!cert.getUserId().equals(userId)) {
            throw new BusinessException("Chứng chỉ này không thuộc về bạn.");
        }

        AcademyCourse course = courseRepository.findById(cert.getCourseId()).orElse(null);
        Integer templateId = course == null ? null : course.getCertificateTemplateId();

        if (templateId != null) {
            CertificateTemplate template = certificateTemplateRepository.findById(templateId).orElse(null);
            if (template != null) {
                return templatePdfService.renderCertificate(
                        toDetail(template),
                        cert.getRecipientName(),
                        "MoovPark Academy",
                        cert.getCourseTitle(),
                        cert.getIssuedAt() == null ? LocalDate.now() : cert.getIssuedAt().toLocalDate());
            }
            log.warn("Course #{} trỏ tới certificate template #{} không tồn tại — dùng bố cục mặc định",
                    cert.getCourseId(), templateId);
        }

        return pdf.toPdf(defaultHtml(cert, lang), "academy certificate", cert.getId());
    }

    // ──────────────────────────── helpers ────────────────────────────

    /** Điểm lượt đạt cao nhất của bài thi cuối khoá — null nếu khoá không có bài thi. */
    private Integer finalExamScore(Integer courseId, Integer enrollmentId) {
        AcademyQuiz finalExam = quizRepository.findByCourseId(courseId).orElse(null);
        if (finalExam == null) return null;
        return quizAttemptRepository
                .findFirstByEnrollmentIdAndQuizIdAndPassedTrueOrderByScoreDesc(enrollmentId, finalExam.getId())
                .map(AcademyQuizAttempt::getScore)
                .orElse(null);
    }

    /**
     * Mã tra cứu: MPA-&lt;năm&gt;-&lt;enrollmentId 6 chữ số&gt;.
     *
     * <p>WHY dựa trên enrollmentId thay vì số đếm tăng dần? Không cần thêm sequence,
     * và unique được đảm bảo sẵn vì mỗi enrollment chỉ cấp một chứng chỉ.</p>
     */
    private String nextCertificateNo(Integer enrollmentId) {
        return "MPA-%d-%06d".formatted(LocalDate.now().getYear(), enrollmentId);
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v;
        }
        return "—";
    }

    private CertificateTemplateDetail toDetail(CertificateTemplate t) {
        return new CertificateTemplateDetail(
                t.getId(), t.getName(), t.getStatus(), t.getOrientation(), t.getPageSize(),
                t.getPrimaryColor(), t.getAccentColor(), t.getBorderStyle(),
                t.getBackgroundImageUrl(), t.getLogoUrl(), t.getSealImageUrl(),
                t.getHeadingText(), t.getSubheadingText(), t.getBodyText(), t.getFooterText(),
                t.getSignature1Name(), t.getSignature1Title(), t.getSignature1ImageUrl(),
                t.getSignature2Name(), t.getSignature2Title(), t.getSignature2ImageUrl(),
                t.getCreatedAt(), t.getUpdatedAt());
    }

    /**
     * Bố cục mặc định — dùng bảng màu thương hiệu MoovPark.
     *
     * <p>Viết XHTML nghiêm ngặt (thẻ tự đóng, khai báo XML) vì OpenHTMLtoPDF parse
     * bằng XML parser: một thẻ không đóng là hỏng cả file, không phải render xấu.</p>
     */
    private String defaultHtml(AcademyCertificate cert, String lang) {
        String date = cert.getIssuedAt() == null ? "" : cert.getIssuedAt().format(DATE_FMT);
        String scoreSuffix = cert.getFinalScore() == null ? ""
                : esc(AcademyCertificateI18n.t(lang, AcademyCertificateI18n.Key.SCORE_PREFIX)) + cert.getFinalScore() + "%";
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <html xmlns="http://www.w3.org/1999/xhtml"><head><meta charset="UTF-8"/>
                <style>
                  @page { size: A4 landscape; margin: 0; }
                  body { margin: 0; font-family: 'DejaVu Sans', sans-serif; color: #0b1f3a; }
                  .frame { margin: 14mm; border: 3px solid #074694; padding: 10mm 14mm;
                           height: calc(100%% - 28mm); box-sizing: border-box; text-align: center; }
                  .brand { font-size: 13pt; letter-spacing: 3px; color: #50cddf; font-weight: bold; }
                  .heading { font-size: 30pt; font-weight: bold; margin-top: 10mm; letter-spacing: 1px; }
                  .sub { font-size: 12pt; color: #4b5563; margin-top: 6mm; }
                  .name { font-size: 26pt; font-weight: bold; margin-top: 5mm; color: #074694; }
                  .rule { border-bottom: 1px solid #b0d6f7; width: 60%%; margin: 4mm auto 0 auto; }
                  .course { font-size: 15pt; margin-top: 7mm; }
                  .course strong { color: #0b1f3a; }
                  .meta { font-size: 10pt; color: #6b7280; margin-top: 12mm; }
                  .no { font-size: 9pt; color: #9ca3af; margin-top: 2mm; }
                </style></head><body>
                  <div class="frame">
                    <div class="brand">MOOVPARK ACADEMY</div>
                    <div class="heading">%s</div>
                    <div class="sub">%s</div>
                    <div class="name">%s</div>
                    <div class="rule"></div>
                    <div class="course">%s<br/><strong>%s</strong></div>
                    <div class="meta">%s %s%s</div>
                    <div class="no">%s %s</div>
                  </div>
                </body></html>
                """.formatted(
                esc(AcademyCertificateI18n.t(lang, AcademyCertificateI18n.Key.HEADING)),
                esc(AcademyCertificateI18n.t(lang, AcademyCertificateI18n.Key.SUB)),
                esc(cert.getRecipientName()),
                esc(AcademyCertificateI18n.t(lang, AcademyCertificateI18n.Key.COURSE_PREFIX)),
                esc(cert.getCourseTitle()),
                esc(AcademyCertificateI18n.t(lang, AcademyCertificateI18n.Key.DATE_PREFIX)),
                esc(date),
                scoreSuffix,
                esc(AcademyCertificateI18n.t(lang, AcademyCertificateI18n.Key.CERT_NO_PREFIX)),
                esc(cert.getCertificateNo()));
    }
}
