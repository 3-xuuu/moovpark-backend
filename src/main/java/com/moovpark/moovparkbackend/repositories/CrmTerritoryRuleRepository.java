package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmTerritoryRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CrmTerritoryRuleRepository extends JpaRepository<CrmTerritoryRule, Integer> {

    List<CrmTerritoryRule> findByCountry(String country);

    List<CrmTerritoryRule> findByUserId(Integer userId);

    boolean existsByCountry(String country);
}
