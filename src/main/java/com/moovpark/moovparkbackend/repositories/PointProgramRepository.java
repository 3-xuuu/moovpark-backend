package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointProgram;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PointProgramRepository extends JpaRepository<PointProgram, Integer> {

    Optional<PointProgram> findByRootPartnerId(Integer rootPartnerId);

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PointProgram p WHERE p.rootPartnerId = :rootId")
    Optional<PointProgram> findByRootPartnerIdForUpdate(@Param("rootId") Integer rootPartnerId);

    /** Bản dịch tự động của tên (TranslationListener, §7.16). */
    @org.springframework.data.jpa.repository.Modifying(clearAutomatically = true)
    @org.springframework.data.jpa.repository.Query("UPDATE PointProgram x SET x.unitNameI18n = :i18n WHERE x.id = :id")
    int updateUnitNameI18n(@org.springframework.data.repository.query.Param("id") Integer id,
               @org.springframework.data.repository.query.Param("i18n") java.util.Map<String, String> i18n);
}
