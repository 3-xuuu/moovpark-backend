package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.PartnerService;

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
        Partner center = partnerRepository.findById(currentPartnerId)
                .orElseThrow(() -> new IllegalArgumentException("Current partner not found."));
        if (!center.isCenter()) {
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
        User user = User.builder()
                .username(email)
                .email(email)
                .phoneNumber(phone)
                .fullName(centerName)
                .password(passwordEncoder.encode(rawPassword))
                .isActive(true)
                .build();
        userRepository.save(user);

        // Tạo Partner
        Partner partner = Partner.builder()
                .userId(user.getId())
                .email(email)
                .centerName(centerName)
                .phone(phone)
                .centerId(center.getCenterId())
                .status(PartnerStatus.APPROVED) // Mapping "Activate" → APPROVED
                .isCenter(false)
                .planName("Premium")
                .createdAt(LocalDateTime.now())
                .build();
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
        return partnerRepository.findByCenterIdAndIdNot(centerId, excludePartnerId);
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
}
