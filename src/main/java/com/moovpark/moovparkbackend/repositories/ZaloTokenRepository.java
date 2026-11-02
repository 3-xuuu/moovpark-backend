package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ZaloToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ZaloTokenRepository extends JpaRepository<ZaloToken, Short> {

    /**
     * Đọc dòng token và khoá nó tới hết transaction. Refresh token của Zalo xoay vòng: hai node cùng làm mới thì node sau dùng
     * refresh token đã bị thay và làm mất cả hai; khoá {@code FOR UPDATE} đặt hai lần làm mới nối tiếp nhau.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM ZaloToken t WHERE t.id = 1")
    Optional<ZaloToken> findForRefresh();
}
