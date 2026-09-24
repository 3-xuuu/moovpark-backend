package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TenantMapPin;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Map;

public interface TenantMapPinRepository extends JpaRepository<TenantMapPin, Integer> {
    @Modifying(clearAutomatically = true)
    @Query("UPDATE TenantMapPin p SET p.customLabelI18n = :i18n WHERE p.id = :id")
    int updateCustomLabelI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
}
