package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmAccount;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.repositories.CrmAccountRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmDealRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Account (trung tâm): tìm hoặc tạo account cho một khách. Hồ sơ 360° nằm ở {@link CrmAccountDetailService}.
 *
 * <p>WHY tách khỏi {@link CrmContactService}: contact service đã gần 700 dòng và chỉ cần biết "khách này thuộc account
 * nào". Lớp này chỉ phụ thuộc repository để {@code CrmContactService} gọi được mà không tạo vòng phụ thuộc (hồ sơ 360°
 * cần ngược lại contact service để dựng danh sách khách).</p>
 */
@Service
@RequiredArgsConstructor
public class CrmAccountService {

    private final CrmAccountRepository accountRepository;
    private final CrmMarkets markets;
    private final CrmContactRepository contactRepository;
    private final CrmDealRepository dealRepository;

    /**
     * Khoá gom khách cùng trung tâm. Khách không có tên trung tâm không gom với ai: mỗi người một account, khoá
     * {@code #c<id>} chứa ký tự mà {@link CrmText#fold} không bao giờ sinh ra nên không thể trùng khoá nào khác.
     */
    static String nameKey(String centerName, Integer contactId) {
        String folded = CrmText.fold(centerName);
        return folded.isEmpty() ? "#c" + contactId : folded;
    }

    /**
     * Tìm account của khách, không có thì tạo, rồi gắn vào khách. Thứ tự khớp: partner (một tenant một account), rồi
     * (nước, khoá tên). Gọi SAU khi khách đã có id và đã chuẩn hoá nước/tỉnh (xem {@code CrmContactService#applyGeo}).
     *
     * <p>WHY không ràng buộc duy nhất theo (nước, tên): hai chi nhánh cùng tên là hai trung tâm thật, và nhập tay có
     * thể muốn tách. Hai request cùng lúc có thể tạo hai account trùng tên, vô hại và sales gộp được sau.</p>
     */
    @Transactional
    public CrmAccount ensureFor(CrmContact c) {
        if (c.getAccountId() != null) {
            return accountRepository.getReferenceById(c.getAccountId());
        }
        CrmAccount account = findExisting(c).orElseGet(() -> accountRepository.save(CrmAccount.builder()
                .name(displayName(c))
                .nameKey(nameKey(c.getCenterName(), c.getId()))
                .country(countryOf(c))
                .subdivisionCode(c.getSubdivisionCode())
                .partnerId(c.getPartnerId())
                .ownerUserId(c.getOwnerUserId())
                .build()));
        c.setAccountId(account.getId());
        return account;
    }

    /**
     * Nước của account. Khách tạo qua {@code CrmContactService} đã được chuẩn hoá, nhưng khách cũ hay nhập thẳng vào DB có
     * thể thiếu nước; account.country là NOT NULL nên rơi về nước mặc định thay vì làm hỏng cả lần backfill.
     */
    String countryOf(CrmContact c) {
        return CrmCountries.normalizeOrDefault(c.getCountry(), markets.defaultCountry());
    }

    /**
     * Khớp partner trước (một tenant một account). Rồi khớp (nước, khoá tên), nhưng KHÔNG nhận account của tenant khác: hai
     * trung tâm cùng tên cùng nước nhưng khác partner là hai trung tâm. Account khớp tên mà chưa nối tenant thì nhận partner
     * của khách này (trung tâm đã có hồ sơ bán hàng nay mới dùng nền tảng).
     */
    private Optional<CrmAccount> findExisting(CrmContact c) {
        if (c.getPartnerId() != null) {
            Optional<CrmAccount> byPartner = accountRepository.findByPartnerId(c.getPartnerId());
            if (byPartner.isPresent()) return byPartner;
        }
        String key = nameKey(c.getCenterName(), c.getId());
        if (key.startsWith("#")) return Optional.empty();
        Optional<CrmAccount> byName = accountRepository.findByCountryAndNameKeyOrderByIdAsc(countryOf(c), key).stream()
                .filter(a -> a.getPartnerId() == null || a.getPartnerId().equals(c.getPartnerId()))
                .findFirst();
        byName.ifPresent(a -> {
            if (a.getPartnerId() == null && c.getPartnerId() != null) a.setPartnerId(c.getPartnerId());
        });
        return byName;
    }

    /**
     * Khách vừa được chia người phụ trách (sau {@code routeNew}): account mới tạo mà chưa có chủ thì theo chủ của khách đầu
     * tiên. {@code ensureFor} chạy trước khi chia vùng nên lúc tạo chưa biết chủ.
     */
    @Transactional
    public void adoptOwner(CrmContact c) {
        if (c.getAccountId() == null || c.getOwnerUserId() == null) return;
        accountRepository.findById(c.getAccountId()).ifPresent(a -> {
            if (a.getOwnerUserId() == null) a.setOwnerUserId(c.getOwnerUserId());
        });
    }

    /**
     * Khách đổi tên trung tâm, nước hoặc tỉnh: nếu khách là người DUY NHẤT của account thì account (và nước của deal) đi theo,
     * không thì phạm vi dữ liệu sẽ lọc theo nước cũ. Account có nhiều người liên hệ giữ nguyên: đó là địa chỉ của tổ chức,
     * chỉ đổi được ở hồ sơ trung tâm (Phase 3), không do một người liên hệ sửa.
     */
    @Transactional
    public void followContact(CrmContact c) {
        if (c.getAccountId() == null || contactRepository.countByAccountId(c.getAccountId()) != 1) return;
        accountRepository.findById(c.getAccountId()).ifPresent(a -> {
            a.setName(displayName(c));
            a.setNameKey(nameKey(c.getCenterName(), c.getId()));
            a.setCountry(countryOf(c));
            a.setSubdivisionCode(c.getSubdivisionCode());
            accountRepository.saveAndFlush(a);
            dealRepository.updateCountryByAccount(a.getId(), a.getCountry());
        });
    }

    static String displayName(CrmContact c) {
        if (c.getCenterName() != null && !c.getCenterName().isBlank()) return c.getCenterName().trim();
        if (c.getContactName() != null && !c.getContactName().isBlank()) return c.getContactName().trim();
        return "Khách " + c.getId();
    }
}
