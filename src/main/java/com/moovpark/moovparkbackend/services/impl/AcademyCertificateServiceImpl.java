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
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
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

    /**
     * Logo MoovPark (nền trong suốt) nhúng thẳng base64 vào HTML — KHÔNG qua
     * {@link PdfRenderSupport#resolveImageSrc}: đó là hàm cho ảnh TENANT tải lên
     * (path tương đối dưới {@code uploadBaseDir}); đây là tài sản thương hiệu đóng
     * gói sẵn trong JAR, base64 tự chứa nên chạy giống hệt ở mọi môi trường
     * (dev/Docker), không phụ thuộc đường dẫn ổ đĩa hay mạng.
     */
    private static final String MOOVPARK_LOGO_DATA_URI = loadClasspathImageDataUri("/certificates/moovpark-logo.png");

    private static String loadClasspathImageDataUri(String classpathPath) {
        try (InputStream in = AcademyCertificateServiceImpl.class.getResourceAsStream(classpathPath)) {
            if (in == null) return null;
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(in.readAllBytes());
        } catch (Exception e) {
            return null;
        }
    }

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

    /**
     * {@code AcademyCertificate.courseTitle} là SNAPSHOT tại thời điểm cấp (xem javadoc
     * {@link AcademyCertificateResponse}) — cố ý để không đổi ngược tên khi khoá bị sửa
     * sau này. Nhưng snapshot chỉ lưu 1 chuỗi (ngôn ngữ gốc lúc cấp), nên hiển thị luôn
     * dịch SỐNG từ {@code AcademyCourse.titleI18n} theo {@code lang} người xem; snapshot
     * chỉ dùng khi khoá đã bị xoá (không còn gì để dịch).
     */
    @Override
    @Transactional(readOnly = true)
    public List<AcademyCertificateResponse> listMine(Integer userId, String lang) {
        return certificateRepository.findByUserIdOrderByIssuedAtDesc(userId).stream()
                .map(c -> {
                    AcademyCourse course = courseRepository.findById(c.getCourseId()).orElse(null);
                    String title = course == null ? c.getCourseTitle()
                            : LocalizationHelper.pick(course.getTitleI18n(), course.getTitle(), lang, course.getSourceLang());
                    return new AcademyCertificateResponse(
                            c.getId(), c.getCourseId(),
                            course == null ? null : course.getSlug(),
                            c.getCertificateNo(), c.getRecipientName(), title,
                            c.getIssuedAt(), c.getFinalScore());
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] renderPdf(Integer certificateId, Integer userId, String lang) {
        AcademyCertificate cert = certificateRepository.findById(certificateId)
                .orElseThrow(() -> new ResourceNotFoundException("Certificate not found #" + certificateId));

        // Server-authoritative: chứng chỉ mang tên người khác không được tải về.
        if (!cert.getUserId().equals(userId)) {
            throw new BusinessException("This certificate does not belong to you.");
        }

        AcademyCourse course = courseRepository.findById(cert.getCourseId()).orElse(null);
        Integer templateId = course == null ? null : course.getCertificateTemplateId();
        // Dịch sống theo `lang` thay vì snapshot — xem javadoc listMine() ở trên.
        String courseTitle = course == null ? cert.getCourseTitle()
                : LocalizationHelper.pick(course.getTitleI18n(), course.getTitle(), lang, course.getSourceLang());

        if (templateId != null) {
            CertificateTemplate template = certificateTemplateRepository.findById(templateId).orElse(null);
            if (template != null) {
                return templatePdfService.renderCertificate(
                        toDetail(template),
                        cert.getRecipientName(),
                        "MoovPark Academy",
                        courseTitle,
                        cert.getIssuedAt() == null ? LocalDate.now() : cert.getIssuedAt().toLocalDate());
            }
            log.warn("Course #{} trỏ tới certificate template #{} không tồn tại — dùng bố cục mặc định",
                    cert.getCourseId(), templateId);
        }

        return pdf.toPdf(defaultHtml(cert, lang, courseTitle), "academy certificate", cert.getId());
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
     * Bố cục mặc định — dùng bảng màu + logo thương hiệu MoovPark thật (không phải
     * text giả lập nữa).
     *
     * <p>2 mảng màu góc (cyan + cam) nhại lại nét chevron trong logo; con dấu tròn
     * là CSS thuần ({@code border-radius:50%%}), không phải ảnh, nên không phụ
     * thuộc file nào khác ngoài logo đã nhúng base64.</p>
     *
     * <p>WHY z-index tường minh trên {@code .corner}: OpenHTMLtoPDF vẽ phần tử
     * absolute KHÔNG z-index <b>không</b> đè lên phần tử relative đứng sau trong
     * HTML (ngược CSS chuẩn) — xem cùng ghi chú ở {@link CertificateTemplatePdfService}.
     * Ép góc màu xuống dưới (0), nội dung chữ nổi lên trên (1) để chắc chắn không
     * bao giờ bị che dù renderer có đổi hành vi.</p>
     *
     * <p>Viết XHTML nghiêm ngặt (thẻ tự đóng, khai báo XML) vì OpenHTMLtoPDF parse
     * bằng XML parser: một thẻ không đóng là hỏng cả file, không phải render xấu.</p>
     */
    private String defaultHtml(AcademyCertificate cert, String lang, String courseTitle) {
        String date = cert.getIssuedAt() == null ? "" : cert.getIssuedAt().format(DATE_FMT);
        String scoreSuffix = cert.getFinalScore() == null ? ""
                : esc(AcademyCertificateI18n.t(lang, AcademyCertificateI18n.Key.SCORE_PREFIX)) + cert.getFinalScore() + "%";
        String logoTag = MOOVPARK_LOGO_DATA_URI == null ? ""
                : "<img class=\"logo\" src=\"" + MOOVPARK_LOGO_DATA_URI + "\"/>";
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <html xmlns="http://www.w3.org/1999/xhtml"><head><meta charset="UTF-8"/>
                <style>
                  @page { size: A4 landscape; margin: 0; }
                  body { margin: 0; font-family: 'DejaVu Sans', sans-serif; color: #1f2937;
                         background: #fbf7ef; }
                  .frame { position: relative; margin: 10mm; padding: 8mm 18mm 11mm;
                           height: calc(100%% - 20mm); box-sizing: border-box; text-align: center;
                           background: #fffefb; border: 2px solid #074694;
                           box-shadow: inset 0 0 0 3px #ffffff, inset 0 0 0 6px #f5a623,
                                       inset 0 0 0 8px #074694; }
                  .corner { position: absolute; width: 0; height: 0; z-index: 0; }
                  .corner-tl { top: -2px; left: -2px; border-top: 18mm solid #50cddf;
                               border-right: 18mm solid transparent; }
                  .corner-br { bottom: -2px; right: -2px; border-bottom: 18mm solid #f5a623;
                               border-left: 18mm solid transparent; }
                  .content { position: relative; z-index: 1; }
                  .logo { max-height: 46px; margin-top: 2mm; }
                  .heading { font-size: 27pt; font-weight: bold; letter-spacing: 3px;
                             color: #074694; margin: 7mm 0 2mm; }
                  .accent-rule { width: 130px; height: 3px; background: #f5a623;
                                 margin: 0 auto 8mm; }
                  .sub { font-size: 11pt; color: #6b7280; letter-spacing: 2px;
                         text-transform: uppercase; }
                  .name { font-size: 30pt; font-weight: bold; color: #e8752e;
                          margin: 5mm 0 2mm; }
                  .name-rule { width: 55%%; height: 1px; background: #d8dee8;
                               margin: 0 auto 6mm; }
                  .course { font-size: 13pt; color: #374151; line-height: 1.6; }
                  .course strong { color: #0b1f3a; }
                  .seal { display: inline-block; width: 60px; height: 60px; line-height: 60px;
                          border-radius: 50%%; background: #074694; border: 3px solid #f5a623;
                          color: #ffffff; font-size: 26px; font-weight: bold; margin-top: 8mm; }
                  .meta { font-size: 9.5pt; color: #6b7280; margin-top: 4mm; }
                  .no { font-size: 8.5pt; color: #9ca3af; margin-top: 1.5mm; }
                </style></head><body>
                  <div class="frame">
                    <div class="corner corner-tl"></div>
                    <div class="corner corner-br"></div>
                    <div class="content">
                      %s
                      <div class="heading">%s</div>
                      <div class="accent-rule"></div>
                      <div class="sub">%s</div>
                      <div class="name">%s</div>
                      <div class="name-rule"></div>
                      <div class="course">%s<br/><strong>%s</strong></div>
                      <div class="seal">&#10003;</div>
                      <div class="meta">%s %s%s</div>
                      <div class="no">%s %s</div>
                    </div>
                  </div>
                </body></html>
                """.formatted(
                logoTag,
                esc(AcademyCertificateI18n.t(lang, AcademyCertificateI18n.Key.HEADING)),
                esc(AcademyCertificateI18n.t(lang, AcademyCertificateI18n.Key.SUB)),
                esc(cert.getRecipientName()),
                esc(AcademyCertificateI18n.t(lang, AcademyCertificateI18n.Key.COURSE_PREFIX)),
                esc(courseTitle),
                esc(AcademyCertificateI18n.t(lang, AcademyCertificateI18n.Key.DATE_PREFIX)),
                esc(date),
                scoreSuffix,
                esc(AcademyCertificateI18n.t(lang, AcademyCertificateI18n.Key.CERT_NO_PREFIX)),
                esc(cert.getCertificateNo()));
    }
}
