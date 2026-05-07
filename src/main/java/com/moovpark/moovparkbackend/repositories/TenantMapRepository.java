package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TenantMap;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * TenantMapRepository — truy van TenantMap theo Partner (1:1).
 *
 * WHY @EntityGraph(pins) o findByPartnerId?
 *   -> Hot path: ca admin GET va public GET deu can map + pins. Khong fetch
 *      eager se gay N+1 query (1 query map + 1 query pins per call).
 *      EntityGraph yeu cau Hibernate JOIN san trong 1 SQL.
 */
@Repository
public interface TenantMapRepository extends JpaRepository<TenantMap, Integer> {

    @EntityGraph(attributePaths = {"pins"})
    Optional<TenantMap> findByPartnerId(Integer partnerId);

    boolean existsByPartnerId(Integer partnerId);
}
