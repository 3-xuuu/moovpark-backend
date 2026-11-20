package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentSavedSearch;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TalentSavedSearchRepository extends JpaRepository<TalentSavedSearch, Integer> {

    List<TalentSavedSearch> findByTalentProfileIdOrderByCreatedAtDescIdDesc(Integer talentProfileId);

    Optional<TalentSavedSearch> findByIdAndTalentProfileId(Integer id, Integer talentProfileId);

    long countByTalentProfileId(Integer talentProfileId);

    Optional<TalentSavedSearch> findByUnsubscribeTokenHash(String unsubscribeTokenHash);

    /** Các tìm kiếm còn bật thông báo, cái chờ lâu nhất trước: vượt trần mỗi lần chạy thì lần sau đến lượt phần còn lại. */
    @Query("select s from TalentSavedSearch s where s.notify = true "
            + "order by coalesce(s.lastNotifiedAt, s.createdAt) asc, s.id asc")
    List<TalentSavedSearch> findDueForDigest(Pageable limit);

    @Modifying
    @Query("delete from TalentSavedSearch s where s.talentProfileId = :profileId")
    int deleteByTalentProfileId(@Param("profileId") Integer profileId);
}
