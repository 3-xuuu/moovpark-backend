package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import com.moovpark.moovparkbackend.services.FileService;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * PartnerService — nghiệp vụ quản lý Partner (trung tâm).
 *
 * Tổng hợp và refactor từ:
 *   - PartnerController.AddPartner()
 *   - PartnerController.UpdateStatus()
 *   - KidsmoovController.GetActivePartners()
 *   - AuthController.Login() — phần Center/Partner role
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerServiceImpl implements PartnerService {

    private final PartnerRepository partnerRepository;
    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final PasswordGeneratorService passwordGenerator;
    private final FileService fileService;

    /**
     * Thêm partner mới dưới một Center — tương đương PartnerController.AddPartner().
     *
     * Business rules:
     *  1. Validate email format (service layer, tương đương IsValidEmail())
     *  2. Email chưa tồn tại trong Partner table
     *  3. Email chưa tồn tại trong User table
     *  4. Chỉ Center mới có quyền thêm Partner con
     *  5. Tạo User + Partner + gửi email
     */
    @Transactional
    public Partner addPartnerUnderCenter(String email, String centerName,
                                         String phone, Integer currentPartnerId) {

        // Validate fields
        if (email == null || centerName == null || phone == null) {
            throw new IllegalArgumentException("All fields are required.");
        }

        // Validate caller là Center
        Partner callerPartner = partnerRepository.findById(currentPartnerId)
                .orElseThrow(() -> new IllegalArgumentException("Current partner not found."));
        if (!Boolean.TRUE.equals(callerPartner.getIsCenter())) {
            throw new IllegalArgumentException("Unauthorized access.");
        }

        // Kiểm tra email tồn tại
        if (partnerRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already exists.");
        }
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("User with this email already exists.");
        }

        // Tạo User
        String rawPassword = passwordGenerator.generate(12);
        User user = new User();
        user.setUsername(email);
        user.setEmail(email);
        user.setPhoneNumber(phone);
        user.setFullName(centerName);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setActive(true);
        userRepository.save(user);

        // Tạo Partner
        Partner partner = new Partner();
        partner.setUserId(user.getId());
        partner.setEmail(email);
        partner.setCenterName(centerName);
        partner.setPhone(phone);
        partner.setCenter(callerPartner.getCenter());
        partner.setStatus(PartnerStatus.APPROVED); // Mapping "Activate" → APPROVED
        partner.setIsCenter(false);
        partner.setPlanName("Premium");
        partnerRepository.save(partner);

        // Gửi email async
        emailService.sendNewAccountEmail(email, email, rawPassword, "Partner");

        log.info("Partner created: {} under center {}", email, currentPartnerId);
        return partner;
    }

    /**
     * Cập nhật trạng thái Partner — tương đương PartnerController.UpdateStatus().
     */
    @Transactional
    public Partner updateStatus(Integer partnerId, PartnerStatus newStatus) {
        Partner partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new RuntimeException("Partner not found"));
        partner.setStatus(newStatus);
        return partnerRepository.save(partner);
    }

    /**
     * Lấy danh sách Partners của Center (các partner con).
     * Tương đương PartnerController.ShareAccount():
     *   Partners.Where(s => s.CenterId == centerId && s.Id != partnerId)
     */
    public List<Partner> findSiblingPartners(Integer centerId, Integer excludePartnerId) {
        return partnerRepository.findByCenter_IdAndIdNot(centerId, excludePartnerId);
    }

    /**
     * Lấy danh sách partner active không phải trial — KidsmoovController.GetActivePartners().
     * LINQ: Partners.Where(p => p.Status == "Activate" && !p.IsTrial && now <= TrialEndDate)
     */
    public List<Partner> findActiveNonTrialPartners() {
        return partnerRepository.findActiveNonTrialPartners();
    }

    /**
     * Lấy Partner theo userId của User đang đăng nhập — AuthController.Login().
     */
    public Partner findByUserId(String userId) {
        return partnerRepository.findByUserId(userId)
                .orElse(null);
    }

    /**
     * Khởi tạo Wallet cho Partner nếu chưa có — PartnerController.Wallet().
     * "Upsert" pattern: tạo mới nếu không tồn tại.
     */
    @Transactional
    public Wallet getOrCreateWallet(Integer partnerId) {
        return walletRepository.findByPartnerId(partnerId)
                .orElseGet(() -> {
                    Wallet wallet = Wallet.builder()
                            .partnerId(partnerId)
                            .balance(java.math.BigDecimal.ZERO)
                            .passPoint(java.math.BigDecimal.ZERO)
                            .createdAt(LocalDateTime.now())
                            .currency("VND")
                            .build();
                    return walletRepository.save(wallet);
                });
    }

    @Override
    @Transactional
    public RegistrationResult register(com.moovpark.moovparkbackend.dto.request.PartnerRequests.RegisterWithFileRequest request) {
        var data = request.data();
        
        // 1. Create User
        String rawPassword = passwordGenerator.generate(12);
        User user = User.builder()
                .username(data.email())
                .email(data.email())
                .fullName(data.fullName()) // Corrected from centerName to fullName
                .phoneNumber(data.phone())
                .password(passwordEncoder.encode(rawPassword))
                .isActive(true)
                .build();
        userRepository.save(user);

        // 2. Create Partner
        Partner partner = Partner.builder()
                .userId(user.getId())
                .email(data.email())
                .centerName(data.fullName()) // Using fullName as centerName for self-reg
                .phone(data.phone())
                .isCenter(data.userType().equalsIgnoreCase("partner"))
                .status(PartnerStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .build();
        
        if (request.cvFile() != null && !request.cvFile().isEmpty()) {
            String path = fileService.saveFile(request.cvFile(), "cv");
            log.info("CV saved at: {}", path);
        }

        partnerRepository.save(partner);

        // 3. Email
        emailService.sendNewAccountEmail(data.email(), data.email(), rawPassword, data.userType());

        return new RegistrationResult(user.getId(), partner.getId());
    }

    @Override
    @Transactional
    public RegistrationResult createPartnerAccount(com.moovpark.moovparkbackend.dto.request.PartnerRequests.RegisterRequest request) {
        return register(new com.moovpark.moovparkbackend.dto.request.PartnerRequests.RegisterWithFileRequest(request, null));
    }
}
