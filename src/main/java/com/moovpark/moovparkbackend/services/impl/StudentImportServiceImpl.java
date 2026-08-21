package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.StudentImportResult;
import com.moovpark.moovparkbackend.dto.response.StudentImportResult.RowResult;
import com.moovpark.moovparkbackend.dto.response.StudentImportResult.RowStatus;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.Gender;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.StudentAccessContext;
import com.moovpark.moovparkbackend.services.StudentImportService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import com.moovpark.moovparkbackend.utils.StudentImportI18n;
import com.moovpark.moovparkbackend.utils.StudentImportI18n.Key;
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
    private final DelegationGuard delegationGuard;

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

    /**
     * Thu tu cot vat ly cua template. TEMPLATE_COLS[i] <-> HEADER_KEYS[i] PHAI khop 1-1:
     * dung de (a) sinh header khi build template, (b) build reverse-lookup nhan dien cot khi doc lai.
     */
    private static final Col[] TEMPLATE_COLS = {
            Col.STUDENT_NAME, Col.DOB, Col.GENDER, Col.PARENT_NAME, Col.PARENT_PHONE, Col.PARENT_EMAIL, Col.PARENT_ADDRESS
    };
    private static final Key[] HEADER_KEYS = {
            Key.H_STUDENT_NAME, Key.H_DOB, Key.H_GENDER, Key.H_PARENT_NAME, Key.H_PARENT_PHONE, Key.H_PARENT_EMAIL, Key.H_PARENT_ADDRESS
    };

    /**
     * Reverse-lookup header DA NGON NGU: normalized(header moi lang) -> Col.
     *
     * WHY can cai nay?
     *   → Khi template duoc tai ve bang TH/ZH/ID/MS, header trong file la ngon ngu do.
     *     matchColumn() cu chi biet tu khoa VI/EN -> doc lai se KHONG nhan ra cot -> import vo.
     *     Map nay cho phep nhan dien cot bat ke file tai ve bang ngon ngu nao (exact match),
     *     con matchColumn() giu lai lam fallback cho header go tay / file legacy.
     *
     * WHY normalize an toan voi Thai/CJK?
     *   → normalize() chi strip block "Combining Diacritical Marks" (U+0300–036F = dau Latin).
     *     Ky tu Thai/Trung khong nam trong block do -> giu nguyen, so khop on dinh 2 chieu.
     */
    private static final Map<String, Col> HEADER_LOOKUP = buildHeaderLookup();

    private static Map<String, Col> buildHeaderLookup() {
        Map<String, Col> lookup = new HashMap<>();
        for (String lang : LocalizationHelper.SUPPORTED_LANGS) {
            for (int i = 0; i < HEADER_KEYS.length; i++) {
                lookup.putIfAbsent(normalize(StudentImportI18n.t(lang, HEADER_KEYS[i])), TEMPLATE_COLS[i]);
            }
        }
        return lookup;
    }

    // ══════════════════════════════ TEMPLATE ══════════════════════════════

    @Override
    public byte[] buildTemplate(String lang) {
        // Chuan hoa 1 lan o bien gioi -> moi loi goi i18n ben duoi dung cung lang da validate.
        String lng = LocalizationHelper.resolveLangCode(lang);

        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(StudentImportI18n.t(lng, Key.SHEET_STUDENTS));

            // Header style: bold + nen xam de phan biet voi data.
            CellStyle headerStyle = wb.createCellStyle();
            Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            // Header: sinh tu HEADER_KEYS theo dung thu tu cot -> luon dong bo voi reverse-lookup.
            Row header = sheet.createRow(0);
            for (int i = 0; i < HEADER_KEYS.length; i++) {
                Cell c = header.createCell(i);
                c.setCellValue(StudentImportI18n.t(lng, HEADER_KEYS[i]));
                c.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, 26 * 256); // ~26 ky tu
            }

            // 1 dong vi du de user biet dien gi vao dau. DOB/phone/email trung lap ngon ngu -> giu nguyen.
            Row example = sheet.createRow(1);
            example.createCell(0).setCellValue(StudentImportI18n.t(lng, Key.EX_STUDENT_NAME));
            example.createCell(1).setCellValue("2015-09-01");
            example.createCell(2).setCellValue(StudentImportI18n.t(lng, Key.EX_GENDER));
            example.createCell(3).setCellValue(StudentImportI18n.t(lng, Key.EX_PARENT_NAME));
            example.createCell(4).setCellValue("0901234567");
            example.createCell(5).setCellValue("parent.example@email.com");
            example.createCell(6).setCellValue(StudentImportI18n.t(lng, Key.EX_PARENT_ADDRESS));

            // Sheet huong dan — giai thich quy tac dedupe cho nguoi nhap lieu.
            Sheet guide = wb.createSheet(StudentImportI18n.t(lng, Key.SHEET_GUIDE));
            String[] notes = {
                    StudentImportI18n.t(lng, Key.GUIDE_TITLE),
                    "",
                    StudentImportI18n.t(lng, Key.GUIDE_1),
                    StudentImportI18n.t(lng, Key.GUIDE_2),
                    StudentImportI18n.t(lng, Key.GUIDE_2A),
                    StudentImportI18n.t(lng, Key.GUIDE_2B, DEFAULT_PARENT_PASSWORD),
                    StudentImportI18n.t(lng, Key.GUIDE_3),
                    StudentImportI18n.t(lng, Key.GUIDE_4),
                    StudentImportI18n.t(lng, Key.GUIDE_5),
                    StudentImportI18n.t(lng, Key.GUIDE_6),
                    StudentImportI18n.t(lng, Key.GUIDE_7)
            };
            for (int i = 0; i < notes.length; i++) {
                guide.createRow(i).createCell(0).setCellValue(notes[i]);
            }
            guide.setColumnWidth(0, 90 * 256);

            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            log.error("Failed to build student import template", e);
            throw new BusinessException(StudentImportI18n.t(lng, Key.TEMPLATE_BUILD_FAILED));
        }
    }

    // ══════════════════════════════ IMPORT ══════════════════════════════

    @Override
    // ATOMIC all-or-nothing: ca me import (User+Parent+Student cua 500 dong) nam trong 1
    // transaction. Bat ky loi nao giua chung -> rollback SACH, khong de lai rac dang dở.
    // rollbackFor = Exception.class de rollback ca checked exception (mac dinh Spring chi
    // rollback RuntimeException/Error). Ket hop voi chuan hoa email o pha classify: dong
    // trung email bi bat thanh loi-dong TRUOC khi INSERT nen khong con nem 23505 -> import
    // hoac thanh cong tron, hoac tra bao loi tung dong, khong bao gio commit nua voi.
    @Transactional(rollbackFor = Exception.class)
    public StudentImportResult importStudents(
            MultipartFile file,
            StudentAccessContext context,
            boolean commit,
            String lang,
            Integer branchId) {
        Integer partnerId = context.partnerId();
        String lng = LocalizationHelper.resolveLangCode(lang); // chuan hoa 1 lan, dung xuyen suot method
        validateFile(file, lng);
        int rootTenantId = resolveRootTenantId(partnerId);
        // Branch delegation P5: chủ zone cần MANAGE_STUDENTS; staff dùng quyền role.
        //   homeBranch = "center nha" gan cho moi HS import (zone -> zone; root -> param).
        Integer homeBranch = resolveImportBranch(context, branchId);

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

        // Hash mat khau mac dinh tinh 1 LAN cho ca file, khong encode lai moi dong CREATE.
        // WHY: BCrypt co tinh cham (~60-100ms/lan). File vai tram dong CREATE ma encode() nam
        // trong vong lap -> hang chuc giay chi rieng hash, cong don voi INSERT DB -> vuot
        // timeout 60s cua FE (xem student.service.ts) -> import "khong chay duoc" voi file lon.
        // Vi moi PH import deu chung 1 mat khau mac dinh -> hash 1 lan roi tai su dung an toan.
        String defaultPasswordHash = commit ? passwordEncoder.encode(DEFAULT_PARENT_PASSWORD) : null;

        List<RowResult> results = new ArrayList<>();
        int toCreate = 0, toLink = 0, duplicates = 0, errors = 0, imported = 0;

        try (Workbook wb = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = wb.getSheetAt(0);
            Map<Col, Integer> colIndex = mapColumns(sheet.getRow(sheet.getFirstRowNum()), lng);

            DataFormatter formatter = new DataFormatter();

            // Preload 1 LAN: email nao trong file da bi user khac chiem username/email.
            // WHY: truoc day check nay nam trong vong lap chinh, moi dong CREATE ban
            // 2 query rieng (existsByUsername + existsByEmail) -> file vai nghin dong
            // CREATE = hang chuc nghin round-trip DB. Doc truoc cot email 1 luot (khong
            // ton kem, sheet da nam san trong RAM), gom lai roi hoi DB dung 1 query IN.
            Set<String> emailsInFile = new HashSet<>();
            for (int r = sheet.getFirstRowNum() + 1; r <= sheet.getLastRowNum(); r++) {
                String raw = cell(sheet.getRow(r), colIndex.get(Col.PARENT_EMAIL), formatter);
                if (!raw.isBlank()) emailsInFile.add(normEmail(raw));
            }
            Set<String> takenEmailKeys = new HashSet<>();
            if (!emailsInFile.isEmpty()) {
                for (User u : userRepository.findByUsernameInOrEmailIn(emailsInFile, emailsInFile)) {
                    if (u.getUsername() != null) takenEmailKeys.add(normEmail(u.getUsername()));
                    if (u.getEmail() != null) takenEmailKeys.add(normEmail(u.getEmail()));
                }
            }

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
                    results.add(error(excelRowNo, studentName, parentEmail, StudentImportI18n.t(lng, Key.ERR_MISSING_STUDENT_NAME))); errors++; continue;
                }
                if (parentEmail.isBlank()) {
                    results.add(error(excelRowNo, studentName, parentEmail, StudentImportI18n.t(lng, Key.ERR_MISSING_PARENT_EMAIL))); errors++; continue;
                }
                if (!EMAIL_PATTERN.matcher(parentEmail).matches()) {
                    results.add(error(excelRowNo, studentName, parentEmail, StudentImportI18n.t(lng, Key.ERR_INVALID_EMAIL))); errors++; continue;
                }

                // ── Parse ngay sinh (cho phep trong) ────────────────────────
                LocalDate dob;
                try {
                    dob = parseDate(row, colIndex.get(Col.DOB), formatter);
                } catch (IllegalArgumentException ex) {
                    results.add(error(excelRowNo, studentName, parentEmail,
                            StudentImportI18n.t(lng, Key.ERR_INVALID_DOB))); errors++; continue;
                }

                // Chuan hoa email 1 lan: trim + lowercase. Dung CHUNG cho khoa dedupe,
                // check ton tai (existsBy), VA gia tri luu (User.username/email). Truoc day
                // dedupe dung lowercase nhung existsBy + gia tri INSERT dung raw-case ->
                // preview lot (existsBy raw khong thay) nhung commit dung unique users.email
                // (23505). Chuan hoa dong bo -> preview == commit == unique index.
                String emailKey = normEmail(parentEmail);

                // ── Phan loai phu huynh: LINK san co / LINK trong-file / CREATE ──
                boolean linkExisting = tenantParentByEmail.containsKey(emailKey);
                boolean linkInFile   = newEmailsInFile.contains(emailKey);
                boolean createNew    = !linkExisting && !linkInFile;

                if (createNew) {
                    // Email moi voi tenant -> phai tao tai khoan. Chan xung dot username/email toan he thong.
                    if (takenEmailKeys.contains(emailKey)) {
                        results.add(error(excelRowNo, studentName, parentEmail,
                                StudentImportI18n.t(lng, Key.ERR_EMAIL_TAKEN))); errors++; continue;
                    }
                    if (parentName.isBlank()) {
                        results.add(error(excelRowNo, studentName, parentEmail,
                                StudentImportI18n.t(lng, Key.ERR_MISSING_PARENT_NAME))); errors++; continue;
                    }
                    if (parentPhone.isBlank()) {
                        results.add(error(excelRowNo, studentName, parentEmail,
                                StudentImportI18n.t(lng, Key.ERR_MISSING_PARENT_PHONE))); errors++; continue;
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
                            StudentImportI18n.t(lng, dupInFile ? Key.DUP_IN_FILE : Key.DUP_IN_DB)));
                    duplicates++;
                    continue;
                }

                // ── Quota gate: moi dong hop le se tao 1 Student (CREATE hoac LINK) ──
                if (projectedNewStudents >= studentHeadroom) {
                    results.add(error(excelRowNo, studentName, parentEmail,
                            StudentImportI18n.t(lng, Key.ERR_QUOTA, studentQuota.planDisplayName(), studentQuota.limit())));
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
                            createNew, emailKey, parentName, parentPhone, parentAddr,
                            rootTenantId, tenantParentByEmail, createdParentIdByEmail, defaultPasswordHash);
                    studentRepository.save(buildStudent(studentName, genderRaw, dob, rootTenantId, parentId, homeBranch));
                    // Sau khi tao, khoa hoc vien moi gia nhap pool -> chong trung cho dong sau cung file.
                    existingStudentKeys.add(studentName.toLowerCase() + "|" + dobPart + "|" + parentId);
                    imported++;
                }

                results.add(new RowResult(excelRowNo, studentName, parentEmail, status,
                        StudentImportI18n.t(lng, createNew ? Key.MSG_CREATE : Key.MSG_LINK)));
            }
        } catch (IOException e) {
            log.error("Failed to read student import file", e);
            throw new BusinessException(StudentImportI18n.t(lng, Key.ERR_READ_FAIL));
        }

        if (results.isEmpty()) {
            throw new BusinessException(StudentImportI18n.t(lng, Key.ERR_NO_DATA));
        }

        log.info("Student import [{}]: tenant={}, rows={}, create={}, link={}, dup={}, err={}, imported={}",
                commit ? "COMMIT" : "PREVIEW", rootTenantId, results.size(), toCreate, toLink, duplicates, errors, imported);

        return new StudentImportResult(commit, results.size(), toCreate, toLink, duplicates, errors, imported, results);
    }

    // ══════════════════════════ PRIVATE HELPERS ══════════════════════════

    private void validateFile(MultipartFile file, String lng) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(StudentImportI18n.t(lng, Key.ERR_FILE_REQUIRED));
        }
        String name = file.getOriginalFilename();
        if (name == null || !name.toLowerCase().endsWith(".xlsx")) {
            throw new BusinessException(StudentImportI18n.t(lng, Key.ERR_ONLY_XLSX));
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

    /**
     * Resolve "center nha" cho HS import + guard delegation (branch P5).
     *   - Chủ zone: bắt buộc có MANAGE_STUDENTS; staff zone dùng quyền role; home = zone.
     *   - Root caller: home = branchId chon (validate la con truc tiep), null = cap chuoi.
     */
    private Integer resolveImportBranch(
            StudentAccessContext context,
            Integer requestedBranchId) {
        Integer partnerId = context.partnerId();
        var partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));
        if (partner.getParentId() != null) {
            if (context.requiresBranchDelegation()) {
                delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_STUDENTS);
            }
            return partner.getId();
        }
        if (requestedBranchId == null) return null;
        if (!partnerRepository.existsByIdAndParentId(requestedBranchId, partner.getId())) {
            throw new BusinessException("Chi nhánh không hợp lệ hoặc không thuộc trung tâm của bạn.");
        }
        return requestedBranchId;
    }

    /** Chuan hoa email = trim + lowercase. Nguon chan ly duy nhat cho khoa dedupe,
     *  check existsBy, va gia tri luu -> ba noi luon nhat quan voi unique index users.email. */
    private static String normEmail(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase();
    }

    private Map<String, Integer> loadTenantParentsByEmail(int rootTenantId) {
        Map<String, Integer> map = new HashMap<>();
        for (Parent p : parentRepository.findByPartnerId(rootTenantId)) {
            if (p.getEmail() != null && !p.getEmail().isBlank()) {
                // putIfAbsent: neu legacy co 2 parent trung email, giu ban gap dau (id nho hon thuong cu hon).
                // normEmail (trim+lowercase) dong bo voi khoa emailKey ben pha classify ->
                // parent da co duoc nhan dien LINK dung, khong bi phan loai nham thanh CREATE.
                map.putIfAbsent(normEmail(p.getEmail()), p.getId());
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
            String parentName, String parentPhone, String parentAddr,
            int rootTenantId,
            Map<String, Integer> tenantParentByEmail,
            Map<String, Integer> createdParentIdByEmail,
            String defaultPasswordHash) {

        if (!createNew) {
            Integer existing = tenantParentByEmail.get(emailKey);
            return existing != null ? existing : createdParentIdByEmail.get(emailKey);
        }

        // emailKey = email da chuan hoa (trim+lowercase). Luu username/email theo dung gia
        // tri nay de trung khop voi check existsBy o pha classify + unique index users.email.
        User user = userRepository.save(User.builder()
                .username(emailKey)
                .password(defaultPasswordHash)
                .email(emailKey)
                .fullName(parentName)
                .roles(Set.of(UserRole.PARENT))
                .build());

        Parent parent = parentRepository.save(Parent.builder()
                .userId(user.getId())
                .partnerId(rootTenantId)
                .fullName(parentName)
                .phone(parentPhone)
                .email(emailKey)
                .address(parentAddr.isBlank() ? null : parentAddr)
                .build());

        createdParentIdByEmail.put(emailKey, parent.getId());
        return parent.getId();
    }

    private Student buildStudent(String fullName, String genderRaw, LocalDate dob, int rootTenantId,
                                 Integer parentId, Integer branchId) {
        return Student.builder()
                .fullName(fullName)
                .gender(parseGender(genderRaw))
                .dateOfBirth(dob)
                .status(StudentStatus.CURRENTLY_STUDYING)
                .rootTenantId(rootTenantId)
                .branchId(branchId)
                .parentId(parentId)
                .build();
    }

    // ───────── Excel parsing helpers ─────────

    /**
     * Map header -> Col. 2 tang nhan dien (chiu duoc dao cot + da ngon ngu):
     *   1) EXACT: normalized(header) khop HEADER_LOOKUP (header sinh tu template, bat ky lang nao).
     *   2) HEURISTIC: matchColumn() theo tu khoa VI/EN — cuu file go tay / legacy / lang la.
     */
    private Map<Col, Integer> mapColumns(Row header, String lng) {
        if (header == null) throw new BusinessException(StudentImportI18n.t(lng, Key.ERR_NO_HEADER));
        Map<Col, Integer> map = new EnumMap<>(Col.class);
        for (int i = header.getFirstCellNum(); i < header.getLastCellNum(); i++) {
            Cell c = header.getCell(i);
            if (c == null) continue;
            String h = normalize(c.toString());
            Col col = HEADER_LOOKUP.getOrDefault(h, matchColumn(h)); // exact truoc, heuristic sau
            if (col != null) map.putIfAbsent(col, i);
        }
        if (!map.containsKey(Col.STUDENT_NAME) || !map.containsKey(Col.PARENT_EMAIL)) {
            throw new BusinessException(StudentImportI18n.t(lng, Key.ERR_BAD_FORMAT));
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

    /**
     * Tu "nu" (gioi tinh nu) cua 6 ngon ngu, da normalize (bo dau Latin, lowercase).
     * WHY can da ngon ngu: template tai ve bang lang nao thi o vi du / du lieu user dien
     * la lang do ("Female"/"หญิง"/"女"/"Perempuan"...). Khong nhan ra -> mac dinh MALE sai.
     * Mac dinh con lai = MALE (giu hanh vi cu: cell rong/khong ro -> nam).
     */
    private static final Set<String> FEMALE_TOKENS = Set.of(
            "nu",                   // vi (đa normalize: nữ -> nu)
            "female", "f",          // en
            "perempuan", "wanita",  // id / ms
            "หญิง",                  // th
            "女"                     // zh
    );

    private Gender parseGender(String raw) {
        String g = normalize(raw);
        return FEMALE_TOKENS.contains(g) ? Gender.FEMALE : Gender.MALE;
    }

    /** Lowercase + bo dau tieng Viet (NFD) + đ->d -> so khop header/gioi tinh khong phu thuoc dau. */
    private static String normalize(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s.trim().toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return n.replace('đ', 'd');
    }

    private RowResult error(int rowNo, String name, String email, String msg) {
        return new RowResult(rowNo, name, email, RowStatus.ERROR, msg);
    }
}
