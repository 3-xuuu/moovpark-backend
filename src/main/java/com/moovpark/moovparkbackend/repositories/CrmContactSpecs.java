package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Điều kiện lọc danh sách khách CRM. Chỉ thêm điều kiện cho tham số có giá trị.
 *
 * <p>WHY Specification thay vì một {@code @Query} dài kiểu {@code (:x IS NULL OR c.x = :x)}: Postgres không suy ra
 * được kiểu của tham số NULL ("could not determine data type of parameter") và hàm trên tham số NULL cũng hỏng
 * ("function lower(bytea) does not exist"). Với Specification, tham số NULL không bao giờ được bind vào SQL.</p>
 */
public final class CrmContactSpecs {

    private CrmContactSpecs() {}

    /**
     * @param silentBefore chỉ lấy khách có mốc hoạt động cuối (hoặc ngày tạo, nếu chưa có) trước thời điểm này
     * @param tag          đã chuẩn hoá chữ thường
     * @param q            khớp một phần tên trung tâm / người liên hệ; email mã hoá nên không tìm theo email ở đây
     */
    public static Specification<CrmContact> matching(CrmStage stage, CrmSource source, Integer ownerId,
                                                     boolean unassigned, String province, Integer minScore,
                                                     LocalDateTime silentBefore, String tag, String q) {
        return (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (stage != null) all.add(cb.equal(root.get("stage"), stage));
            if (source != null) all.add(cb.equal(root.get("source"), source));
            if (ownerId != null) all.add(cb.equal(root.get("ownerUserId"), ownerId));
            if (unassigned) all.add(cb.isNull(root.get("ownerUserId")));
            if (province != null && !province.isBlank()) all.add(cb.equal(root.get("province"), province.trim()));
            if (minScore != null) all.add(cb.greaterThanOrEqualTo(root.get("score"), minScore));
            if (silentBefore != null) {
                all.add(cb.lessThan(cb.coalesce(root.<LocalDateTime>get("lastActivityAt"), root.<LocalDateTime>get("createdAt")),
                        silentBefore));
            }
            // isMember sinh EXISTS trên bảng tag, không JOIN: khách nhiều tag không bị nhân bản dòng làm sai tổng trang.
            if (tag != null && !tag.isBlank()) all.add(cb.isMember(tag, root.<java.util.Set<String>>get("tags")));
            if (q != null && !q.isBlank()) {
                String pattern = "%" + escapeLike(q.trim().toLowerCase(Locale.ROOT)) + "%";
                all.add(cb.or(
                        cb.like(cb.lower(root.get("centerName")), pattern, '\\'),
                        cb.like(cb.lower(root.get("contactName")), pattern, '\\')));
            }
            return cb.and(all.toArray(new Predicate[0]));
        };
    }

    /** Người dùng gõ % hoặc _ thì tìm đúng ký tự đó, không phải ký tự đại diện. */
    static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
