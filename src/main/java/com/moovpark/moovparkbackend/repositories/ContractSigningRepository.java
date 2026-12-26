package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ContractKind;
import com.moovpark.moovparkbackend.models.ContractSigning;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ContractSigningRepository extends JpaRepository<ContractSigning, Long> {

    Optional<ContractSigning> findFirstByKindAndSubjectIdOrderByIdDesc(ContractKind kind, Long subjectId);

    Optional<ContractSigning> findByEnvelopeId(String envelopeId);

    /** Tính một lần nhập mã ngay trong database để gửi song song không vượt được giới hạn. Trả 0 khi đã hết lượt. */
    @Transactional
    @Modifying
    @Query("update ContractSigning s set s.otpAttempts = s.otpAttempts + 1 where s.id = ?1 and s.otpAttempts < ?2")
    int countOtpAttempt(Long id, int max);

    @Transactional
    @Modifying
    @Query("update ContractSigning s set s.otpAttempts = 0 where s.id = ?1")
    void resetOtpAttempts(Long id);

    List<ContractSigning> findAllByKindOrderByIdAsc(ContractKind kind);

    /** Thoả thuận Master đã chấm dứt mà phong bì vẫn còn chờ ký. */
    @Query("select s from ContractSigning s, MasterFranchise m "
            + "where s.kind = com.moovpark.moovparkbackend.models.ContractKind.MASTER_AGREEMENT and m.id = s.subjectId "
            + "and m.status = 'ENDED' and s.completedAt is null and s.status not in ('completed', 'declined', 'voided')")
    List<ContractSigning> findOpenOfEndedMasters();

    /** Đã ký xong mà chưa tải được bản PDF về. */
    @Query("select s from ContractSigning s where s.completedAt is not null "
            + "and not exists (select 1 from SignedDocument d where d.envelopeId = s.envelopeId)")
    List<ContractSigning> findCompletedWithoutCopy();
}
