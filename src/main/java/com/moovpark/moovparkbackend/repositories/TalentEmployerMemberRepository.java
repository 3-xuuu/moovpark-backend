package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentEmployerMember;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TalentEmployerMemberRepository extends JpaRepository<TalentEmployerMember, Integer> {

    Optional<TalentEmployerMember> findByEmailHash(String emailHash);

    /** Email cột mã hoá IV ngẫu nhiên: tra qua blind index (mirror TalentOtpCodeRepository). */
    default Optional<TalentEmployerMember> findByEmail(String email) {
        if (email == null) return Optional.empty();
        return findByEmailHash(IdentityBlindIndex.hashOf(email));
    }
}
