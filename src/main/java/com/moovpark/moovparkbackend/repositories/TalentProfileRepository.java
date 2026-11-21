package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TalentProfileRepository extends JpaRepository<TalentProfile, Integer>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<TalentProfile> {

    java.util.Optional<TalentProfile> findByPublicSlug(String publicSlug);

    // Email da MA HOA (random IV) -> khong so sanh thang cot duoc. Giu NGUYEN ten
    // method cu (default method tu hash) de call site khong doi; dual-path
    // "hash = :h OR cot = :plain" cho row cu chua backfill (xem UserRepository).
    @org.springframework.data.jpa.repository.Query("SELECT t FROM TalentProfile t WHERE (t.emailHash = :hash OR t.email = :plain)")
    Optional<TalentProfile> findByEmailHashOrPlain(@org.springframework.data.repository.query.Param("hash") String hash, @org.springframework.data.repository.query.Param("plain") String plain);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT t FROM TalentProfile t WHERE (t.emailHash = :hash OR t.email = :plain)")
    Optional<TalentProfile> findForUpdate(String hash, String plain);

    default Optional<TalentProfile> findByEmailForUpdate(String email) {
        return findForUpdate(com.moovpark.moovparkbackend.utils.IdentityBlindIndex.hashOf(email), email);
    }

    default Optional<TalentProfile> findByEmail(String email) {
        if (email == null) return Optional.empty();
        return findByEmailHashOrPlain(com.moovpark.moovparkbackend.utils.IdentityBlindIndex.hashOf(email), email);
    }
}
