package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.AccountActivation;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.ActivationChannel;
import com.moovpark.moovparkbackend.repositories.AccountActivationRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.AccountActivationService;
import com.moovpark.moovparkbackend.services.ParentActivationIssuedEvent;
import com.moovpark.moovparkbackend.utils.PhoneCanonicalizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Xem {@link AccountActivationService}.
 *
 * <p>WHY hash SHA-256 thay vì BCrypt cho mã: mã là chuỗi ngẫu nhiên entropy cao
 * (≥40 bit cho CODE, 160 bit cho EMAIL), không phải mật khẩu người nghĩ ra → không
 * cần slow-hash; SHA-256 cho phép tra bằng index thay vì quét bảng so BCrypt từng dòng.
 * Brute-force CODE bị chặn bởi rate-limit theo IP + bắt buộc đúng định danh.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AccountActivationServiceImpl implements AccountActivationService {

    private final AccountActivationRepository activationRepository;
    private final UserRepository userRepository;
    private final ParentRepository parentRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;

    /** Bỏ 0/O/1/I/L để đọc mã in tay không nhầm. */
    private static final char[] CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789".toCharArray();
    private static final int CODE_LENGTH = 8;
    private static final int LINK_TOKEN_LENGTH = 32;
    private static final Duration EMAIL_TTL = Duration.ofHours(72);
    /** Mã in tay giao chậm (họp phụ huynh, gửi Zalo thủ công) → cho dài. */
    private static final Duration CODE_TTL = Duration.ofDays(30);
    private static final int MIN_PASSWORD_LENGTH = 8;

    private static final int MAX_ATTEMPTS_PER_WINDOW = 10;
    private static final Duration WINDOW = Duration.ofMinutes(10);
    private record Counter(Instant windowStart, AtomicInteger hits) {}
    private final Map<String, Counter> attempts = new ConcurrentHashMap<>();

    private final SecureRandom random = new SecureRandom();

    // ───────────────────────── issue ─────────────────────────

    @Override
    @Transactional
    public Issued issue(User user, Integer issuedByUserId) {
        boolean hasEmail = user.getEmail() != null && !user.getEmail().isBlank();
        ActivationChannel channel = hasEmail ? ActivationChannel.EMAIL : ActivationChannel.CODE;
        Issued issued = create(user.getId(), channel, issuedByUserId);
        if (channel == ActivationChannel.EMAIL) {
            eventPublisher.publishEvent(new ParentActivationIssuedEvent(
                    user.getId(), user.getEmail(), user.getFullName(), issued.rawCode()));
        }
        return issued;
    }

    @Override
    @Transactional
    public Issued reissueCode(Integer userId, Integer issuedByUserId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        if (Boolean.TRUE.equals(user.getIsActive())) {
            throw new BusinessException("Account is already activated.");
        }
        return create(userId, ActivationChannel.CODE, issuedByUserId);
    }

    @Override
    @Transactional
    public Issued reissueCodeForParent(Integer parentId, Integer rootPartnerId, Integer issuedByUserId) {
        Parent parent = parentRepository.findById(parentId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent not found: " + parentId));
        boolean inTenant = parent.getPartnerId() == rootPartnerId
                || (parent.getPartner() != null && rootPartnerId.equals(parent.getPartner().getParentId()));
        if (!inTenant) throw new ResourceNotFoundException("Parent not found: " + parentId);
        if (parent.getUserId() == null) throw new BusinessException("Parent has no login account.");
        return reissueCode(parent.getUserId(), issuedByUserId);
    }

    @Override
    @Transactional
    public void resendEmail(String identifier, String clientIp) {
        throttle(clientIp);
        // WHY luôn im lặng khi không tìm thấy: endpoint public, không để dò tài khoản tồn tại.
        Optional<User> userOpt = findByIdentifier(identifier);
        if (userOpt.isEmpty()) return;
        User user = userOpt.get();
        if (Boolean.TRUE.equals(user.getIsActive())) return;
        if (user.getEmail() == null || user.getEmail().isBlank()) return;
        Issued issued = create(user.getId(), ActivationChannel.EMAIL, null);
        eventPublisher.publishEvent(new ParentActivationIssuedEvent(
                user.getId(), user.getEmail(), user.getFullName(), issued.rawCode()));
    }

    private Issued create(Integer userId, ActivationChannel channel, Integer issuedBy) {
        LocalDateTime now = LocalDateTime.now();
        activationRepository.invalidateAllForUser(userId, now);
        String raw = channel == ActivationChannel.CODE ? randomCode(CODE_LENGTH) : randomCode(LINK_TOKEN_LENGTH);
        LocalDateTime expiresAt = now.plus(channel == ActivationChannel.CODE ? CODE_TTL : EMAIL_TTL);
        activationRepository.save(AccountActivation.builder()
                .userId(userId)
                .channel(channel)
                .codeHash(sha256(raw))
                .expiresAt(expiresAt)
                .issuedBy(issuedBy)
                .build());
        return new Issued(userId, channel, raw, expiresAt);
    }

    // ───────────────────────── redeem ─────────────────────────

    @Override
    @Transactional
    public void redeem(String identifier, String rawCode, String newPassword, String clientIp) {
        throttle(clientIp);
        if (rawCode == null || rawCode.isBlank()) throw new BusinessException("Activation code is required.");
        if (newPassword == null || newPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new BusinessException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
        }
        // Email-link token is case-sensitive base64url; short hand-typed codes are compared
        // upper-case without spaces/dashes. Try the exact token first, then the legacy
        // normalisation so existing short codes keep working.
        String trimmed = rawCode.trim();
        String normalized = trimmed.toUpperCase().replaceAll("[\\s-]", "");
        LocalDateTime now = LocalDateTime.now();
        AccountActivation activation = findUsableActivation(trimmed, now);
        if (activation == null && !normalized.equals(trimmed)) {
            activation = findUsableActivation(normalized, now);
        }
        if (activation == null) {
            throw new BusinessException("Activation code is invalid or has expired.");
        }

        User user = userRepository.findById(activation.getUserId())
                .orElseThrow(() -> new BusinessException("Activation code is invalid or has expired."));

        // CODE ngắn → bắt buộc kèm định danh khớp tài khoản. EMAIL token dài → định danh tuỳ chọn
        // nhưng nếu có thì vẫn phải khớp (chặn dán nhầm link của người khác).
        boolean identifierGiven = identifier != null && !identifier.isBlank();
        if (activation.getChannel() == ActivationChannel.CODE && !identifierGiven) {
            throw new BusinessException("Phone or email is required.");
        }
        if (identifierGiven && !matchesUser(user, identifier)) {
            throw new BusinessException("Activation code is invalid or has expired.");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        user.setIsActive(true);
        if (user.getEmail() != null && !user.getEmail().isBlank()
                && activation.getChannel() == ActivationChannel.EMAIL) {
            user.setEmailConfirmed(true); // bấm được link = sở hữu hộp thư.
        }
        userRepository.save(user);
        activationRepository.invalidateAllForUser(user.getId(), LocalDateTime.now());
        log.info("Account activated: userId={} channel={}", user.getId(), activation.getChannel());
    }

    // ───────────────────────── pending list ─────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<PendingAccount> pendingParents(Integer rootPartnerId) {
        List<Parent> parents = parentRepository.findPendingActivationByPartnerId(rootPartnerId);
        if (parents.isEmpty()) return List.of();

        // Mã còn sống mới nhất của từng user — 1 query, gom theo userId.
        List<Integer> userIds = parents.stream().map(Parent::getUserId).filter(id -> id != null).toList();
        Map<Integer, AccountActivation> latest = new HashMap<>();
        for (AccountActivation a : activationRepository.findByUserIdInAndUsedAtIsNull(userIds)) {
            latest.merge(a.getUserId(), a, (x, y) -> x.getCreatedAt().isAfter(y.getCreatedAt()) ? x : y);
        }

        List<PendingAccount> out = new ArrayList<>(parents.size());
        for (Parent p : parents) {
            AccountActivation a = latest.get(p.getUserId());
            out.add(new PendingAccount(
                    p.getUserId(), p.getId(), p.getFullName(), p.getPhone(), p.getEmail(),
                    a == null ? null : a.getChannel(),
                    a == null ? null : a.getExpiresAt(),
                    p.getCreatedAt()));
        }
        return out;
    }

    // ───────────────────────── helpers ─────────────────────────

    private Optional<User> findByIdentifier(String identifier) {
        if (identifier == null || identifier.isBlank()) return Optional.empty();
        String id = identifier.trim();
        Optional<User> u = userRepository.findByUsername(id);
        if (u.isPresent()) return u;
        if (id.contains("@")) return userRepository.findByEmail(id);
        for (String candidate : PhoneCanonicalizer.loginCandidates(id)) {
            u = userRepository.findByUsername(candidate);
            if (u.isPresent()) return u;
        }
        return Optional.empty();
    }

    private boolean matchesUser(User user, String identifier) {
        String id = identifier.trim();
        String username = user.getUsername() == null ? "" : user.getUsername();
        if (username.equalsIgnoreCase(id)) return true;
        if (user.getEmail() != null && user.getEmail().equalsIgnoreCase(id)) return true;
        return PhoneCanonicalizer.loginCandidates(id).stream().anyMatch(username::equals);
    }

    private AccountActivation findUsableActivation(String code, LocalDateTime now) {
        return activationRepository
                .findFirstByCodeHashAndUsedAtIsNullOrderByCreatedAtDesc(sha256(code))
                .filter(a -> a.isUsable(now))
                .orElse(null);
    }

    private void throttle(String clientIp) {
        String key = clientIp == null ? "?" : clientIp;
        Instant now = Instant.now();
        Counter c = attempts.compute(key, (k, cur) ->
                (cur == null || now.isAfter(cur.windowStart().plus(WINDOW)))
                        ? new Counter(now, new AtomicInteger(0))
                        : cur);
        if (c.hits().incrementAndGet() > MAX_ATTEMPTS_PER_WINDOW) {
            log.warn("Activation rate limit hit: ip={}", key);
            throw new RateLimitedException("Too many attempts. Please try again later.");
        }
        if (attempts.size() > 5_000) {
            attempts.entrySet().removeIf(e -> now.isAfter(e.getValue().windowStart().plus(WINDOW)));
        }
    }

    private String randomCode(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) sb.append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)]);
        return sb.toString();
    }

    static String sha256(String value) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(64);
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
