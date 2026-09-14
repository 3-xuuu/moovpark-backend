package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.AccountActivationService;
import com.moovpark.moovparkbackend.services.ParentProvisioningService;
import com.moovpark.moovparkbackend.utils.PhoneCanonicalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Set;

/**
 * Xem {@link ParentProvisioningService}.
 *
 * <p>WHY mật khẩu ngẫu nhiên 32 byte thay vì null: cột users.password NOT NULL và
 * {@code loginForApp} luôn chạy matches(); mật khẩu không ai biết + is_active=false
 * = không đăng nhập được bằng bất kỳ cách nào cho tới khi kích hoạt.
 *
 * <p>WHY cache hash theo thread (không encode mỗi user): BCrypt ~60-100ms. Import
 * 5.000 dòng CREATE = tối đa ~8 phút, vượt timeout 60s của FE. Hash của MỘT chuỗi
 * ngẫu nhiên dùng lại trong cùng lượt import không làm yếu bảo mật: mật khẩu ấy vẫn
 * không ai biết và bị thay ngay khi kích hoạt. Caller gọi {@link #endBatch()} khi xong.
 */
@Service
@RequiredArgsConstructor
public class ParentProvisioningServiceImpl implements ParentProvisioningService {

    private final UserRepository userRepository;
    private final ParentRepository parentRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccountActivationService activationService;

    private final SecureRandom random = new SecureRandom();

    private static final ThreadLocal<String> BATCH_HASH = new ThreadLocal<>();

    @Override
    public String usernameFor(String email, String phone, String country) {
        String e = normEmail(email);
        if (!e.isEmpty()) return e;
        return PhoneCanonicalizer.toE164(phone, country)
                .orElseThrow(() -> new BusinessException("A valid parent phone or email is required."));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Parent provision(String fullName, String phone, String email, String address,
                            int rootTenantId, String country, Integer issuedBy) {
        String username = usernameFor(email, phone, country);
        if (userRepository.existsByUsername(username)) {
            throw new BusinessException("Username '%s' is already taken.".formatted(username));
        }
        String e = normEmail(email);
        String phoneDisplay = PhoneCanonicalizer.toE164(phone, country)
                .map(e164 -> PhoneCanonicalizer.toLocalDisplay(e164, country))
                .orElse(phone == null || phone.isBlank() ? null : phone.trim());

        User user = userRepository.save(User.builder()
                .username(username)
                .password(passwordHashForBatch())
                .email(e.isEmpty() ? null : e)
                .fullName(fullName)
                .phoneNumber(phoneDisplay)
                .roles(Set.of(UserRole.PARENT))
                .isActive(false)
                .build());

        Parent parent = parentRepository.save(Parent.builder()
                .userId(user.getId())
                .partnerId(rootTenantId)
                .fullName(fullName)
                .phone(phoneDisplay)
                .email(e.isEmpty() ? null : e)
                .address(address == null || address.isBlank() ? null : address.trim())
                .build());

        activationService.issue(user, issuedBy);
        return parent;
    }

    private String passwordHashForBatch() {
        String cached = BATCH_HASH.get();
        if (cached != null) return cached;
        byte[] buf = new byte[32];
        random.nextBytes(buf);
        String hash = passwordEncoder.encode(Base64.getEncoder().encodeToString(buf));
        BATCH_HASH.set(hash);
        return hash;
    }

    /** Gọi ở cuối 1 lượt import (finally) để lượt sau sinh hash mới. */
    public static void endBatch() {
        BATCH_HASH.remove();
    }

    private static String normEmail(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase();
    }
}
