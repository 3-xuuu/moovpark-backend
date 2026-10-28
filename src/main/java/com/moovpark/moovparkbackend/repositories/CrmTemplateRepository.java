package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmTemplate;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CrmTemplateRepository extends JpaRepository<CrmTemplate, Integer> {

    List<CrmTemplate> findByArchivedAtIsNullOrderByNameAsc();

    List<CrmTemplate> findByKindAndArchivedAtIsNullOrderByNameAsc(CrmTemplateKind kind);
}
