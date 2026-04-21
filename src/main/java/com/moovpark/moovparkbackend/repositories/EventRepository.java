package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EventRepository extends JpaRepository<Event, Integer> {
    List<Event> findByPartnerIdAndIsActiveTrueOrderByStartDateDesc(Integer partnerId);
    List<Event> findByPartnerIdOrderByCreatedAtDesc(Integer partnerId);
}
