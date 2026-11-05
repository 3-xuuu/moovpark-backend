package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmBrandKit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CrmBrandKitRepository extends JpaRepository<CrmBrandKit, Integer> {

    @Query("SELECT k FROM CrmBrandKit k WHERE k.marketCode = :market")
    Optional<CrmBrandKit> findByMarket(@Param("market") String market);

    @Query("SELECT k FROM CrmBrandKit k WHERE k.marketCode IS NULL")
    Optional<CrmBrandKit> findDefault();
}
