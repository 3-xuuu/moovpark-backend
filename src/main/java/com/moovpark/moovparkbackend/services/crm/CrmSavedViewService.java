package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.SavedFilter;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.SavedViewItem;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmSavedView;
import com.moovpark.moovparkbackend.repositories.CrmSavedViewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Bộ lọc khách đã lưu, riêng từng người dùng.
 *
 * <p>WHY lưu JSON của một record có kiểu ({@link SavedFilter}) chứ không lưu chuỗi tuỳ ý: chỉ nhận đúng các trường lọc
 * đã biết, nên không ai nhét dữ liệu lạ vào bảng; và khi đọc ra, bộ lọc luôn đúng hình dạng cho giao diện. Mọi thao tác
 * theo {@code userId} của người gọi, nên không xem hay xoá được bộ lọc của người khác.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmSavedViewService {

    static final int MAX_PER_USER = 30;

    private final CrmSavedViewRepository repository;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<SavedViewItem> list(Integer userId) {
        return repository.findByUserIdOrSharedTrueOrderByNameAsc(userId).stream().map(v -> toItem(v, userId)).toList();
    }

    @Transactional
    public SavedViewItem create(Integer userId, String name, SavedFilter filter) {
        return create(userId, name, filter, false);
    }

    @Transactional
    public SavedViewItem create(Integer userId, String name, SavedFilter filter, boolean shared) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            throw new BusinessException("CRM_VIEW_NAME_REQUIRED", "Cần đặt tên cho bộ lọc");
        }
        if (repository.countByUserId(userId) >= MAX_PER_USER) {
            throw new BusinessException("CRM_VIEW_LIMIT", "Mỗi người lưu tối đa " + MAX_PER_USER + " bộ lọc");
        }
        try {
            return toItem(repository.save(CrmSavedView.builder().userId(userId).name(trimmed)
                    .filters(objectMapper.writeValueAsString(filter)).shared(shared).build()), userId);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không ghi được bộ lọc", e);
        }
    }

    /** Đổi tên, bộ lọc hoặc chia sẻ của bộ lọc CỦA MÌNH. Bộ lọc của đồng nghiệp (kể cả đã chia sẻ) là 404, không sửa được. */
    @Transactional
    public SavedViewItem update(Integer userId, Integer id, String name, SavedFilter filter, Boolean shared) {
        CrmSavedView view = repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bộ lọc " + id));
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            throw new BusinessException("CRM_VIEW_NAME_REQUIRED", "Cần đặt tên cho bộ lọc");
        }
        try {
            view.setName(trimmed);
            view.setFilters(objectMapper.writeValueAsString(filter));
            // Vắng `shared` (client cũ, script) = giữ nguyên: không lặng lẽ gỡ chia sẻ khiến cả đội mất bộ lọc.
            if (shared != null) view.setShared(shared);
            return toItem(repository.save(view), userId);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không ghi được bộ lọc", e);
        }
    }

    @Transactional
    public void delete(Integer userId, Integer id) {
        CrmSavedView view = repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bộ lọc " + id));
        repository.delete(view);
    }

    private SavedViewItem toItem(CrmSavedView v, Integer viewerId) {
        boolean owned = v.getUserId().equals(viewerId);
        try {
            return new SavedViewItem(v.getId(), v.getName(), objectMapper.readValue(v.getFilters(), SavedFilter.class),
                    v.isShared(), owned, v.getUpdatedAt());
        } catch (JsonProcessingException e) {
            // Dữ liệu cũ hỏng hình dạng: trả bộ lọc rỗng thay vì làm hỏng cả danh sách.
            return new SavedViewItem(v.getId(), v.getName(), new SavedFilter(null, null, null, null, null, null, null, null),
                    v.isShared(), owned, v.getUpdatedAt());
        }
    }
}
