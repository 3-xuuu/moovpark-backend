package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CrmTemplateRepository extends JpaRepository<CrmTemplate, Integer> {

    List<CrmTemplate> findByArchivedAtIsNullOrderByNameAsc();

    boolean existsByGroupKeyAndLocale(String groupKey, String locale);
}
