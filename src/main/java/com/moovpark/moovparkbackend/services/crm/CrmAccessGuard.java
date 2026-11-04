package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmAccount;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmDeal;
import com.moovpark.moovparkbackend.models.CrmQuote;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.CrmAccountDealSpecs;
import com.moovpark.moovparkbackend.repositories.CrmAccountRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmDealRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactSpecs;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.CrmQuoteRepository;
import com.moovpark.moovparkbackend.repositories.CrmQuoteSpecs;
import com.moovpark.moovparkbackend.repositories.CrmTaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * Chặn đọc/ghi khách ngoài phạm vi theo id (IDOR), theo mẫu {@code InvestmentAccessGuard}. Gọi ở MỌI route có id khách
 * (hoặc id thư/việc suy ra khách).
 *
 * <p>WHY trả 404 giống hệt "không có khách này" thay vì 403: 403 cho biết id đó tồn tại, cho người ngoài phạm vi dò được
 * khách của vùng khác bằng cách đếm id. Cả hai trường hợp cùng một thông báo.</p>
 */
@Component
@RequiredArgsConstructor
public class CrmAccessGuard {

    private final CrmContactRepository contactRepository;
    private final CrmScopeService scopeService;
    private final CrmMessageRepository messageRepository;
    private final CrmTaskRepository taskRepository;
    private final CrmAccountRepository accountRepository;
    private final CrmDealRepository dealRepository;
    private final CrmQuoteRepository quoteRepository;

    /** Nạp khách nếu người này được thấy, ngược lại 404. */
    public CrmContact requireContact(Integer id, User user) {
        return contactRepository.findOne(visibleAndId(id, user))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách CRM " + id));
    }

    /**
     * Như {@link #requireVisible} và còn từ chối khách đã xoá dữ liệu (GDPR): dòng ẩn danh không được sửa, gán, gắn tag hay
     * ghi chú vào, vì mọi lần ghi có thể đưa dữ liệu cá nhân trở lại hoặc làm lệch khoá chặn nhập lại.
     */
    public void requireWritable(Integer id, User user) {
        if (id == null || contactRepository.count(visibleAndId(id, user).and((root, query, cb) -> cb.isNull(root.get("erasedAt")))) == 0) {
            throw new ResourceNotFoundException("Không tìm thấy khách CRM " + id);
        }
    }

    /** Như {@link #requireContact} nhưng không cần nội dung khách (thư, việc, dòng thời gian...). */
    public void requireVisible(Integer id, User user) {
        if (id == null || contactRepository.count(visibleAndId(id, user)) == 0) {
            throw new ResourceNotFoundException("Không tìm thấy khách CRM " + id);
        }
    }

    /** Thư thuộc khách ngoài phạm vi (hoặc không có thư) thì 404. */
    public void requireVisibleMessage(Integer messageId, User user) {
        Integer contactId = messageRepository.findById(messageId).map(m -> m.getContactId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thư " + messageId));
        requireVisible(contactId, user);
    }

    /** Việc thuộc khách ngoài phạm vi (hoặc không có việc) thì 404. */
    public void requireVisibleTask(Integer taskId, User user) {
        Integer contactId = taskRepository.findById(taskId).map(t -> t.getContactId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy việc " + taskId));
        requireVisible(contactId, user);
    }

    /** Mọi id phải thấy được VÀ ghi được; một id ngoài phạm vi (hoặc đã xoá) làm cả lô bị từ chối. */
    public void requireAllVisible(Collection<Integer> ids, User user) {
        Set<Integer> wanted = new HashSet<>(ids);
        if (wanted.isEmpty()) return;
        long visible = contactRepository.count(visible(user).and((root, query, cb) -> root.get("id").in(wanted))
                .and((root, query, cb) -> cb.isNull(root.get("erasedAt"))));
        if (visible != wanted.size()) {
            throw new ResourceNotFoundException("Có khách không tìm thấy trong danh sách đã chọn");
        }
    }

    /** Nạp trung tâm nếu người này thấy được (theo luật vùng hoặc có một người liên hệ thấy được), ngược lại 404. */
    public CrmAccount requireAccount(Integer id, User user) {
        return accountRepository.findOne(CrmAccountDealSpecs.accountVisibleTo(scopeService.of(user))
                        .and((root, query, cb) -> cb.equal(root.get("id"), id)))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy trung tâm " + id));
    }

    /** Nạp deal nếu người này thấy được, ngược lại 404 (cùng thông báo như deal không tồn tại, như {@link #requireContact}). */
    public CrmDeal requireDeal(Integer id, User user) {
        return dealRepository.findOne(CrmAccountDealSpecs.dealVisibleTo(scopeService.of(user))
                        .and((root, query, cb) -> cb.equal(root.get("id"), id)))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy deal " + id));
    }

    /**
     * Nạp báo giá nếu deal của nó nằm trong phạm vi, ngược lại 404. Báo giá không có cột phạm vi riêng: quyền của báo
     * giá là quyền của deal, nên một chỗ đổi luật vùng là cả hai đổi theo.
     */
    public CrmQuote requireQuote(Integer id, User user) {
        return quoteRepository.findOne(CrmQuoteSpecs.visibleTo(scopeService.of(user))
                        .and((root, query, cb) -> cb.equal(root.get("id"), id)))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy báo giá " + id));
    }

    public CrmScope scopeOf(User user) {
        return scopeService.of(user);
    }

    private Specification<CrmContact> visible(User user) {
        return CrmContactSpecs.visibleTo(scopeService.of(user));
    }

    private Specification<CrmContact> visibleAndId(Integer id, User user) {
        return visible(user).and((root, query, cb) -> cb.equal(root.get("id"), id));
    }
}
