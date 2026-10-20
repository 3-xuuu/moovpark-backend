package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CenterHoliday;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface CenterHolidayRepository extends JpaRepository<CenterHoliday, Integer> {

    List<CenterHoliday> findByRootTenantIdAndHolidayDateBetweenOrderByHolidayDate(
            Integer rootTenantId, LocalDate from, LocalDate to);

    Optional<CenterHoliday> findByRootTenantIdAndHolidayDate(Integer rootTenantId, LocalDate date);

    Optional<CenterHoliday> findByIdAndRootTenantId(Integer id, Integer rootTenantId);
}
