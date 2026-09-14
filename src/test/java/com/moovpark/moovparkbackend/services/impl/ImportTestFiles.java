package com.moovpark.moovparkbackend.services.impl;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;

/**
 * Helper test: template tai ve (dot A) CHI co header — dong vi du nam o sheet Huong dan.
 * Test round-trip header da ngon ngu can nap du lieu vao sheet du lieu → ghi them dong
 * o day. Dung ten DA DOI so voi vi du de khong dinh rao "dong vi du" cua service.
 */
final class ImportTestFiles {
    private ImportTestFiles() {}

    static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    /** Ghi cac dong vao sheet theo INDEX (0-based), bat dau tu dong 1 (dong 0 = header). */
    static byte[] withRows(byte[] template, Map<Integer, List<String[]>> rowsBySheet) {
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(template));
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (Map.Entry<Integer, List<String[]>> e : rowsBySheet.entrySet()) {
                Sheet sheet = wb.getSheetAt(e.getKey());
                int r = 1;
                for (String[] values : e.getValue()) {
                    Row row = sheet.createRow(r++);
                    for (int c = 0; c < values.length; c++) row.createCell(c).setCellValue(values[c]);
                }
            }
            wb.write(out);
            return out.toByteArray();
        } catch (java.io.IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    static MockMultipartFile file(byte[] bytes) {
        return new MockMultipartFile("file", "template.xlsx", XLSX, bytes);
    }

    /** Doi moi o co gia tri nam trong {@code sampleValues} thanh "Test <gia tri>" — giu tham chieu cheo giua cac sheet. */
    static Map<Integer, List<String[]>> deSample(Map<Integer, List<String[]>> rows, java.util.Set<String> sampleValues) {
        Map<Integer, List<String[]>> out = new java.util.HashMap<>();
        for (Map.Entry<Integer, List<String[]>> e : rows.entrySet()) {
            List<String[]> list = new java.util.ArrayList<>();
            for (String[] row : e.getValue()) {
                String[] copy = row.clone();
                for (int i = 0; i < copy.length; i++) {
                    if (copy[i] != null && sampleValues.contains(copy[i])) copy[i] = "Test " + copy[i];
                }
                list.add(copy);
            }
            out.put(e.getKey(), list);
        }
        return out;
    }
}
