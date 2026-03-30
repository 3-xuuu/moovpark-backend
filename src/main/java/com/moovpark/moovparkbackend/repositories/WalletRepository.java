package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Wallet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface WalletRepository extends JpaRepository<Wallet, Integer> {

    // LINQ: Wallets.FirstOrDefault(w => w.PartnerId == partnerId)
    Optional<Wallet> findByPartnerId(Integer partnerId);

    // LINQ: Wallets.FirstOrDefault(w => w.TeacherId == teacherId)
    Optional<Wallet> findByTeacherId(Integer teacherId);

    // LINQ: Wallets.FirstOrDefault(w => w.ParentId == parentId)
    Optional<Wallet> findByParentId(Integer parentId);

    // LINQ: Wallets.FirstOrDefault(w => w.StudentId == studentId)
    Optional<Wallet> findByStudentId(Integer studentId);
}
