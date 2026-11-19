package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.FlexibleAddonSubscription;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FlexibleAddonSubscriptionRepository
        extends JpaRepository<FlexibleAddonSubscription, Integer> {

    Optional<FlexibleAddonSubscription> findByRootPartnerIdAndAddonCode(
            Integer rootPartnerId, FlexibleAddonCode addonCode);

    List<FlexibleAddonSubscription> findByRootPartnerId(Integer rootPartnerId);

    List<FlexibleAddonSubscription> findByAddonCodeAndStatusIn(
            FlexibleAddonCode addonCode, java.util.Collection<FlexibleAddonSubscription.Status> statuses);
}
