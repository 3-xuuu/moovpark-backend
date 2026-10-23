package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentCertificate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TalentCertificateRepository extends JpaRepository<TalentCertificate, Integer> {

    List<TalentCertificate> findByTalentProfileIdOrderByIdAsc(Integer talentProfileId);

    List<TalentCertificate> findByTalentProfileIdInOrderByIdAsc(Collection<Integer> talentProfileIds);

    Optional<TalentCertificate> findByIdAndTalentProfileId(Integer id, Integer talentProfileId);

    long countByTalentProfileId(Integer talentProfileId);
}
