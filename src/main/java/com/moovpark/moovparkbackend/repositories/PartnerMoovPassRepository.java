package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PartnerMoovPass;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PartnerMoovPassRepository extends JpaRepository<PartnerMoovPass, Integer> {

    Optional<PartnerMoovPass> findByUserId(String userId);
}
