package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointLedgerLotUse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PointLedgerLotUseRepository extends JpaRepository<PointLedgerLotUse, Integer> {

    List<PointLedgerLotUse> findByLedgerIdOrderByIdAsc(Integer ledgerId);
}
