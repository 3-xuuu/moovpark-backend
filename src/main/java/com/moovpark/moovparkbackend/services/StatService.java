package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Stat;
import java.util.List;

public interface StatService {
    List<Stat> getPublicStats(Integer partnerId, String lang);
    List<Stat> getAdminStats(Integer partnerId);
    Stat createStat(Stat stat);
    Stat updateStat(Integer id, Stat stat);
    void deleteStat(Integer id);
}
