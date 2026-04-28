package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.SafetyPillar;
import java.util.List;

public interface SafetyPillarService {
    List<SafetyPillar> getPublicPillars(Integer partnerId, String lang);
    List<SafetyPillar> getAdminPillars(Integer partnerId);
    SafetyPillar createPillar(SafetyPillar pillar);
    SafetyPillar updatePillar(Integer id, SafetyPillar pillar);
    void deletePillar(Integer id);
}
