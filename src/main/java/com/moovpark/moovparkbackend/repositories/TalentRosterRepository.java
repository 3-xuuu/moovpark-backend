package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentRoster;
import com.moovpark.moovparkbackend.models.enums.TalentRosterStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TalentRosterRepository extends JpaRepository<TalentRoster, Integer> {

    Optional<TalentRoster> findByTokenHash(String tokenHash);

    Optional<TalentRoster> findByIdAndPartnerId(Integer id, Integer partnerId);

    Optional<TalentRoster> findByIdAndTalentProfileId(Integer id, Integer talentProfileId);

    Optional<TalentRoster> findFirstByPartnerIdAndTalentProfileIdAndStatusIn(Integer partnerId, Integer profileId,
                                                                           Collection<TalentRosterStatus> statuses);

    Optional<TalentRoster> findFirstByPartnerIdAndTalentProfileIdAndStatusOrderByEndedAtDesc(Integer partnerId, Integer profileId,
                                                                                            TalentRosterStatus status);

    List<TalentRoster> findByPartnerIdOrderByIdDesc(Integer partnerId);

    List<TalentRoster> findByTalentProfileIdOrderByIdDesc(Integer talentProfileId);

    List<TalentRoster> findByTalentProfileIdInAndStatus(Collection<Integer> profileIds, TalentRosterStatus status);

    long countByPartnerIdAndStatusIn(Integer partnerId, Collection<TalentRosterStatus> statuses);

    long countByPartnerIdAndInvitedAtAfter(Integer partnerId, LocalDateTime since);

    long countByTalentProfileIdAndInvitedAtAfter(Integer talentProfileId, LocalDateTime since);

    boolean existsByTalentProfileIdAndStatus(Integer talentProfileId, TalentRosterStatus status);

    @Query("select r from TalentRoster r where (:status is null or r.status = :status) order by r.id desc")
    Page<TalentRoster> adminList(@Param("status") TalentRosterStatus status, Pageable pageable);

    @Modifying
    @Query("delete from TalentRoster r where r.talentProfileId = :profileId")
    int deleteByTalentProfileId(@Param("profileId") Integer profileId);
}
