package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.StaffTerritory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StaffTerritoryRepository extends JpaRepository<StaffTerritory, StaffTerritory.Key> {

    List<StaffTerritory> findByCountryAndRole(String country, String role);

    List<StaffTerritory> findByCountryInAndRole(java.util.Collection<String> countries, String role);

    List<StaffTerritory> findByUserIdAndRole(Long userId, String role);

    List<StaffTerritory> findByRole(String role);

    List<StaffTerritory> findByUserId(Long userId);

    boolean existsByUserIdAndCountryAndRole(Long userId, String country, String role);

    /** Giám đốc của nước (cờ is_manager, mọi vai): người nhận cảnh báo lead của nước đó. */
    List<StaffTerritory> findByCountryAndManagerTrue(String country);

    /** Mọi dòng giám đốc nước: nguồn người nhận tóm tắt sáng của quản lý. */
    List<StaffTerritory> findByManagerTrue();

    void deleteByUserIdAndCountryAndRole(Long userId, String country, String role);
}
