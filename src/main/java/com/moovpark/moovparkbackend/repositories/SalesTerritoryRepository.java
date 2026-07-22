package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.SalesTerritory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SalesTerritoryRepository extends JpaRepository<SalesTerritory, SalesTerritory.Key> {

    List<SalesTerritory> findByCountry(String country);

    List<SalesTerritory> findByUserId(Long userId);

    boolean existsByUserIdAndCountry(Long userId, String country);

    void deleteByUserIdAndCountry(Long userId, String country);
}
