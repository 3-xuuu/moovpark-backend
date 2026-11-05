package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.CrmUserSettings;
import com.moovpark.moovparkbackend.repositories.CrmUserSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Địa chỉ trả lời giống người thật cho từng sales ({@code lan.nguyen@reply.moovpark.com}).
 *
 * <p>WHY dịch vụ riêng: alias vừa là thứ ta in vào Reply-To (gửi đi) vừa là khoá tra ngược khi khách trả lời (thư đến).
 * Hai đầu phải dùng chung một quy tắc chuẩn hoá và danh sách tên giữ chỗ, nếu không sẽ lệch và thư khách rơi vào hàng chưa xác minh.</p>
 *
 * <p>Alias sinh lười ở lần gửi đầu tiên: không cần backfill cho người chưa bao giờ gửi thư.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmReplyAliasService {

    /** Chữ thường/số, được chứa . _ - ở giữa; 2-64 ký tự. Không chứa '+' để không bao giờ trùng dạng {@code r+<token>}. */
    static final Pattern VALID = Pattern.compile("^[a-z0-9][a-z0-9._-]{0,62}[a-z0-9]$");

    /** Địa chỉ chức năng: giữ lại cho chiến dịch (hello) và để khách không đoán được hộp thư hệ thống. */
    static final Set<String> RESERVED = Set.of("hello", "sales", "news", "noreply", "no-reply", "admin", "support", "info",
            "contact", "postmaster", "abuse", "webmaster", "hostmaster", "mailer-daemon", "reply", "team");

    private final CrmUserSettingsRepository repository;
    private final CrmUserNames userNames;
    @Value("${app.crm.mail.reply-domain}")
    private String replyDomain;

    /** Dạng chuẩn của alias: bỏ dấu, chữ thường, mọi chuỗi ký tự lạ thành một dấu chấm. Trả null nếu không còn gì. */
    static String slug(String name) {
        if (name == null) return null;
        // đ/Đ không phân rã được bằng NFD nên đổi tay trước.
        String ascii = Normalizer.normalize(name.replace('đ', 'd').replace('Đ', 'D'), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        String s = ascii.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", ".").replaceAll("^\\.+|\\.+$", "");
        if (s.length() > 40) s = s.substring(0, 40).replaceAll("\\.+$", "");
        return s.isEmpty() ? null : s;
    }

    /**
     * Alias của người này, tạo nếu chưa có. Chạy trong transaction riêng: outbox gọi trong lúc chuẩn bị thư, và một lần tạo
     * trùng đua nhau (hai luồng cùng tạo) không được làm hỏng transaction gọi.
     * @return alias, hoặc null khi không đặt được (không có tên dùng được) — gọi sẽ dùng địa chỉ token cũ
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String ensureAlias(Integer userId) {
        if (userId == null) return null;
        CrmUserSettings s = repository.findById(userId).orElseGet(() -> CrmUserSettings.builder().userId(userId).build());
        if (s.getReplyAlias() != null) return s.getReplyAlias();

        String base = slug(firstNonBlank(s.getDisplayName(), userNames.nameOf(userId)));
        if (base == null || base.length() < 2) return null;
        String candidate = base;
        for (int n = 2; isTaken(candidate, userId); n++) {
            candidate = base + n;
            if (n > 999) return null;
        }
        s.setReplyAlias(candidate);
        s.setUpdatedAt(LocalDateTime.now());
        repository.save(s);
        return candidate;
    }

    /** Alias đã có của người này, không tạo mới và không mở transaction riêng (đường nhanh cho mỗi thư gửi đi). */
    public Optional<String> find(Integer userId) {
        return userId == null ? Optional.empty() : repository.findById(userId).map(CrmUserSettings::getReplyAlias);
    }

    /** Đặt alias do người dùng chọn. Báo lỗi rõ ràng khi sai dạng hoặc đã có người dùng. */
    @Transactional
    public String set(Integer userId, String requested) {
        String alias = requested == null ? "" : requested.trim().toLowerCase(Locale.ROOT);
        if (!VALID.matcher(alias).matches()) {
            throw new BusinessException("CRM_REPLY_ALIAS_INVALID",
                    "Địa chỉ trả lời gồm 2-64 ký tự: chữ không dấu, số, dấu chấm, gạch dưới hoặc gạch ngang");
        }
        if (isTaken(alias, userId)) {
            throw new BusinessException("CRM_REPLY_ALIAS_TAKEN", "Địa chỉ này đã có người dùng hoặc được giữ chỗ");
        }
        CrmUserSettings s = repository.findById(userId).orElseGet(() -> CrmUserSettings.builder().userId(userId).build());
        s.setReplyAlias(alias);
        s.setUpdatedAt(LocalDateTime.now());
        repository.save(s);
        return alias;
    }

    /** {@code "Lan Nguyen" <lan.nguyen@reply.moovpark.com>}; tên bỏ ký tự phá cú pháp header. */
    public String replyToHeader(String alias, String displayName) {
        String address = alias + "@" + replyDomain.toLowerCase(Locale.ROOT);
        if (displayName == null || displayName.isBlank()) return address;
        String clean = displayName.replaceAll("[\"<>\\r\\n]", " ").trim();
        return "\"" + clean + "\" <" + address + ">";
    }

    private boolean isTaken(String alias, Integer exceptUserId) {
        if (RESERVED.contains(alias)) return true;
        return repository.findByReplyAlias(alias).map(o -> !o.getUserId().equals(exceptUserId)).orElse(false);
    }

    private static String firstNonBlank(String a, String b) {
        return a != null && !a.isBlank() ? a : b;
    }
}
