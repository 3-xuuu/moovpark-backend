package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.GalleryImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GalleryImageRepository extends JpaRepository<GalleryImage, Integer> {
    List<GalleryImage> findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(Integer partnerId, Boolean isActive);
    List<GalleryImage> findByPartnerIdOrderByDisplayOrderAsc(Integer partnerId);
}
