package com.moovpark.moovparkbackend.services.executive;

import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.BranchMatrixResponse;
import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.MetricColumn;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ExecutiveDashboardExportServiceTest {

    private final ExecutiveDashboardService dashboardService = mock(ExecutiveDashboardService.class);
    private final PdfRenderSupport pdfRenderSupport = mock(PdfRenderSupport.class);
    private final ExecutiveDashboardExportService service =
            new ExecutiveDashboardExportService(dashboardService, pdfRenderSupport);
    private final User caller = mock(User.class);

    @Test
    void xlsxContainsMetadataAndMatrixValues() throws Exception {
        when(dashboardService.getBranchMatrix(any(), any(), any(), any(), any(), anyBoolean(), any())).thenReturn(matrix());

        byte[] bytes = service.exportXlsx(caller, LocalDate.parse("2026-09-01"),
                LocalDate.parse("2026-09-30"), MetricKey.REVENUE, true);

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            var sheet = workbook.getSheet("Branch Matrix");
            assertThat(sheet.getRow(0).getCell(0).getStringCellValue()).contains("Executive Branch Matrix");
            assertThat(sheet.getRow(5).getCell(0).getStringCellValue()).isEqualTo("District 1");
            assertThat(sheet.getRow(5).getCell(1).getNumericCellValue()).isEqualTo(125_000_000d);
        }
    }

    @Test
    void pdfUsesSharedUnicodeRenderer() {
        when(dashboardService.getBranchMatrix(any(), any(), any(), any(), any(), anyBoolean(), any())).thenReturn(matrix());
        when(pdfRenderSupport.toPdf(anyString(), anyString(), isNull())).thenReturn(new byte[]{1, 2, 3});

        assertThat(service.exportPdf(caller, LocalDate.parse("2026-09-01"),
                LocalDate.parse("2026-09-30"), null, true)).containsExactly(1, 2, 3);
        verify(pdfRenderSupport).toPdf(argThat(html -> html.contains("District 1") && html.contains("125000000")),
                eq("executive branch matrix"), isNull());
    }

    private BranchMatrixResponse matrix() {
        MetricCell cell = new MetricCell(new BigDecimal("125000000"), new BigDecimal("100000000"), 25d, 90d);
        return new BranchMatrixResponse(
                List.of(new MetricColumn(MetricKey.REVENUE, MetricDirection.HIGHER_IS_BETTER)),
                List.of(new BranchMatrixRow(7, "District 1", false, Map.of(MetricKey.REVENUE, cell))),
                "VND", LocalDate.parse("2026-09-01"), LocalDate.parse("2026-09-30"),
                Instant.parse("2026-09-30T08:00:00Z"), List.of());
    }
}
