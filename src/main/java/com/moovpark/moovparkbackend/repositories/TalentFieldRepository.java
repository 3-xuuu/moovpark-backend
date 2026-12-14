package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentField;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TalentFieldRepository extends JpaRepository<TalentField, String> {

    List<TalentField> findByActiveTrueOrderBySortOrderAscCodeAsc();

    List<TalentField> findAllByOrderBySortOrderAscCodeAsc();

    boolean existsBySlug(String slug);
}
