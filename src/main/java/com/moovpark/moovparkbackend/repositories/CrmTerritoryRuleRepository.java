package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmTerritoryRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CrmTerritoryRuleRepository extends JpaRepository<CrmTerritoryRule, Integer> {

    List<CrmTerritoryRule> findByCountry(String country);

    List<CrmTerritoryRule> findByUserId(Integer userId);

    /** Một câu cho cả đội (màn Đội của tôi), thay cho một câu mỗi nhân viên. */
    List<CrmTerritoryRule> findByUserIdIn(java.util.Collection<Integer> userIds);

    /** Xoá luật tỉnh của một người ở một nước (khi bỏ vùng sales của họ ở nước đó). */
    @org.springframework.data.jpa.repository.Modifying
    int deleteByUserIdAndCountry(Integer userId, String country);

    boolean existsByCountry(String country);
}
