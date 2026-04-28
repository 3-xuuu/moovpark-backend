package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Stat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StatRepository extends JpaRepository<Stat, Integer> {
    List<Stat> findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(Integer partnerId, Boolean isActive);
    List<Stat> findByPartnerIdOrderByDisplayOrderAsc(Integer partnerId);
}
