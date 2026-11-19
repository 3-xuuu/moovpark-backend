package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PlatformSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlatformSettingRepository extends JpaRepository<PlatformSetting, String> {
}
