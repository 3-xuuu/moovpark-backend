package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.response.BulkImportResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.LessonRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.RevalidationService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.ResolvedQuota;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/**
 * San loi bang FILE THAT — nhung gi user thuc su upload, khong phai template nguyen ban.
 *
 * <p>WHY can bo test nay: round-trip template ({@link AcademicImportServiceImplTest}) chi
 * chung minh he thong doc duoc chinh file no sinh ra. User thi xoa dong vi du, xoa cot,
 * xoa han 1 sheet, doi ten sheet, hoac upload nham file khong phai .xlsx. Moi truong hop
 * do phai ra loi CO NGHIA (4xx co thong bao) chu khong duoc thanh 500 — 500 khong noi cho
 * user biet phai sua gi, va bat ho goi ho tro.</p>
 */
class AcademicImportRealWorldFileTest {

    private static final int PARTNER_ID = 3;

    private AcademicImportServiceImpl service;

    @BeforeEach
    void setUp() {
        AcademicProgramRepository programRepository = mock(AcademicProgramRepository.class);
        CourseRepository courseRepository = mock(CourseRepository.class);
        LessonRepository lessonRepository = mock(LessonRepository.class);
        PartnerRepository partnerRepository = mock(PartnerRepository.class);
        PlanQuotaValidator quotaValidator = mock(PlanQuotaValidator.class);
        RevalidationService revalidationService = mock(RevalidationService.class);
        ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);

        when(programRepository.findByPartnerId(PARTNER_ID)).thenReturn(List.of());
        when(courseRepository.findByPartnerId(PARTNER_ID)).thenReturn(List.of());
        when(lessonRepository.findByCourseIdIn(any())).thenReturn(List.of());

        Partner partner = new Partner();
        partner.setSourceLang("vi");
        when(partnerRepository.findById(PARTNER_ID)).thenReturn(Optional.of(partner));

        when(quotaValidator.resolve(eq(QuotaResource.PROGRAM), anyInt()))
                .thenReturn(new ResolvedQuota(QuotaResource.PROGRAM, "Professional", -1, 0));

        service = new AcademicImportServiceImpl(
                programRepository, courseRepository, lessonRepository, partnerRepository,
                quotaValidator, revalidationService, eventPublisher, new ObjectMapper(),
                mock(ImportJobRecorder.class));
    }

    @Test
    void garbageBytesNamedXlsx_giveReadableErrorNotCrash() {
        // User keo nham file (CSV/PDF doi duoi, hoac .xls cu). POI nem RuntimeException
        // rieng cua no — KHONG phai IOException — nen catch chi bat IOException se de lot
        // ra ngoai thanh 500 "unexpected error".
        MockMultipartFile file = new MockMultipartFile(
                "file", "kehoach.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "ten chuong trinh,ten khoa\nA,B\n".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> service.importAcademic(file, PARTNER_ID, false, "vi"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void emptyBytesNamedXlsx_giveReadableErrorNotCrash() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "trong.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                new byte[]{ 0x50, 0x4B, 0x03, 0x04 }); // header ZIP cut ngang

        assertThatThrownBy(() -> service.importAcademic(file, PARTNER_ID, false, "vi"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void workbookWithUnrelatedSheets_givesReadableErrorNotCrash() {
        // User tu tao file cua rieng ho, khong dung template.
        byte[] xlsx = workbook(wb -> {
            Sheet s = wb.createSheet("Sheet1");
            s.createRow(0).createCell(0).setCellValue("Danh sách khóa");
            s.createRow(1).createCell(0).setCellValue("Starters 1");
        });

        assertThatThrownBy(() -> service.importAcademic(mp(xlsx), PARTNER_ID, false, "vi"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void onlyLessonsSheetFilled_doesNotCrash() {
        // User chi muon them bai hoc vao khoa da co: xoa han 2 sheet dau.
        byte[] xlsx = workbook(wb -> {
            Sheet s = wb.createSheet("Bài học");
            Row h = s.createRow(0);
            h.createCell(0).setCellValue("Tên khóa học *");
            h.createCell(1).setCellValue("Tên bài học *");
            h.createCell(2).setCellValue("Mô tả bài học");
            h.createCell(3).setCellValue("Hoạt động");
            Row r = s.createRow(1);
            r.createCell(0).setCellValue("Khóa không tồn tại");
            r.createCell(1).setCellValue("Bài 1");
            r.createCell(2).setCellValue("");
            r.createCell(3).setCellValue("Hát");
        });

        BulkImportResult result = service.importAcademic(mp(xlsx), PARTNER_ID, false, "vi");
        // Khoa khong ton tai -> loi DONG co huong dan, khong phai no ca file.
        assertThat(result.errors()).isEqualTo(1);
        assertThat(result.rows().get(0).message()).contains("Khóa không tồn tại");
    }

    @Test
    void programsSheetOnly_withBlankRowsAndNumericCells_doesNotCrash() {
        byte[] xlsx = workbook(wb -> {
            Sheet s = wb.createSheet("Chương trình");
            Row h = s.createRow(0);
            h.createCell(0).setCellValue("Tên chương trình *");
            h.createCell(1).setCellValue("Mô tả chương trình");

            s.createRow(1).createCell(0).setCellValue("Toán tư duy");
            s.createRow(2); // dong trong hoan toan giua file
            Row numeric = s.createRow(3);
            numeric.createCell(0).setCellValue(2027);      // user go so lam ten
            numeric.createCell(1).setCellValue(12.5);
            s.createRow(4).createCell(0).setCellValue("   "); // toan khoang trang
        });

        BulkImportResult result = service.importAcademic(mp(xlsx), PARTNER_ID, false, "vi");
        assertThat(result.created()).isEqualTo(2); // "Toán tư duy" + "2027"
    }

    @Test
    void lessonsSheetWithNoActivityColumns_stillCreatesLesson() {
        // User xoa het cot hoat dong vi chua soan giao an chi tiet.
        byte[] xlsx = workbook(wb -> {
            Sheet p = wb.createSheet("Chương trình");
            Row ph = p.createRow(0);
            ph.createCell(0).setCellValue("Tên chương trình *");
            ph.createCell(1).setCellValue("Mô tả chương trình");
            p.createRow(1).createCell(0).setCellValue("Toán tư duy");

            Sheet c = wb.createSheet("Khóa học");
            Row ch = c.createRow(0);
            ch.createCell(0).setCellValue("Tên chương trình *");
            ch.createCell(1).setCellValue("Tên khóa học *");
            Row cr = c.createRow(1);
            cr.createCell(0).setCellValue("Toán tư duy");
            cr.createCell(1).setCellValue("Level 1");

            Sheet l = wb.createSheet("Bài học");
            Row lh = l.createRow(0);
            lh.createCell(0).setCellValue("Tên khóa học *");
            lh.createCell(1).setCellValue("Tên bài học *");
            lh.createCell(2).setCellValue("Mô tả bài học");
            Row lr = l.createRow(1);
            lr.createCell(0).setCellValue("Level 1");
            lr.createCell(1).setCellValue("Bài 1");
        });

        BulkImportResult result = service.importAcademic(mp(xlsx), PARTNER_ID, false, "vi");
        assertThat(result.errors()).isZero();
        assertThat(result.created()).isEqualTo(3);
    }

    @Test
    void templateWithExampleRowsDeleted_reportsNoDataClearly() {
        // User tai template, xoa dong vi du, roi upload nham truoc khi dien gi.
        byte[] template = service.buildTemplate("vi");
        byte[] emptied = stripDataRows(template);

        assertThatThrownBy(() -> service.importAcademic(mp(emptied), PARTNER_ID, false, "vi"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void filledTemplateWithTrailingBlankRows_doesNotCrash() {
        // Excel hay giu lai hang tram dong "rong" co style sau khi user xoa noi dung.
        byte[] xlsx = workbook(wb -> {
            Sheet s = wb.createSheet("Chương trình");
            Row h = s.createRow(0);
            h.createCell(0).setCellValue("Tên chương trình *");
            h.createCell(1).setCellValue("Mô tả chương trình");
            s.createRow(1).createCell(0).setCellValue("Toán tư duy");
            for (int i = 2; i < 200; i++) {
                Row blank = s.createRow(i);
                blank.createCell(0).setCellValue("");
                blank.createCell(1).setCellValue("");
            }
        });

        assertThatCode(() -> service.importAcademic(mp(xlsx), PARTNER_ID, false, "vi"))
                .doesNotThrowAnyException();
    }

    // ───────────────────────── helpers ─────────────────────────

    private MockMultipartFile mp(byte[] bytes) {
        return new MockMultipartFile("file", "user-file.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes);
    }

    private byte[] workbook(java.util.function.Consumer<Workbook> build) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            build.accept(wb);
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Xoa moi dong du lieu, giu nguyen dong tieu de — mo phong template chua dien gi. */
    private byte[] stripDataRows(byte[] xlsx) {
        try (Workbook wb = org.apache.poi.ss.usermodel.WorkbookFactory.create(
                new java.io.ByteArrayInputStream(xlsx));
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int i = 0; i < wb.getNumberOfSheets(); i++) {
                Sheet s = wb.getSheetAt(i);
                for (int r = s.getLastRowNum(); r >= 1; r--) {
                    Row row = s.getRow(r);
                    if (row != null) s.removeRow(row);
                }
            }
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
