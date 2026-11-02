package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmSavedView;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CrmSavedViewRepository extends JpaRepository<CrmSavedView, Integer> {

    List<CrmSavedView> findByUserIdOrderByNameAsc(Integer userId);

    /** Của tôi và của đồng nghiệp đã chia sẻ, theo tên. */
    List<CrmSavedView> findByUserIdOrSharedTrueOrderByNameAsc(Integer userId);

    long countByUserId(Integer userId);

    Optional<CrmSavedView> findByIdAndUserId(Integer id, Integer userId);
}
