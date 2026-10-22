package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TuitionCreditAccount;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface TuitionCreditAccountRepository extends JpaRepository<TuitionCreditAccount,Integer> {
    @Modifying
    @Query(value="INSERT INTO tuition_credit_accounts(student_id,root_tenant_id) VALUES (:student,:root) ON CONFLICT (student_id) DO NOTHING",nativeQuery=true)
    void ensureAccount(@Param("student") Integer studentId,@Param("root") Integer rootId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM TuitionCreditAccount a WHERE a.studentId=:student")
    Optional<TuitionCreditAccount> lockAccount(@Param("student") Integer studentId);
}
