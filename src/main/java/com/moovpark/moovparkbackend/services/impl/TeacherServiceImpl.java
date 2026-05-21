package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import com.moovpark.moovparkbackend.services.TeacherService;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.RequestType;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * TeacherService — nghiệp vụ giáo viên.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TeacherServiceImpl implements TeacherService {

    private final TeacherRepository teacherRepository;
    private final TeacherRequestRepository requestRepository;
    private final UserRepository userRepository;
    private final ClassScheduleRepository classScheduleRepository;
    private final CertificateRepository certificateRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final PasswordGeneratorService passwordGenerator;
    private final FileService fileService;
    private final ObjectMapper objectMapper;

    /**
     * Teacher nộp đơn xin vào Partner — tương đương KidsmoovController.TeacherApply().
     *
     * Business rules (giữ nguyên):
     *  1. Teacher đã thuộc Partner khác → báo conflict
     *  2. Đã apply Pending → báo lại
     *  3. Đã apply Approved → báo lại
     *  4. Đã bị Rejected → cho apply lại (reset status về Pending)
     *  5. Chưa apply → tạo mới TeacherRequest (Application)
     */
    @Transactional
    public TeacherRequest applyToPartner(Integer teacherId, Integer partnerId) {
        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new IllegalArgumentException("Teacher not found."));

        // Teacher đã gắn với root tenant khác → không cho apply
        // WHY rootTenantId (sau V20260514): 1 teacher = 1 Complex/Center root, koan đụng
        //   được nữa nếu đã gán. partnerId param đây = id của root tenant target.
        if (teacher.getRootTenantId() != null && !teacher.getRootTenantId().equals(partnerId)) {
            throw new IllegalStateException("You are already associated with another tenant.");
        }

        Optional<TeacherRequest> existing = requestRepository
                .findByTeacherIdAndPartnerId(teacherId, partnerId);

        // WHY check status bằng hằng số TeacherRequest.STATUS_*:
        //   TeacherRequest dùng PascalCase ("Pending", "Approved"...). Trước đây
        //   switch case bằng UPPERCASE string literal ("PENDING"...) → không
        //   match → fall vào default → "Unknown application status".
        if (existing.isPresent()) {
            TeacherRequest req = existing.get();

            // WHY tách INVITATION ra trước APPLICATION:
            //   Admin có thể đã gửi invitation (type=INVITATION, status=Pending).
            //   Nếu coi như application bình thường → throw nhầm message + chặn
            //   teacher accept. Đúng UX: bảo teacher accept invitation thay vì
            //   apply mới.
            if (req.getRequestType() == RequestType.INVITATION
                    && TeacherRequest.STATUS_PENDING.equals(req.getStatus())) {
                throw new IllegalStateException(
                        "This partner has invited you. Please accept the invitation instead of applying.");
            }

            String status = req.getStatus();
            if (TeacherRequest.STATUS_PENDING.equals(status)) {
                throw new IllegalStateException(
                        "You have already applied and your application is pending.");
            }
            if (TeacherRequest.STATUS_ACCEPTED.equals(status)
                    || TeacherRequest.STATUS_APPROVED.equals(status)) {
                throw new IllegalStateException(
                        "You have already been approved by this partner.");
            }
            if (TeacherRequest.STATUS_REJECTED.equals(status)) {
                // Cho phép apply lại sau khi bị reject — convert record sang APPLICATION
                // (phòng record gốc là INVITATION đã bị reject) + reset Pending.
                req.setRequestType(RequestType.APPLICATION);
                req.setStatus(TeacherRequest.STATUS_PENDING);
                req.setSentAt(java.time.LocalDateTime.now());
                req.setRespondedAt(null);
                return requestRepository.save(req);
            }
            throw new IllegalStateException("Unknown application status: " + status);
        }

        TeacherRequest newApplication = TeacherRequest.builder()
                .requestType(RequestType.APPLICATION)
                .teacherId(teacherId)
                .partnerId(partnerId)
                .status(TeacherRequest.STATUS_PENDING)
                .sentAt(java.time.LocalDateTime.now())
                .build();

        return requestRepository.save(newApplication);
    }

    /**
     * Teacher chấp nhận lời mời/kết quả từ Partner — tương đương KidsmoovController.TeacherAccept().
     */
    @Transactional
    public void acceptInvitation(Integer requestId, Integer teacherId, Integer partnerId) {
        TeacherRequest req = requestRepository
                .findByIdAndTeacherIdAndPartnerId(requestId, teacherId, partnerId)
                .orElseThrow(() -> new IllegalArgumentException("Request not found."));

        if ("ACCEPTED".equals(req.getStatus()) || "APPROVED".equals(req.getStatus())) {
            throw new IllegalStateException("You have already accepted this request.");
        }
        if ("REJECTED".equals(req.getStatus())) {
            throw new IllegalStateException("You have already rejected this request.");
        }

        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new IllegalArgumentException("Teacher not found."));

        if (teacher.getRootTenantId() != null) {
            throw new IllegalStateException("You already belong to another tenant.");
        }

        req.setStatus("ACCEPTED");
        req.setRespondedAt(java.time.LocalDateTime.now());
        // WHY: req.partnerId la id Complex/Center invited → setRootTenantId, NOT partnerId.
        teacher.setRootTenantId(req.getPartnerId());

        requestRepository.save(req);
        teacherRepository.save(teacher);

        log.info("Teacher {} accepted request from partner {}", teacherId, partnerId);
    }

    /**
     * Teacher từ chối lời mời — tương đương KidsmoovController.TeacherReject().
     */
    @Transactional
    public void rejectInvitation(Integer requestId, Integer teacherId, Integer partnerId) {
        TeacherRequest req = requestRepository
                .findByIdAndTeacherIdAndPartnerId(requestId, teacherId, partnerId)
                .orElseThrow(() -> new IllegalArgumentException("Request not found."));

        if ("ACCEPTED".equals(req.getStatus()) || "APPROVED".equals(req.getStatus())) {
            throw new IllegalStateException("You have already accepted this request.");
        }
        if ("REJECTED".equals(req.getStatus())) {
            throw new IllegalStateException("You have already rejected this request.");
        }

        req.setStatus("REJECTED");
        req.setRespondedAt(java.time.LocalDateTime.now());
        requestRepository.save(req);

        log.info("Teacher {} rejected request from partner {}", teacherId, partnerId);
    }

    /**
     * Lấy danh sách invitation của Teacher — KidsmoovController.GetTeacherInvitations().
     */
    @Transactional(readOnly = true)
    public List<TeacherRequest> getInvitations(Integer teacherId) {
        return requestRepository.findByTeacherIdAndRequestTypeOrderBySentAtDesc(teacherId, RequestType.INVITATION);
    }

    /**
     * Lấy danh sách application của Teacher.
     */
    @Transactional(readOnly = true)
    public List<TeacherRequest> getApplications(Integer teacherId) {
        return requestRepository.findByTeacherIdAndRequestTypeOrderBySentAtDesc(teacherId, RequestType.APPLICATION);
    }

    // WHY: Đồng bộ hóa kiểu dữ liệu Integer cho userId.
    @Transactional(readOnly = true)
    public Optional<Teacher> findWithCertificatesByUserId(Integer userId) {
        return teacherRepository.findWithCertificatesByUserId(userId);
    }

    /**
     * Reset mật khẩu cho Teacher — KidsmoovController.ResetPassword() phần Teacher.
     */
    @Transactional
    public void resetPasswordByEmail(String email) {
        Teacher teacher = teacherRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("No account found with this email."));

        User user = userRepository.findById(teacher.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("User account not found."));

        String newPassword = passwordGenerator.generate(10);
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        emailService.sendTeacherPasswordResetEmail(email, user.getUsername(), newPassword);

        log.info("Password reset for teacher: {}", email);
    }

    /**
     * Cập nhật thông tin cơ bản Teacher — từ UpdateTeacherWithFiles().
     */
    @Transactional
    public Teacher updateBasicInfo(Integer teacherId, String degree, boolean isActive,
                                   String fullName, java.time.LocalDate dateOfBirth,
                                   String gender, String phoneNumber, String address) {

        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new IllegalArgumentException("Teacher not found."));

        teacher.setDegree(degree);
        teacher.setActive(isActive);
        teacher.setFullName(fullName);
        teacher.setDateOfBirth(dateOfBirth);
        teacher.setGender(gender);
        teacher.setPhoneNumber(phoneNumber);
        teacher.setAddress(address);

        return teacherRepository.save(teacher);
    }

    /**
     * [APP] Lấy distinct teacher đang dạy các con của Parent trong khoảng ngày.
     *
     * <p>Tái sử dụng query {@code findByParentAndPartnerAndDateRange} (đã JOIN FETCH
     * teacher sẵn) để tránh N+1 khi stream distinct. Trả về List Teacher entity
     * — Controller sẽ map sang DTO để tránh leak entity.</p>
     */
    @Override
    @Transactional(readOnly = true)
    public List<Teacher> findTeachersForParent(Integer parentId, Integer partnerId,
                                                LocalDate fromDate, LocalDate toDate) {
        return classScheduleRepository
                .findByParentAndPartnerAndDateRange(parentId, partnerId, fromDate, toDate)
                .stream()
                .map(ClassSchedule::getTeacher)
                .filter(java.util.Objects::nonNull)
                // WHY use a filter for ID and a merge function: ensure no NPE on map keys.
                .filter(t -> t.getId() != null)
                .collect(java.util.stream.Collectors.toMap(
                        Teacher::getId, t -> t, (existing, replacement) -> existing, java.util.LinkedHashMap::new))
                .values()
                .stream()
                .toList();
    }

    /**
     * Update profile + avatar + certificates atomic.
     *
     * <p>Flow:
     * <ol>
     *   <li>Load Teacher, update basic fields (fullName, degree, isActive, dob, gender, phone, address).</li>
     *   <li>Nếu có {@code avatar}: upload qua FileService (folder "avatars/teachers") → set teacher.avatar.</li>
     *   <li>Parse certificates array:
     *     <ul>
     *       <li>cert có id > 0 → giữ nguyên (update metadata title/expiryDate nếu khác).</li>
     *       <li>cert mới (id == 0) → lấy file từ {@code newCertFiles} theo thứ tự, upload, save Certificate mới.</li>
     *       <li>cert cũ không xuất hiện trong JSON → delete.</li>
     *     </ul>
     *   </li>
     * </ol>
     * </p>
     *
     * <p>WHY không dùng @RequestPart cho certs: mobile đang gửi dạng JSON embedded
     * trong teacherJson (để tương thích behavior .NET cũ). Parse trong service đơn giản hơn.</p>
     */
    @Override
    @Transactional
    public Teacher updateWithCertificates(Integer teacherId, String teacherJson,
                                          MultipartFile avatar,
                                          List<MultipartFile> newCertFiles) {
        Teacher teacher = teacherRepository.findWithCertificatesById(teacherId)
                .orElseThrow(() -> new IllegalArgumentException("Teacher not found: " + teacherId));

        final JsonNode root;
        try {
            root = objectMapper.readTree(teacherJson);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid teacherJson: " + e.getMessage());
        }

        // 1) Basic fields — chỉ update nếu node có tồn tại (partial update).
        if (root.hasNonNull("fullName"))    teacher.setFullName(root.get("fullName").asText());
        if (root.hasNonNull("degree"))      teacher.setDegree(root.get("degree").asText());
        if (root.hasNonNull("isActive"))    teacher.setActive(root.get("isActive").asBoolean());
        if (root.hasNonNull("gender"))      teacher.setGender(root.get("gender").asText());
        if (root.hasNonNull("phoneNumber")) teacher.setPhoneNumber(root.get("phoneNumber").asText());
        if (root.hasNonNull("address"))     teacher.setAddress(root.get("address").asText());
        if (root.hasNonNull("dateOfBirth")) {
            try {
                teacher.setDateOfBirth(java.time.LocalDate.parse(
                        root.get("dateOfBirth").asText().substring(0, 10)));
            } catch (Exception ignore) { /* skip malformed */ }
        }

        // 2) Avatar upload.
        if (avatar != null && !avatar.isEmpty()) {
            // 10MB limit cho ảnh avatar (đã nâng từ 5MB legacy).
            String url = fileService.saveImageFile(avatar, "avatars/teachers", 10L * 1024 * 1024);
            teacher.setAvatar(url);
        }

        // 3) Certificates diff.
        JsonNode certsNode = root.get("certificates");
        java.util.Set<Integer> keepIds = new java.util.HashSet<>();
        List<MultipartFile> filesList = newCertFiles != null ? newCertFiles : List.of();
        int newCertIndex = 0;

        if (certsNode != null && certsNode.isArray()) {
            for (JsonNode c : certsNode) {
                int id = c.path("id").asInt(0);
                String title = c.path("title").asText(null);

                // WHY parse flexible: FE web gửi date-only ("2024-12-31") từ
                // <input type="date">, mobile gửi ISO datetime ("...T00:00:00").
                // Parse strict LocalDateTime sẽ throw cho payload date-only —
                // expiryDate sẽ bị mất. Try LocalDate trước rồi promote sang
                // LocalDateTime.atStartOfDay().
                java.time.LocalDateTime expiry = parseFlexibleDateTime(
                        c.hasNonNull("expiryDate") ? c.get("expiryDate").asText() : null);

                if (id > 0) {
                    // WHY update metadata thay vì skip hẳn: title/expiry có thể thay đổi trong UI.
                    final java.time.LocalDateTime expiryToApply = expiry;
                    final boolean hasExpiryField = c.hasNonNull("expiryDate");
                    certificateRepository.findById(id).ifPresent(existing -> {
                        if (!existing.getTeacherId().equals(teacherId)) return; // anti-tamper
                        if (title != null) existing.setTitle(title);
                        // FIX: cũ là `existing.getExpiryDate() : existing.getExpiryDate()` — no-op.
                        // Chỉ apply khi payload thực sự có expiryDate (cho phép null = xoá hạn).
                        if (hasExpiryField) existing.setExpiryDate(expiryToApply);
                        certificateRepository.save(existing);
                        keepIds.add(id);
                    });
                } else {
                    // New cert — tìm file tương ứng theo thứ tự trong filesList.
                    if (newCertIndex >= filesList.size()) continue; // thiếu file → bỏ qua cert này
                    MultipartFile f = filesList.get(newCertIndex++);
                    if (f == null || f.isEmpty()) continue;
                    // WHY KHÔNG dùng saveImageFile: certificate có thể là PDF
                    // (digital cert) chứ không chỉ ảnh. saveImageFile chặn PDF
                    // → 500. Validate mime tại chỗ rồi gọi saveFile thẳng.
                    String url = saveCertificateAsset(f);
                    Certificate saved = certificateRepository.save(Certificate.builder()
                            .teacherId(teacherId)
                            .fileUrl(url)
                            .title(title)
                            .expiryDate(expiry)
                            .build());
                    keepIds.add(saved.getId());
                }
            }
        }

        // 4) Xoá các cert cũ không có trong payload.
        for (Certificate existing : certificateRepository.findByTeacherId(teacherId)) {
            if (!keepIds.contains(existing.getId())) {
                // Xoá file physical trước (best-effort), rồi DB.
                try { fileService.deleteFile(existing.getFileUrl()); } catch (Exception ignore) {}
                certificateRepository.delete(existing);
            }
        }

        return teacherRepository.save(teacher);
    }

    /**
     * Parse expiry date flexibly: accept either ISO date ({@code yyyy-MM-dd})
     * hoặc ISO date-time ({@code yyyy-MM-ddTHH:mm:ss}).
     *
     * <p><b>WHY tách helper:</b> Web (Next.js) gửi từ {@code <input type="date">}
     * → string date-only; mobile (Flutter) {@code DateTime.toIso8601String()}
     * → có time component. {@link java.time.LocalDateTime#parse} strict mode
     * sẽ throw cho payload date-only, khiến field bị nuốt. Parse 2 nhánh giữ
     * compat cho cả 2 client mà KHÔNG yêu cầu BE đổi schema.</p>
     */
    private static java.time.LocalDateTime parseFlexibleDateTime(String raw) {
        if (raw == null || raw.isBlank()) return null;
        // Thử LocalDateTime trước — covers mobile payload "...T00:00:00".
        try { return java.time.LocalDateTime.parse(raw); }
        catch (Exception ignored) { /* fall through */ }
        // Fallback LocalDate cho payload web date-only "yyyy-MM-dd".
        try { return java.time.LocalDate.parse(raw.substring(0, Math.min(10, raw.length())))
                .atStartOfDay(); }
        catch (Exception ignored) { return null; }
    }

    /**
     * Lưu file certificate (image hoặc PDF) lên storage.
     *
     * <p><b>WHY KHÔNG dùng {@link com.moovpark.moovparkbackend.services.FileService#saveImageFile}:</b>
     * Method đó hard-block content-type ngoài image/*. Certificate hợp pháp
     * (degree, license PDF từ cơ quan cấp) là một trong những use-case PDF
     * phổ biến nhất. Validate MIME tại chỗ rồi gọi {@code saveFile} (no-validate
     * variant) để giữ check size + folder convention.</p>
     */
    private String saveCertificateAsset(MultipartFile f) {
        long maxSize = 10L * 1024 * 1024; // 10MB
        if (f.getSize() > maxSize) {
            throw new IllegalArgumentException("Certificate file exceeds 10MB");
        }
        String mime = f.getContentType();
        boolean allowed = mime != null && (mime.startsWith("image/") || "application/pdf".equals(mime));
        if (!allowed) {
            throw new IllegalArgumentException("Certificate must be an image or PDF");
        }
        return fileService.saveFile(f, "certificates");
    }
}
