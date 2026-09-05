package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferrerType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AffiliateAccountRepository extends JpaRepository<AffiliateAccount, Long> {

    Optional<AffiliateAccount> findByCode(String code);

    boolean existsByCode(String code);

    Optional<AffiliateAccount> findByReferrerTypeAndReferrerRefId(
            AffiliateReferrerType referrerType, Integer referrerRefId);

    List<AffiliateAccount> findAllByOrderByCreatedAtDesc();

    /**
     * Resolve theo email — username đăng nhập của KOL tự đăng ký.
     *
     * WHY LOWER() ở cả 2 vế thay vì findByEmail thường?
     * -> Postgres so sánh chuỗi PHÂN BIỆT hoa/thường. Đăng ký lưu email đã
     *    lowercase nhưng người dùng gõ "John@x.com" lúc login sẽ không khớp
     *    → fail oan. Chính lỗi này đã xảy ra ở portal investor (xem
     *    PortalAuthController.login). Khớp với UNIQUE index trên LOWER(email).
     */
    @Query("SELECT a FROM AffiliateAccount a WHERE LOWER(a.email) = LOWER(:email)")
    Optional<AffiliateAccount> findByEmailIgnoreCase(@Param("email") String email);

    List<AffiliateAccount> findAllByStatusOrderByCreatedAtDesc(String status);

    /** Hồ sơ KOL tự đăng ký đang chờ duyệt — badge "cần xử lý" của trang admin. */
    long countByStatus(String status);

    /** Hồ sơ đã nộp chứng từ, chờ admin thẩm định — cùng badge. */
    long countByKycStatus(com.moovpark.moovparkbackend.models.enums.AffiliateKycStatus kycStatus);
}
