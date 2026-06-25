package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MeetingBooking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MeetingBookingRepository extends JpaRepository<MeetingBooking, Integer> {

    /** Admin list — mới nhất trước. */
    List<MeetingBooking> findAllByOrderByCreatedAtDesc();

    /** Investor xem booking của mình (portal). */
    List<MeetingBooking> findByEmailOrderByCreatedAtDesc(String email);
}
