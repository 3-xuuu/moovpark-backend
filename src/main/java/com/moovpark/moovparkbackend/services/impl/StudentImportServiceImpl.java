package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.StudentImportResult;
import com.moovpark.moovparkbackend.dto.response.StudentImportResult.RowResult;
import com.moovpark.moovparkbackend.dto.response.StudentImportResult.RowStatus;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.Gender;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.StudentImportService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Import hoc vien hang loat tu Excel.
 *
 * TRIET LY DEDUPE (tra loi truc tiep cau hoi "trung ten qua nhieu thi sao"):
 *   - TEN KHONG PHAI khoa dinh danh — "Nguyen Van An" trung nhau hang loat la binh thuong.
 *   - Phu huynh dedupe theo EMAIL (= username, da unique toan he thong tren bang users).
 *     Trung email -> LINK hoc vien vao phu huynh da co (case "1 phu huynh nhieu con").
 *   - Hoc vien dedupe theo (ten + ngay sinh + phu huynh) -> chong import lai dung 1 dua.
 *   - Trung ten thuan tuy -> cho phep, khong chan.
 *
 * KIEN TRUC 2 PHA dung chung pipeline (DRY):
 *   parse -> validate -> classify (CREATE/LINK/DUPLICATE/ERROR). Pha commit chay y het
 *   pha preview, chi khac: nhung dong CREATE/LINK hop le moi duoc ghi DB.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StudentImportServiceImpl implements StudentImportService {

    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final UserRepository userRepository;
    private final PartnerRepository partnerRepository;
    private final PasswordEncoder passwordEncoder;
    private final PlanQuotaValidator quotaValidator;

    /** Mat khau mac dinh cho tai khoan PH tao qua import — dong nhat voi form tao le. */
    private static final String DEFAULT_PARENT_PASSWORD = "Moovpark@123";

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    /** Cac dinh dang ngay chap nhan khi cell la text (ngoai cell kieu Date that su). */
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("d/M/yyyy"),
            DateTimeFormatter.ofPattern("dd-MM-yyyy")
    );

    // ───────── Cot logic cua file (map theo header, KHONG cung index) ─────────
    private enum Col { STUDENT_NAME, DOB, GENDER, PARENT_NAME, PARENT_PHONE, PARENT_EMAIL, PARENT_ADDRESS }

    private static final String[] TEMPLATE_HEADERS = {
            "Họ và tên học viên *",
            "Ngày sinh (yyyy-MM-dd)",
            "Giới tính (Nam/Nữ)",
            "Họ và tên phụ huynh *",
            "SĐT phụ huynh *",
            "Email phụ huynh *",
            "Địa chỉ phụ huynh"
    };

    // ══════════════════════════════ TEMPLATE ══════════════════════════════

    @Override
    public byte[] buildTemplate() {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Học viên");

            // Header style: bold + nen xam de phan biet voi data.
            CellStyle headerStyle = wb.createCellStyle();
            Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            Row header = sheet.createRow(0);
            for (int i = 0; i < TEMPLATE_HEADERS.length; i++) {
                Cell c = header.createCell(i);
                c.setCellValue(TEMPLATE_HEADERS[i]);
                c.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, 26 * 256); // ~26 ky tu
            }

            // 1 dong vi du de user biet dien gi vao dau.
            Row example = sheet.createRow(1);
            example.createCell(0).setCellValue("Nguyễn Văn An");
            example.createCell(1).setCellValue("2015-09-01");
            example.createCell(2).setCellValue("Nam");
            example.createCell(3).setCellValue("Nguyễn Văn Bố");
            example.createCell(4).setCellValue("0901234567");
            example.createCell(5).setCellValue("phuhuynh.an@email.com");
            example.createCell(6).setCellValue("123 Đường ABC, Quận 1");

            // Sheet huong dan — giai thich quy tac dedupe cho nguoi nhap lieu.
            Sheet guide = wb.createSheet("Hướng dẫn");
            String[] notes = {
                    "HƯỚNG DẪN IMPORT HỌC VIÊN",
                    "",
                    "1. Cột có dấu * là BẮT BUỘC: Họ tên học viên, Họ tên phụ huynh, SĐT, Email phụ huynh.",
                    "2. Email phụ huynh là KHÓA định danh phụ huynh:",
                    "   - Nếu email đã tồn tại trong trung tâm → học viên được GẮN vào phụ huynh đó (1 phụ huynh nhiều con).",
                    "   - Nếu email mới → hệ thống tạo tài khoản phụ huynh mới (mật khẩu mặc định: " + DEFAULT_PARENT_PASSWORD + ").",
                    "3. TRÙNG TÊN học viên là bình thường, KHÔNG bị chặn. Hệ thống chỉ coi là trùng khi cùng Tên + Ngày sinh + Phụ huynh.",
                    "4. Ngày sinh định dạng yyyy-MM-dd (ví dụ 2015-09-01) hoặc dd/MM/yyyy.",
                    "5. Giới tính: Nam hoặc Nữ.",
                    "6. KHÔNG xóa / đổi tên dòng tiêu đề (dòng 1). Nhập dữ liệu từ dòng 2 trở đi.",
                    "7. Quy trình: tải file này → điền → upload → XEM TRƯỚC kết quả → bấm Xác nhận import."
            };
            for (int i = 0; i < notes.length; i++) {
                guide.createRow(i).createCell(0).setCellValue(notes[i]);
            }
            guide.setColumnWidth(0, 90 * 256);

            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            log.error("Failed to build student import template", e);
            throw new BusinessException("Không thể tạo file mẫu.");
        }
    }

    // ══════════════════════════════ IMPORT ══════════════════════════════

    @Override
    @Transactional
    public StudentImportResult importStudents(MultipartFile file, Integer partnerId, boolean commit) {
        validateFile(file);
        int rootTenantId = resolveRootTenantId(partnerId);

        // Quota gate (plan_limits): chan import vuot tran HS cua goi — ke ca khi
        // user lach qua import thay vi tao le. Headroom snapshot 1 lan (toan bo
        // import = 1 transaction). projectedNewStudents dem moi dong se tao HS
        // (CREATE + LINK). Ap dung CA preview lan commit de bao truoc dong bi chan.
        var studentQuota = quotaValidator.resolve(QuotaResource.STUDENT, partnerId);
        int studentHeadroom = studentQuota.remaining();
        int projectedNewStudents = 0;

        // Preload 1 lan de tranh N+1 trong vong lap dong:
        //   - parent cua tenant theo email -> phuc vu LINK.
        //   - khoa dedupe hoc vien (ten|dob|parentId) hien co trong pool.
        Map<String, Integer> tenantParentByEmail = loadTenantParentsByEmail(rootTenantId);
        Set<String> existingStudentKeys = loadExistingStudentKeys(rootTenantId);

        // Cache cuc bo trong PHAM VI 1 FILE:
        Set<String> newEmailsInFile = new HashSet<>();          // email "tao moi" da gap (lan dau = CREATE, sau = LINK).
        Map<String, Integer> createdParentIdByEmail = new HashMap<>(); // commit: email moi -> id PH vua tao.
        Set<String> seenStudentKeysInFile = new HashSet<>();    // chong trung hoc vien ngay trong file.

        List<RowResult> results = new ArrayList<>();
        int toCreate = 0, toLink = 0, duplicates = 0, errors = 0, imported = 0;

        try (Workbook wb = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = wb.getSheetAt(0);
            Map<Col, Integer> colIndex = mapColumns(sheet.getRow(sheet.getFirstRowNum()));

            DataFormatter formatter = new DataFormatter();

            for (int r = sheet.getFirstRowNum() + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (isBlankRow(row, colIndex, formatter)) continue; // bo dong trong giua file.

                int excelRowNo = r + 1; // 1-based, doi chieu voi Excel cho user.

                String studentName = cell(row, colIndex.get(Col.STUDENT_NAME), formatter);
                String genderRaw   = cell(row, colIndex.get(Col.GENDER), formatter);
                String parentName  = cell(row, colIndex.get(Col.PARENT_NAME), formatter);
                String parentPhone = cell(row, colIndex.get(Col.PARENT_PHONE), formatter);
                String parentEmail = cell(row, colIndex.get(Col.PARENT_EMAIL), formatter);
                String parentAddr  = cell(row, colIndex.get(Col.PARENT_ADDRESS), formatter);

                // ── Validate cac field bat buoc ─────────────────────────────
                if (studentName.isBlank()) {
                    results.add(error(excelRowNo, studentName, parentEmail, "Thiếu họ tên học viên.")); errors++; continue;
                }
                if (parentEmail.isBlank()) {
                    results.add(error(excelRowNo, studentName, parentEmail, "Thiếu email phụ huynh.")); errors++; continue;
                }
                if (!EMAIL_PATTERN.matcher(parentEmail).matches()) {
                    results.add(error(excelRowNo, studentName, parentEmail, "Email phụ huynh không hợp lệ.")); errors++; continue;
                }

                // ── Parse ngay sinh (cho phep trong) ────────────────────────
                LocalDate dob;
                try {
                    dob = parseDate(row, colIndex.get(Col.DOB), formatter);
                } catch (IllegalArgumentException ex) {
                    results.add(error(excelRowNo, studentName, parentEmail,
                            "Ngày sinh không hợp lệ (dùng yyyy-MM-dd).")); errors++; continue;
                }

                String emailKey = parentEmail.toLowerCase();

                // ── Phan loai phu huynh: LINK san co / LINK trong-file / CREATE ──
                boolean linkExisting = tenantParentByEmail.containsKey(emailKey);
                boolean linkInFile   = newEmailsInFile.contains(emailKey);
                boolean createNew    = !linkExisting && !linkInFile;

                if (createNew) {
                    // Email moi voi tenant -> phai tao tai khoan. Chan xung dot username/email toan he thong.
                    if (userRepository.existsByUsername(parentEmail) || userRepository.existsByEmail(parentEmail)) {
                        results.add(error(excelRowNo, studentName, parentEmail,
                                "Email đã được dùng bởi tài khoản khác trong hệ thống.")); errors++; continue;
                    }
                    if (parentName.isBlank()) {
                        results.add(error(excelRowNo, studentName, parentEmail,
                                "Thiếu họ tên phụ huynh (cần để tạo tài khoản mới).")); errors++; continue;
                    }
                    if (parentPhone.isBlank()) {
                        results.add(error(excelRowNo, studentName, parentEmail,
                                "Thiếu SĐT phụ huynh (cần để tạo tài khoản mới).")); errors++; continue;
                    }
                }

                // ── Dedupe hoc vien: trong-file + trong DB (chi voi PH da ton tai) ──
                String dobPart = (dob == null) ? "" : dob.toString();
                String fileKey = studentName.toLowerCase() + "|" + dobPart + "|" + emailKey;
                boolean dupInFile = !seenStudentKeysInFile.add(fileKey);
                boolean dupInDb = linkExisting
                        && existingStudentKeys.contains(
                                studentName.toLowerCase() + "|" + dobPart + "|" + tenantParentByEmail.get(emailKey));
                if (dupInFile || dupInDb) {
                    results.add(new RowResult(excelRowNo, studentName, parentEmail, RowStatus.DUPLICATE,
                            dupInFile ? "Trùng học viên (lặp trong file)." : "Học viên đã tồn tại với phụ huynh này."));
                    duplicates++;
                    continue;
                }

                // ── Quota gate: moi dong hop le se tao 1 Student (CREATE hoac LINK) ──
                if (projectedNewStudents >= studentHeadroom) {
                    results.add(error(excelRowNo, studentName, parentEmail,
                            "Vượt giới hạn học viên của gói " + studentQuota.planDisplayName()
                            + " (tối đa " + studentQuota.limit() + "). Vui lòng nâng cấp gói."));
                    errors++;
                    continue;
                }
                projectedNewStudents++;

                // ── Hop le. Phan loai + (neu commit) ghi DB ─────────────────
                RowStatus status = createNew ? RowStatus.CREATE : RowStatus.LINK;
                if (createNew) {
                    newEmailsInFile.add(emailKey);
                    toCreate++;
                } else {
                    toLink++;
                }

                if (commit) {
                    Integer parentId = resolveParentIdForCommit(
                            createNew, emailKey, parentName, parentPhone, parentEmail, parentAddr,
                            rootTenantId, tenantParentByEmail, createdParentIdByEmail);
                    studentRepository.save(buildStudent(studentName, genderRaw, dob, rootTenantId, parentId));
                    // Sau khi tao, khoa hoc vien moi gia nhap pool -> chong trung cho dong sau cung file.
                    existingStudentKeys.add(studentName.toLowerCase() + "|" + dobPart + "|" + parentId);
                    imported++;
                }

                results.add(new RowResult(excelRowNo, studentName, parentEmail, status,
                        createNew ? "Tạo phụ huynh + học viên mới." : "Gắn vào phụ huynh đã có."));
            }
        } catch (IOException e) {
            log.error("Failed to read student import file", e);
            throw new BusinessException("Không đọc được file Excel. Đảm bảo đúng định dạng .xlsx.");
        }

        if (results.isEmpty()) {
            throw new BusinessException("File không có dữ liệu học viên nào (chỉ có tiêu đề).");
        }

        log.info("Student import [{}]: tenant={}, rows={}, create={}, link={}, dup={}, err={}, imported={}",
                commit ? "COMMIT" : "PREVIEW", rootTenantId, results.size(), toCreate, toLink, duplicates, errors, imported);

        return new StudentImportResult(commit, results.size(), toCreate, toLink, duplicates, errors, imported, results);
    }

    // ══════════════════════════ PRIVATE HELPERS ══════════════════════════

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Vui lòng chọn file Excel để import.");
        }
        String name = file.getOriginalFilename();
        if (name == null || !name.toLowerCase().endsWith(".xlsx")) {
            throw new BusinessException("Chỉ chấp nhận file định dạng .xlsx.");
        }
    }

    /**
     * Resolve rootTenantId tu partnerId(JWT) — cung quy tac voi StudentServiceImpl.resolveScope:
     * PARTNER (zone) -> rootTenantId la PH cua zone; CENTER/COMPLEX (root) -> chinh id.
     * WHY khong tai su dung StudentServiceImpl: helper la private; sao chep 4 dong nay
     * re hon va an toan hon viec mo public 1 internal helper / tao circular dependency.
     */
    private int resolveRootTenantId(Integer partnerId) {
        var partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));
        return partner.getParentId() != null ? partner.getParentId() : partner.getId();
    }

    private Map<String, Integer> loadTenantParentsByEmail(int rootTenantId) {
        Map<String, Integer> map = new HashMap<>();
        for (Parent p : parentRepository.findByPartnerId(rootTenantId)) {
            if (p.getEmail() != null && !p.getEmail().isBlank()) {
                // putIfAbsent: neu legacy co 2 parent trung email, giu ban gap dau (id nho hon thuong cu hon).
                map.putIfAbsent(p.getEmail().toLowerCase(), p.getId());
            }
        }
        return map;
    }

    private Set<String> loadExistingStudentKeys(int rootTenantId) {
        Set<String> keys = new HashSet<>();
        for (Object[] t : studentRepository.findDedupeTuplesByRootTenantId(rootTenantId)) {
            String name = t[0] == null ? "" : ((String) t[0]).toLowerCase();
            String dob = t[1] == null ? "" : t[1].toString();
            Object parentId = t[2];
            if (parentId != null) keys.add(name + "|" + dob + "|" + parentId);
        }
        return keys;
    }

    /**
     * Commit-only: lay parentId de gan student.
     *   - CREATE         : tao User + Parent ngay, cache id theo email cho cac dong sau trong file.
     *   - LINK trong file: lay id PH vua tao o dong CREATE truoc do.
     *   - LINK san co     : lay id tu map tenant.
     */
    private Integer resolveParentIdForCommit(
            boolean createNew, String emailKey,
            String parentName, String parentPhone, String parentEmail, String parentAddr,
            int rootTenantId,
            Map<String, Integer> tenantParentByEmail,
            Map<String, Integer> createdParentIdByEmail) {

        if (!createNew) {
            Integer existing = tenantParentByEmail.get(emailKey);
            return existing != null ? existing : createdParentIdByEmail.get(emailKey);
        }

        User user = userRepository.save(User.builder()
                .username(parentEmail)
                .password(passwordEncoder.encode(DEFAULT_PARENT_PASSWORD))
                .email(parentEmail)
                .fullName(parentName)
                .roles(Set.of(UserRole.PARENT))
                .build());

        Parent parent = parentRepository.save(Parent.builder()
                .userId(user.getId())
                .partnerId(rootTenantId)
                .fullName(parentName)
                .phone(parentPhone)
                .email(parentEmail)
                .address(parentAddr.isBlank() ? null : parentAddr)
                .build());

        createdParentIdByEmail.put(emailKey, parent.getId());
        return parent.getId();
    }

    private Student buildStudent(String fullName, String genderRaw, LocalDate dob, int rootTenantId, Integer parentId) {
        return Student.builder()
                .fullName(fullName)
                .gender(parseGender(genderRaw))
                .dateOfBirth(dob)
                .status(StudentStatus.CURRENTLY_STUDYING)
                .rootTenantId(rootTenantId)
                .parentId(parentId)
                .build();
    }

    // ───────── Excel parsing helpers ─────────

    /** Map header -> Col bang tu khoa (chiu duoc dao cot + khac dau tieng Viet). */
    private Map<Col, Integer> mapColumns(Row header) {
        if (header == null) throw new BusinessException("File thiếu dòng tiêu đề.");
        Map<Col, Integer> map = new EnumMap<>(Col.class);
        for (int i = header.getFirstCellNum(); i < header.getLastCellNum(); i++) {
            Cell c = header.getCell(i);
            if (c == null) continue;
            String h = normalize(c.toString());
            Col col = matchColumn(h);
            if (col != null) map.putIfAbsent(col, i);
        }
        if (!map.containsKey(Col.STUDENT_NAME) || !map.containsKey(Col.PARENT_EMAIL)) {
            throw new BusinessException(
                    "File sai định dạng: thiếu cột 'Họ và tên học viên' hoặc 'Email phụ huynh'. Hãy dùng file mẫu.");
        }
        return map;
    }

    /** Thu tu kiem tra co chu dich: cot phu huynh (email/sdt/dia chi) tach truoc cot 'ho ten' chung. */
    private Col matchColumn(String h) {
        if (h.contains("ngay sinh")) return Col.DOB;
        if (h.contains("gioi tinh")) return Col.GENDER;
        if (h.contains("email")) return Col.PARENT_EMAIL;
        if (h.contains("sdt") || h.contains("dien thoai") || h.contains("phone")) return Col.PARENT_PHONE;
        if (h.contains("dia chi") || h.contains("address")) return Col.PARENT_ADDRESS;
        if (h.contains("phu huynh") || h.contains("parent")) return Col.PARENT_NAME;
        if (h.contains("hoc vien") || h.contains("hoc sinh") || h.contains("ho ten")
                || h.contains("ho va ten") || h.contains("student")) return Col.STUDENT_NAME;
        return null;
    }

    private boolean isBlankRow(Row row, Map<Col, Integer> colIndex, DataFormatter formatter) {
        if (row == null) return true;
        for (Integer idx : colIndex.values()) {
            if (!cell(row, idx, formatter).isBlank()) return false;
        }
        return true;
    }

    private String cell(Row row, Integer idx, DataFormatter formatter) {
        if (idx == null || row == null) return "";
        Cell c = row.getCell(idx);
        if (c == null) return "";
        // DataFormatter tra ve dung gia tri hien thi (giu so dien thoai dang text, tranh scientific notation).
        return formatter.formatCellValue(c).trim();
    }

    /** Parse ngay sinh: uu tien cell kieu Date that su; fallback parse text nhieu dinh dang. */
    private LocalDate parseDate(Row row, Integer idx, DataFormatter formatter) {
        if (idx == null || row == null) return null;
        Cell c = row.getCell(idx);
        if (c == null) return null;

        if (c.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(c)) {
            return c.getLocalDateTimeCellValue().toLocalDate();
        }
        String raw = formatter.formatCellValue(c).trim();
        if (raw.isBlank()) return null;
        for (DateTimeFormatter fmt : DATE_FORMATS) {
            try {
                return LocalDate.parse(raw, fmt);
            } catch (Exception ignored) { /* thu dinh dang ke tiep */ }
        }
        throw new IllegalArgumentException("Unparseable date: " + raw);
    }

    private Gender parseGender(String raw) {
        String g = normalize(raw);
        return (g.equals("nu") || g.equals("female") || g.equals("f")) ? Gender.FEMALE : Gender.MALE;
    }

    /** Lowercase + bo dau tieng Viet (NFD) + đ->d -> so khop header/gioi tinh khong phu thuoc dau. */
    private String normalize(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s.trim().toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return n.replace('đ', 'd');
    }

    private RowResult error(int rowNo, String name, String email, String msg) {
        return new RowResult(rowNo, name, email, RowStatus.ERROR, msg);
    }
}
