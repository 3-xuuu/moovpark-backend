package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmResponses.ImportReport;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.ImportRowError;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.services.crm.CrmContactService.UpsertCommand;
import com.moovpark.moovparkbackend.utils.ExcelImportSupport;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Nhập danh sách khách từ file Excel (.xlsx) vào CRM, có chế độ xem trước.
 *
 * <p>Luật nhập (pháp lý — NĐ 13/2023): mỗi dòng PHẢI có nguồn/lý do được phép liên hệ, hoặc từ cột
 * {@code consent_note} của chính dòng đó, hoặc từ một câu nhập chung khi tải file lên. Không có thì dòng bị từ chối;
 * thiếu cả hai thì cả file bị từ chối. Danh sách mua ngoài không được nhập.</p>
 *
 * <p>Nhận diện cột theo tên tiêu đề (không phân biệt hoa/thường, dấu tiếng Việt), nên file có tiêu đề tiếng Việt
 * hay tiếng Anh đều đọc được. Chạy lại cùng một file không tạo trùng (upsert theo email).</p>
 *
 * <p>Không bao một transaction quanh cả file: mỗi dòng tự có transaction trong {@link CrmContactService#upsert};
 * một dòng hỏng không làm mất cả lô, và vì idempotent nên chạy lại là an toàn.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmImportService {

    static final int MAX_ROWS = 5000;
    private static final int MAX_FILE_MB = 5;
    private static final int MAX_REPORTED_ERRORS = 50;

    private enum Col { EMAIL, CENTER, CONTACT, PHONE, PROVINCE, COUNTRY, CONSENT }

    /** Tên tiêu đề (đã chuẩn hoá bỏ dấu, chữ thường) → cột logic. */
    private static final Map<String, Col> HEADERS = Map.ofEntries(
            Map.entry("email", Col.EMAIL), Map.entry("e-mail", Col.EMAIL), Map.entry("mail", Col.EMAIL),
            Map.entry("center_name", Col.CENTER), Map.entry("center", Col.CENTER),
            Map.entry("ten trung tam", Col.CENTER), Map.entry("trung tam", Col.CENTER),
            Map.entry("contact_name", Col.CONTACT), Map.entry("contact", Col.CONTACT), Map.entry("name", Col.CONTACT),
            Map.entry("nguoi lien he", Col.CONTACT), Map.entry("ten", Col.CONTACT),
            Map.entry("phone", Col.PHONE), Map.entry("sdt", Col.PHONE),
            Map.entry("so dien thoai", Col.PHONE), Map.entry("dien thoai", Col.PHONE),
            Map.entry("province", Col.PROVINCE), Map.entry("tinh", Col.PROVINCE),
            Map.entry("tinh/thanh", Col.PROVINCE), Map.entry("thanh pho", Col.PROVINCE),
            Map.entry("country", Col.COUNTRY), Map.entry("quoc gia", Col.COUNTRY),
            Map.entry("consent_note", Col.CONSENT), Map.entry("consent", Col.CONSENT),
            Map.entry("nguon", Col.CONSENT), Map.entry("nguon du lieu", Col.CONSENT));

    private final CrmContactService contactService;
    private final CrmContactRepository contactRepository;

    /**
     * @param dryRun      true: chỉ đếm và báo lỗi, không ghi
     * @param defaultNote nguồn/đồng ý dùng cho dòng không có cột riêng; có thể null nếu mọi dòng đều có
     */
    public ImportReport importXlsx(MultipartFile file, boolean dryRun, String defaultNote) {
        ExcelImportSupport.validateXlsx(file, "Chưa chọn file", "Chỉ nhận file Excel .xlsx");
        ExcelImportSupport.assertFileSize(file, MAX_FILE_MB, "File quá lớn (tối đa " + MAX_FILE_MB + " MB)");

        String fallbackNote = defaultNote == null || defaultNote.isBlank() ? null : defaultNote.trim();
        DataFormatter formatter = new DataFormatter();

        try (Workbook workbook = ExcelImportSupport.openWorkbook(file,
                "File không đúng định dạng .xlsx", "Không đọc được file")) {
            Sheet sheet = workbook.getSheetAt(0);
            Map<Col, Integer> columns = readHeader(sheet.getRow(sheet.getFirstRowNum()), formatter);
            if (!columns.containsKey(Col.EMAIL)) {
                throw new BusinessException("CRM_IMPORT_NO_EMAIL", "File cần có cột email");
            }
            if (!columns.containsKey(Col.CONSENT) && fallbackNote == null) {
                throw new BusinessException("CRM_IMPORT_NO_CONSENT",
                        "Cần cột nguồn/đồng ý (consent_note) hoặc nhập một câu nguồn chung khi tải file lên");
            }
            return process(sheet, columns, formatter, dryRun, fallbackNote);
        } catch (java.io.IOException e) {
            throw new BusinessException("Không đọc được file");
        }
    }

    private ImportReport process(Sheet sheet, Map<Col, Integer> columns, DataFormatter formatter,
                                 boolean dryRun, String fallbackNote) {
        int firstDataRow = sheet.getFirstRowNum() + 1;
        int lastRow = sheet.getLastRowNum();
        if (lastRow - firstDataRow + 1 > MAX_ROWS) {
            throw new BusinessException("CRM_IMPORT_TOO_MANY_ROWS", "Tối đa " + MAX_ROWS + " dòng mỗi lần nhập");
        }

        int total = 0, created = 0, existing = 0, errorCount = 0;
        List<ImportRowError> errors = new ArrayList<>();
        // Ở chế độ xem trước chưa ghi gì, nên phải tự nhớ email đã gặp trong file để dòng lặp không bị đếm là "mới" hai lần.
        Set<String> seenInFile = new HashSet<>();

        for (int r = firstDataRow; r <= lastRow; r++) {
            Row row = sheet.getRow(r);
            if (ExcelImportSupport.isBlankRow(row, columns.values(), formatter)) continue;
            total++;
            int excelRow = r + 1;

            String email = ExcelImportSupport.cell(row, columns.get(Col.EMAIL), formatter);
            String note = firstNonBlank(ExcelImportSupport.cell(row, columns.get(Col.CONSENT), formatter), fallbackNote);
            if (note == null) {
                errorCount++;
                addError(errors, excelRow, "Thiếu nguồn/đồng ý nhận thư");
                continue;
            }
            try {
                String normalized = CrmContactService.normalizeEmail(email);
                var known = contactRepository.findByEmail(normalized);
                // Địa chỉ đã xoá theo GDPR bị chặn: báo ngay cả ở chế độ xem trước để kết quả xem trước khớp với lần nhập thật.
                if (known.isPresent() && known.get().getErasedAt() != null) {
                    errorCount++;
                    addError(errors, excelRow, "Địa chỉ đã bị xoá theo yêu cầu của chủ dữ liệu (GDPR), bị chặn nhập lại");
                    continue;
                }
                String phone = ExcelImportSupport.cell(row, columns.get(Col.PHONE), formatter);
                String country = ExcelImportSupport.cell(row, columns.get(Col.COUNTRY), formatter);
                // TC-M-13: a phone that cannot be normalised is almost always a typo
                // ("abc-xyz"); reject the row instead of importing an unmatchable contact.
                if (phone != null && !phone.isBlank()
                        && com.moovpark.moovparkbackend.utils.PhoneCanonicalizer.toE164(phone, country).isEmpty()) {
                    errorCount++;
                    addError(errors, excelRow, "Số điện thoại không hợp lệ");
                    continue;
                }
                boolean alreadyKnown = !seenInFile.add(IdentityBlindIndex.hashOf(normalized)) || known.isPresent();
                if (!dryRun) {
                    contactService.upsert(new UpsertCommand(normalized,
                            ExcelImportSupport.cell(row, columns.get(Col.CENTER), formatter),
                            ExcelImportSupport.cell(row, columns.get(Col.CONTACT), formatter),
                            phone,
                            ExcelImportSupport.cell(row, columns.get(Col.PROVINCE), formatter),
                            country,
                            CrmSource.IMPORT, null, null, note));
                }
                // Đếm SAU khi upsert thành công: upsert có thể từ chối dòng (đã xoá, thiếu căn cứ GDPR) và không được vừa
                // tính là "mới" vừa tính là lỗi.
                if (alreadyKnown) {
                    existing++;
                } else {
                    created++;
                }
            } catch (BusinessException invalid) {
                errorCount++;
                addError(errors, excelRow, importReason(invalid));
            }
        }
        return new ImportReport(dryRun, total, created, existing, errorCount, errors);
    }

    /** Lý do hiện cho người nhập file: phân biệt email hỏng với các từ chối theo GDPR thay vì báo chung "Email không hợp lệ". */
    private static String importReason(BusinessException e) {
        return switch (e.getErrorCode() == null ? "" : e.getErrorCode()) {
            case "CRM_CONTACT_ERASED" -> "Địa chỉ đã bị xoá theo yêu cầu của chủ dữ liệu (GDPR), bị chặn nhập lại";
            case "CRM_GDPR_BASIS_REQUIRED" -> "Khách ở nước GDPR cần ghi cơ sở pháp lý (nguồn dữ liệu và căn cứ đồng ý)";
            default -> "Email không hợp lệ";
        };
    }

    private Map<Col, Integer> readHeader(Row header, DataFormatter formatter) {
        if (header == null) throw new BusinessException("File trống");
        Map<Col, Integer> columns = new EnumMap<>(Col.class);
        for (int i = 0; i < header.getLastCellNum(); i++) {
            Col col = HEADERS.get(ExcelImportSupport.normalize(ExcelImportSupport.cell(header, i, formatter)));
            if (col != null) columns.putIfAbsent(col, i);
        }
        return columns;
    }

    private static void addError(List<ImportRowError> errors, int row, String reason) {
        if (errors.size() < MAX_REPORTED_ERRORS) errors.add(new ImportRowError(row, reason));
    }

    private static String firstNonBlank(String a, String b) {
        return a != null && !a.isBlank() ? a : b;
    }
}
