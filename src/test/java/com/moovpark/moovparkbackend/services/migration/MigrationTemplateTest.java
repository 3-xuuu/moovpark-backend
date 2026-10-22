package com.moovpark.moovparkbackend.services.migration;

import com.moovpark.moovparkbackend.services.migration.MigrationModels.Mapping;
import com.moovpark.moovparkbackend.services.migration.MigrationModels.SheetProfile;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * File mẫu sinh từ catalog phải khớp 100% khi tải lại: từng tiêu đề cột được matcher nhận đúng trường đã sinh ra nó,
 * và mỗi sheet được nhận đúng loại dữ liệu. Đổi nhãn trong MigrationField làm đỏ test này thay vì âm thầm làm hỏng mẫu.
 */
class MigrationTemplateTest {

    private static final Map<String, String> ENTITY_BY_SHEET_VI = Map.of(
            "Học viên", "STUDENT", "Lớp học", "CLASS", "Giáo viên", "TEACHER", "Khách tiềm năng", "LEAD");
    private static final Map<String, String> ENTITY_BY_SHEET_EN = Map.of(
            "Students", "STUDENT", "Classes", "CLASS", "Teachers", "TEACHER", "Leads", "LEAD");

    @ParameterizedTest
    @ValueSource(strings = {"vi", "en"})
    void everyHeaderIsRecognisedAsTheFieldThatProducedIt_andEverySheetGetsItsEntity(String lang) throws IOException {
        boolean vi = lang.equals("vi");
        Map<String, String> expectedEntity = vi ? ENTITY_BY_SHEET_VI : ENTITY_BY_SHEET_EN;
        try (Workbook wb = MigrationWorkbook.open(MigrationTemplate.build(lang), "t.xlsx")) {
            assertThat(wb.getSheetName(0)).isEqualTo(MigrationTemplate.guideSheetName(vi));
            assertThat(wb.getNumberOfSheets()).isEqualTo(1 + expectedEntity.size());
            for (int i = 1; i < wb.getNumberOfSheets(); i++) {
                Sheet sheet = wb.getSheetAt(i);
                Row header = sheet.getRow(0);
                List<String> headers = new ArrayList<>();
                for (int c = 0; c < header.getLastCellNum(); c++) headers.add(header.getCell(c).getStringCellValue());
                // Mỗi tiêu đề → một trường, không trùng nhau (nếu trùng, cột sau bị bỏ khi khớp tự động).
                List<MigrationField> matched = headers.stream().map(MigrationHeaderMatcher::match).toList();
                assertThat(matched).as("%s headers %s", sheet.getSheetName(), headers).doesNotContainNull().doesNotHaveDuplicates();
                SheetProfile p = new SheetProfile(i, sheet.getSheetName(), 0, headers, List.of(), 1);
                Mapping mapping = MigrationHeaderMatcher.heuristic(List.of(p));
                assertThat(mapping.sheets.get(sheet.getSheetName()).entity).as(sheet.getSheetName())
                        .isEqualTo(expectedEntity.get(sheet.getSheetName()));
                assertThat(mapping.sheets.get(sheet.getSheetName()).columns).hasSize(headers.size());
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"vi", "en"})
    void emptyTemplateProfilesToNothing_soUnusedSheetsAndTheGuideAreNeverImported(String lang) throws IOException {
        try (Workbook wb = MigrationWorkbook.open(MigrationTemplate.build(lang), "t.xlsx")) {
            assertThat(MigrationWorkbook.profile(wb)).isEmpty();
        }
    }

    @Test
    void aFilledTemplateImportsOnlyTheSheetsThatHaveData() throws IOException {
        byte[] template = MigrationTemplate.build("vi");
        try (Workbook wb = MigrationWorkbook.open(template, "t.xlsx")) {
            Sheet teachers = wb.getSheet("Giáo viên");
            Row row = teachers.createRow(1);
            row.createCell(0).setCellValue("Trần Văn C");
            row.createCell(1).setCellValue("gv@example.com");
            List<SheetProfile> profiles = MigrationWorkbook.profile(wb);
            assertThat(profiles).extracting(SheetProfile::name).containsExactly("Giáo viên");
            Mapping m = MigrationHeaderMatcher.heuristic(profiles);
            assertThat(m.sheets.get("Giáo viên").columns).containsEntry("0", "teacher.fullName").containsEntry("1", "teacher.email");
        }
    }

    @Test
    void guideSheetNamesAreIgnoredEvenWhenTheyHoldText() throws IOException {
        try (Workbook wb = MigrationWorkbook.open(MigrationTemplate.build("en"), "t.xlsx")) {
            Sheet guide = wb.getSheet(MigrationTemplate.GUIDE_SHEET_EN);
            assertThat(guide.getLastRowNum()).isGreaterThan(10); // có nhiều chữ giải thích + ví dụ
            assertThat(MigrationWorkbook.isTemplateGuide(guide.getSheetName())).isTrue();
            assertThat(MigrationWorkbook.isTemplateGuide("Students")).isFalse();
        }
    }
}
