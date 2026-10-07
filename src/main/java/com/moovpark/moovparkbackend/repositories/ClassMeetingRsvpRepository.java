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

    /** Số RSVP theo lịch họp — bản batch của {@link #countByMeetingId}. */
    @org.springframework.data.jpa.repository.Query(
            "SELECT r.meetingId, COUNT(r) FROM ClassMeetingRsvp r WHERE r.meetingId IN :meetingIds GROUP BY r.meetingId")
    List<Object[]> countGroupedByMeetingIdIn(
            @org.springframework.data.repository.query.Param("meetingIds") java.util.Collection<Integer> meetingIds);

    /** Lịch họp mà {@code userId} đã RSVP — bản batch của {@link #existsByMeetingIdAndUserId}. */
    @org.springframework.data.jpa.repository.Query(
            "SELECT r.meetingId FROM ClassMeetingRsvp r WHERE r.userId = :userId AND r.meetingId IN :meetingIds")
    List<Integer> findMeetingIdsByUserIdAndMeetingIdIn(
            @org.springframework.data.repository.query.Param("userId") Integer userId,
            @org.springframework.data.repository.query.Param("meetingIds") java.util.Collection<Integer> meetingIds);
}
