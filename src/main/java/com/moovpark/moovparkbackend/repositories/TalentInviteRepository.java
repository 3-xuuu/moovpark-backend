package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentInvite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface TalentInviteRepository extends JpaRepository<TalentInvite, Integer> {

    Optional<TalentInvite> findByPartnerIdAndTalentProfileIdAndJobPostId(Integer partnerId, Integer talentProfileId, Integer jobPostId);

    org.springframework.data.domain.Page<TalentInvite> findByPartnerIdOrderByCreatedAtDesc(Integer partnerId, org.springframework.data.domain.Pageable pageable);

    long countByPartnerIdAndCreatedAtAfter(Integer partnerId, LocalDateTime since);

    long countByTalentProfileIdAndCreatedAtAfter(Integer talentProfileId, LocalDateTime since);

    @Modifying
    @Query("delete from TalentInvite i where i.talentProfileId = :profileId")
    int deleteByTalentProfileId(@Param("profileId") Integer profileId);
}
