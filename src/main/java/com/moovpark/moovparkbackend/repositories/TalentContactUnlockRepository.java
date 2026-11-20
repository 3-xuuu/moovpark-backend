package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentContactUnlock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface TalentContactUnlockRepository extends JpaRepository<TalentContactUnlock, Integer> {

    Optional<TalentContactUnlock> findByPartnerIdAndTalentProfileId(Integer partnerId, Integer talentProfileId);

    /** Xoá khi gia sư xoá hồ sơ (TalentPrivacyService). Sổ Credits của tổ chức giữ nguyên, đó là hoá đơn của họ. */
    @Modifying
    @Query("delete from TalentContactUnlock u where u.talentProfileId = :profileId")
    int deleteByTalentProfileId(@Param("profileId") Integer profileId);
}
