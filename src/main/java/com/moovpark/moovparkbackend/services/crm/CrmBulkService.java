package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmBulkRequests.BulkAction;
import com.moovpark.moovparkbackend.dto.request.CrmBulkRequests.BulkOp;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.AssignOwner;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeStage;
import com.moovpark.moovparkbackend.dto.response.CrmBulkResponses.BulkResult;
import com.moovpark.moovparkbackend.dto.response.CrmBulkResponses.Skipped;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactSpecs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Thao tác hàng loạt trên khách: gán người phụ trách, đổi giai đoạn, thêm/gỡ tag.
 *
 * <p>WHY không {@code @Transactional} cả lô: một khách lỗi (đã xoá GDPR, ngoài quyền, đổi chủ giữa chừng) không được làm hỏng
 * 999 khách còn lại, và một ngoại lệ ném qua proxy {@code @Transactional} đánh dấu cả transaction là chỉ-huỷ. Mỗi khách một
 * transaction ngắn, khách nào lỗi thì vào {@code skipped} kèm mã lý do. Riêng tag chạy MỘT lần cho cả nhóm khách hợp lệ vì
 * thao tác này không có điều kiện riêng từng khách.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmBulkService {

    static final int MAX_BY_IDS = 100;
    static final int MAX_BY_FILTER = 1000;

    private final CrmContactRepository contactRepository;
    private final CrmContactService contactService;
    private final CrmAuditService auditService;
    private final PlatformTransactionManager txManager;

    public BulkResult run(BulkAction action, User user, CrmScope scope) {
        boolean tagsOnly = action.op() == BulkOp.ADD_TAGS || action.op() == BulkOp.REMOVE_TAGS;
        if (!tagsOnly && !isSalesOrAdmin(user)) {
            throw new ForbiddenException("Marketing chỉ được thêm hoặc gỡ tag hàng loạt");
        }
        List<Integer> targets = resolveTargets(action, user, scope);
        // Một câu: khách nào trong đích mà người này thấy được và chưa bị xoá dữ liệu. Còn lại là NOT_FOUND (cùng mã với khách
        // không tồn tại: không lộ khách ngoài phạm vi tồn tại).
        Specification<CrmContact> writable = CrmContactSpecs.visibleTo(scope)
                .and((root, q, cb) -> root.get("id").in(targets))
                .and((root, q, cb) -> cb.isNull(root.get("erasedAt")));
        Set<Integer> allowed = contactRepository.findAll(writable).stream().map(CrmContact::getId).collect(Collectors.toSet());

        List<Skipped> skipped = new ArrayList<>();
        List<Integer> ok = new ArrayList<>();
        for (Integer id : targets) {
            if (allowed.contains(id)) ok.add(id);
            else skipped.add(new Skipped(id, "NOT_FOUND"));
        }

        int updated = switch (action.op()) {
            case ADD_TAGS -> tags(ok, action.tags(), Set.of());
            case REMOVE_TAGS -> tags(ok, Set.of(), action.tags());
            case ASSIGN_OWNER -> perContact(ok, skipped, id -> contactService.assignOwner(id, new AssignOwner(action.ownerUserId()), user, scope));
            case CHANGE_STAGE -> {
                if (action.stage() == null) throw new BusinessException("CRM_BULK_STAGE_REQUIRED", "Chọn giai đoạn cần chuyển");
                yield perContact(ok, skipped, id -> contactService.changeStage(id,
                        new ChangeStage(action.stage(), action.lostReason(), null), user.getId()));
            }
        };

        new TransactionTemplate(txManager).executeWithoutResult(s -> auditService.record(CrmAuditService.BULK_ACTION, user.getId(), null, null,
                Map.of("op", action.op().name(), "requested", targets.size(), "updated", updated, "skipped", skipped.size())));
        return new BulkResult(targets.size(), updated, List.copyOf(skipped));
    }

    private List<Integer> resolveTargets(BulkAction action, User user, CrmScope scope) {
        boolean byIds = action.ids() != null && !action.ids().isEmpty();
        boolean byFilter = action.filter() != null;
        if (byIds == byFilter) {
            throw new BusinessException("CRM_BULK_TARGET_REQUIRED", "Chọn khách bằng danh sách id hoặc bằng bộ lọc, không cả hai và không bỏ trống");
        }
        if (byIds) {
            if (action.ids().stream().anyMatch(java.util.Objects::isNull)) {
                throw new BusinessException("CRM_BULK_IDS_INVALID", "Danh sách id có phần tử trống");
            }
            return List.copyOf(new LinkedHashSet<>(action.ids()));
        }

        if (action.expectedCount() == null || action.expectedCount() < 0) {
            throw new BusinessException("CRM_BULK_COUNT_REQUIRED", "Chọn theo bộ lọc cần kèm số khách đã thấy trên màn hình");
        }
        Specification<CrmContact> spec = CrmContactSpecs.fromFilter(action.filter(), user.getId(), scope)
                .and((root, q, cb) -> cb.isNull(root.get("erasedAt")));
        long count = contactRepository.count(spec);
        if (count != action.expectedCount()) {
            throw new ConflictException("CRM_BULK_STALE", "Danh sách đã đổi (" + count + " khách, bạn thấy " + action.expectedCount() + "). Hãy tải lại rồi chọn lại");
        }
        if (count > MAX_BY_FILTER) {
            throw new BusinessException("CRM_BULK_TOO_MANY", "Tối đa " + MAX_BY_FILTER + " khách mỗi lần; bộ lọc này có " + count);
        }
        return contactRepository.findAll(spec, PageRequest.of(0, MAX_BY_FILTER, Sort.by("id"))).stream().map(CrmContact::getId).toList();
    }

    private int tags(List<Integer> ids, Set<String> add, Set<String> remove) {
        if (ids.isEmpty()) return 0;
        return new TransactionTemplate(txManager).execute(s -> contactService.bulkTags(ids, add, remove));
    }

    /** Mỗi khách một transaction; lỗi thì ghi lý do và đi tiếp. Trả số khách đã đổi. */
    private int perContact(List<Integer> ids, List<Skipped> skipped, java.util.function.Consumer<Integer> action) {
        int updated = 0;
        for (Integer id : ids) {
            try {
                new TransactionTemplate(txManager).executeWithoutResult(s -> action.accept(id));
                updated++;
            } catch (BusinessException e) {
                skipped.add(new Skipped(id, e.getErrorCode() != null ? e.getErrorCode() : "INVALID"));
            } catch (ConflictException e) {
                skipped.add(new Skipped(id, "CONFLICT"));
            } catch (ForbiddenException e) {
                skipped.add(new Skipped(id, "FORBIDDEN"));
            } catch (ResourceNotFoundException e) {
                skipped.add(new Skipped(id, "NOT_FOUND"));
            } catch (RuntimeException e) {
                // Lỗi bất ngờ ở MỘT khách (khoá lạc quan, ràng buộc dữ liệu) không được bỏ dở cả lô: các khách trước đó đã commit,
                // nên phải đi tiếp, ghi nhật ký và báo khách này là bị bỏ qua.
                log.warn("Bulk {} failed for CRM contact {}", "per-contact", id, e);
                skipped.add(new Skipped(id, "ERROR"));
            }
        }
        return updated;
    }

    private static boolean isSalesOrAdmin(User user) {
        return user.getRoles() != null && (user.getRoles().contains(UserRole.SYSTEM_SALES) || user.getRoles().contains(UserRole.SYSTEM_ADMIN));
    }
}
