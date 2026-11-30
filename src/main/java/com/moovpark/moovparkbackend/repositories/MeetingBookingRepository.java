package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MeetingBooking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MeetingBookingRepository extends JpaRepository<MeetingBooking, Integer> {

    /** Lịch hẹn của một hồ sơ đầu tư — gần nhất trước (sales xem trên trang chi tiết hồ sơ). */
    List<MeetingBooking> findByInvestmentIdOrderByScheduledAtDesc(Integer investmentId);

    /** Admin list — mới nhất trước. */
    List<MeetingBooking> findAllByOrderByCreatedAtDesc();

    /** Investor xem booking của mình (portal). */
    // Email da MA HOA (random IV) -> khong so sanh thang cot duoc. Giu NGUYEN ten
    // method cu (default method tu hash) de call site khong doi; dual-path
    // "hash = :h OR cot = :plain" cho row cu chua backfill (xem UserRepository).
    @org.springframework.data.jpa.repository.Query("SELECT m FROM MeetingBooking m WHERE (m.emailHash = :hash OR m.email = :plain) ORDER BY m.createdAt DESC")
    List<MeetingBooking> findByEmailHashOrPlainOrderByCreatedAtDesc(@org.springframework.data.repository.query.Param("hash") String hash, @org.springframework.data.repository.query.Param("plain") String plain);

    default List<MeetingBooking> findByEmailOrderByCreatedAtDesc(String email) {
        if (email == null) return List.of();
        return findByEmailHashOrPlainOrderByCreatedAtDesc(com.moovpark.moovparkbackend.utils.IdentityBlindIndex.hashOf(email), email);
    }

    /** Guest join bằng code — validate phòng có thật trước khi mint token. */
    Optional<MeetingBooking> findByHybeliveCode(String hybeliveCode);
}
