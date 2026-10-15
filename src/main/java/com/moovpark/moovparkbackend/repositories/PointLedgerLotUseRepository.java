package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointLedgerLotUse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Collection;

@Repository
public interface PointLedgerLotUseRepository extends JpaRepository<PointLedgerLotUse, Integer> {

    List<PointLedgerLotUse> findByLedgerIdOrderByIdAsc(Integer ledgerId);

    List<PointLedgerLotUse> findByLedgerIdIn(Collection<Integer> ledgerIds);
}
