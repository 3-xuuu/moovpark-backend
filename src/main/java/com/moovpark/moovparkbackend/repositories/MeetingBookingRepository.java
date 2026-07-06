package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MeetingBooking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MeetingBookingRepository extends JpaRepository<MeetingBooking, Integer> {

    /** Admin list — mới nhất trước. */
    List<MeetingBooking> findAllByOrderByCreatedAtDesc();

    /** Investor xem booking của mình (portal). */
    List<MeetingBooking> findByEmailOrderByCreatedAtDesc(String email);

    /** Guest join bằng code — validate phòng có thật trước khi mint token. */
    Optional<MeetingBooking> findByHybeliveCode(String hybeliveCode);
}
