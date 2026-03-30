package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Banner;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BannerRepository extends JpaRepository<Banner, Integer> {

    List<Banner> findByPartnerId(Integer partnerId);

    List<Banner> findByPartnerIdAndIsActiveTrue(Integer partnerId);
}
