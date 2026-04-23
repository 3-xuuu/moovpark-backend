package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TenantSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TenantSettingRepository extends JpaRepository<TenantSetting, Integer> {
    Optional<TenantSetting> findByPartnerId(Integer partnerId);
}
