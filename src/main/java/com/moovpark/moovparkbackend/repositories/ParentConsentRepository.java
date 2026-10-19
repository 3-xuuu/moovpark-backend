package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ParentConsent;
import com.moovpark.moovparkbackend.models.enums.ConsentPurpose;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ParentConsentRepository extends JpaRepository<ParentConsent, Integer> {

    Optional<ParentConsent> findFirstByParentIdAndPurposeOrderByIdDesc(Integer parentId, ConsentPurpose purpose);

    List<ParentConsent> findByParentIdOrderByIdDesc(Integer parentId);
}
