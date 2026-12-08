package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmForm;
import com.moovpark.moovparkbackend.models.enums.CrmFormStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CrmFormRepository extends JpaRepository<CrmForm, Integer> {

    Optional<CrmForm> findBySlug(String slug);

    boolean existsBySlug(String slug);

    /**
     * Khoá dòng form trong giao dịch hiện tại. WHY khoá dòng form thay vì giữ một bộ đếm: số chỗ nhỏ, khoá chỉ xếp hàng các lượt
     * đăng ký của MỘT form, và bộ đếm có thể lệch khi ai đó sửa tay; đếm lại dưới khoá luôn đúng.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM CrmForm f WHERE f.id = :id")
    java.util.Optional<CrmForm> lockById(@Param("id") Integer id);

    @Query("SELECT f FROM CrmForm f WHERE f.kind = com.moovpark.moovparkbackend.models.enums.CrmFormKind.EVENT "
            + "AND f.status IN (com.moovpark.moovparkbackend.models.enums.CrmFormStatus.PUBLISHED, com.moovpark.moovparkbackend.models.enums.CrmFormStatus.CLOSED) "
            + "AND f.eventStartsAt > :from AND f.eventStartsAt < :to")
    List<CrmForm> upcomingEvents(@Param("from") java.time.OffsetDateTime from, @Param("to") java.time.OffsetDateTime to);

    List<CrmForm> findByStatusNotOrderByUpdatedAtDesc(CrmFormStatus status);
}
