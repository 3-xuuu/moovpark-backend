package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ClassMeetingRsvp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ClassMeetingRsvpRepository extends JpaRepository<ClassMeetingRsvp, Integer> {

    Optional<ClassMeetingRsvp> findByMeetingIdAndUserId(Integer meetingId, Integer userId);

    List<ClassMeetingRsvp> findByMeetingId(Integer meetingId);

    long countByMeetingId(Integer meetingId);

    boolean existsByMeetingIdAndUserId(Integer meetingId, Integer userId);
}
