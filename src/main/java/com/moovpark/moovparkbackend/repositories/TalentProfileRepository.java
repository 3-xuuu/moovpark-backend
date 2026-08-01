package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TalentProfileRepository extends JpaRepository<TalentProfile, Integer> {

    Optional<TalentProfile> findByEmail(String email);
}
