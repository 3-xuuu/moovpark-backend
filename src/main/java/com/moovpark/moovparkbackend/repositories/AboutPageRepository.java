package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AboutPage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AboutPageRepository extends JpaRepository<AboutPage, Integer> {
    Optional<AboutPage> findByPartnerId(Integer partnerId);
}
