package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TranslationReviewVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TranslationReviewVersionRepository extends JpaRepository<TranslationReviewVersion, Long> {
    List<TranslationReviewVersion> findByReviewIdOrderByCreatedAtDesc(Integer reviewId);
}
