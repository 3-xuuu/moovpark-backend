package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Banner;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BannerRepository extends JpaRepository<Banner, Integer> {

    List<Banner> findByPartnerId(Integer partnerId);

    List<Banner> findByPartnerIdAndIsActiveTrue(Integer partnerId);

    Optional<Banner> findByIdAndPartnerId(Integer id, Integer partnerId);

    long countByPartnerIdAndIsActiveTrue(Integer partnerId);
}
