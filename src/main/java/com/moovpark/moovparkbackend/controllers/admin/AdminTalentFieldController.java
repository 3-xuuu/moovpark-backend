package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.TalentField;
import com.moovpark.moovparkbackend.repositories.TalentFieldRepository;
import com.moovpark.moovparkbackend.utils.SlugGenerator;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Admin sửa danh mục ngành / môn của bộ lọc việc làm (talent_fields). {@code code} và {@code slug} cố định sau khi tạo
 * (slug nằm trong URL landing đã được index); muốn ẩn thì {@code active=false} thay vì xoá vì tin đã trỏ tới mã.
 */
@RestController
@RequestMapping("/api/admin/talent/fields")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "Admin · Talent fields", description = "Job field / subject taxonomy for the Talent filter (SYSTEM_ADMIN only)")
public class AdminTalentFieldController {

    private final TalentFieldRepository repository;

    public record FieldView(String code, String slug, String groupCode, Map<String, String> nameI18n, Integer sortOrder, boolean active) {
        static FieldView of(TalentField f) {
            return new FieldView(f.getCode(), f.getSlug(), f.getGroupCode(), f.getNameI18n(), f.getSortOrder(), f.isActive());
        }
    }

    public record CreateFieldRequest(
            @NotBlank @Pattern(regexp = "[A-Z0-9_]{2,40}", message = "code must be UPPER_SNAKE_CASE") String code,
            /** Bỏ trống thì sinh từ tên tiếng Việt (hoặc tiếng Anh). */
            @Size(max = 60) String slug,
            @NotBlank @Size(max = 30) String groupCode,
            @jakarta.validation.constraints.NotEmpty Map<String, String> nameI18n,
            Integer sortOrder) {}

    public record UpdateFieldRequest(@Size(max = 30) String groupCode, Map<String, String> nameI18n, Integer sortOrder, Boolean active) {}

    @GetMapping
    public List<FieldView> list() {
        return repository.findAllByOrderBySortOrderAscCodeAsc().stream().map(FieldView::of).toList();
    }

    @PostMapping
    @Transactional
    public ResponseEntity<FieldView> create(@Valid @RequestBody CreateFieldRequest r) {
        if (repository.existsById(r.code())) throw new BusinessException("Field code already exists.");
        String slug = r.slug() != null && !r.slug().isBlank() ? SlugGenerator.toSlug(r.slug())
                : SlugGenerator.toSlug(r.nameI18n().getOrDefault("vi", r.nameI18n().getOrDefault("en", r.code())));
        if (slug.isEmpty()) throw new BusinessException("Cannot derive a slug; provide one.");
        // Slug cũng là token trong URL landing, không được trùng slug khác (ngành khác, cấp bậc, loại hình, tỉnh).
        if (repository.existsBySlug(slug) || TalentFieldSlugs.reserved(slug)) throw new BusinessException("Slug already in use: " + slug);
        var saved = repository.save(TalentField.builder().code(r.code()).slug(slug).groupCode(r.groupCode())
                .nameI18n(r.nameI18n()).sortOrder(r.sortOrder() == null ? 0 : r.sortOrder()).active(true).build());
        return ResponseEntity.ok(FieldView.of(saved));
    }

    @PutMapping("/{code}")
    @Transactional
    public FieldView update(@PathVariable String code, @Valid @RequestBody UpdateFieldRequest r) {
        var f = repository.findById(code).orElseThrow(() -> new ResourceNotFoundException("Field not found."));
        if (r.groupCode() != null && !r.groupCode().isBlank()) f.setGroupCode(r.groupCode());
        if (r.nameI18n() != null && !r.nameI18n().isEmpty()) f.setNameI18n(r.nameI18n());
        if (r.sortOrder() != null) f.setSortOrder(r.sortOrder());
        if (r.active() != null) f.setActive(r.active());
        return FieldView.of(repository.save(f));
    }
}
