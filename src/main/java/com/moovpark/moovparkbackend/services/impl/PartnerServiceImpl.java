package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import com.moovpark.moovparkbackend.services.FileService;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.dto.request.PartnerRequests;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * PartnerService — Aggregate Root management.
 * Consolidates legacy Center/Partner hierarchy into a single entity structure.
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

    @Override
    @Transactional
    public Partner addSubPartner(String email, String name, String phone, Integer parentPartnerId) {

        if (email == null || name == null || phone == null) {
            throw new IllegalArgumentException("All fields are required.");
        }

        Partner parentPartner = partnerRepository.findById(parentPartnerId)
                .orElseThrow(() -> new IllegalArgumentException("Parent partner not found."));
        
        // WHY: Chỉ CENTER mới có quyền tạo Partner con.
        if (parentPartner.getType() != PartnerType.CENTER) {
            throw new IllegalArgumentException("Only CENTER can create sub-partners.");
        }

        if (partnerRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already exists.");
        }
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("User with this email already exists.");
        }

        String rawPassword = passwordGenerator.generate(12);
        User user = User.builder()
                .username(email)
                .email(email)
                .phoneNumber(phone)
                .fullName(name)
                .password(passwordEncoder.encode(rawPassword))
                .isActive(true)
                .build();
        userRepository.save(user);

        Partner partner = Partner.builder()
                .userId(user.getId())
                .name(name)
                .email(email)
                .phone(phone)
                .parent(parentPartner)
                .type(PartnerType.PARTNER)
                .status(PartnerStatus.ACTIVATE)
                .build();
        partnerRepository.save(partner);

        emailService.sendNewAccountEmail(email, email, rawPassword, "Partner");

        log.info("Sub-partner created: {} under parent {}", email, parentPartnerId);
        return partner;
    }

    @Override
    @Transactional
    public Partner updateStatus(Integer partnerId, PartnerStatus newStatus) {
        Partner partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new RuntimeException("Partner not found"));
        partner.setStatus(newStatus);
        return partnerRepository.save(partner);
    }

    @Override
    public List<Partner> findSiblingPartners(Integer parentId, Integer excludePartnerId) {
        return partnerRepository.findByParentIdAndIdNot(parentId, excludePartnerId);
    }

    @Override
    public List<Partner> findActiveNonTrialPartners() {
        return partnerRepository.findActiveNonTrialPartners();
    }

    @Override
    public Partner findByUserId(Integer userId) {
        return partnerRepository.findByUserId(userId)
                .orElse(null);
    }

    @Override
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
    public RegistrationResult register(PartnerRequests.RegisterWithFileRequest request) {
        var data = request.data();
        
        String rawPassword = passwordGenerator.generate(12);
        User user = User.builder()
                .username(data.email())
                .email(data.email())
                .fullName(data.fullName())
                .phoneNumber(data.phone())
                .password(passwordEncoder.encode(rawPassword))
                .isActive(true)
                .build();
        userRepository.save(user);

        Partner partner = Partner.builder()
                .userId(user.getId())
                .name(data.fullName())
                .email(data.email())
                .phone(data.phone())
                .type(data.userType().equalsIgnoreCase("partner") ? PartnerType.PARTNER : PartnerType.CENTER)
                .status(PartnerStatus.PENDING)
                .build();
        
        if (request.cvFile() != null && !request.cvFile().isEmpty()) {
            fileService.saveFile(request.cvFile(), "cv");
        }

        partnerRepository.save(partner);
        emailService.sendNewAccountEmail(data.email(), data.email(), rawPassword, data.userType());

        return new RegistrationResult(user.getId().toString(), partner.getId());
    }

    @Override
    @Transactional
    public RegistrationResult createPartnerAccount(PartnerRequests.RegisterRequest request) {
        return register(new PartnerRequests.RegisterWithFileRequest(request, null));
    }
}
