package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TenantStorageObject;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TenantStorageObjectRepository extends JpaRepository<TenantStorageObject, Integer> {

    @Query("SELECT COALESCE(SUM(o.fileSizeBytes), 0) FROM TenantStorageObject o WHERE o.rootTenantId = :rootId")
    long sumBytesByRootTenantId(@Param("rootId") Integer rootId);

    void deleteByFileUrl(String fileUrl);

    java.util.Optional<TenantStorageObject> findByFileUrl(String fileUrl);
}
