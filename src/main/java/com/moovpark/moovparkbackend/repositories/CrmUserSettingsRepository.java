package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmUserSettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CrmUserSettingsRepository extends JpaRepository<CrmUserSettings, Integer> {
}
