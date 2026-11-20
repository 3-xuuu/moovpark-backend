package com.moovpark.moovparkbackend.models.enums;

/** Vòng đời một dòng talent_roster (V182). INVITED và CONSENTED là trạng thái đang sống; còn lại là kết thúc. */
public enum TalentRosterStatus {
    INVITED,
    CONSENTED,
    WITHDRAWN,
    DECLINED,
    REVOKED;

    public boolean isLive() {
        return this == INVITED || this == CONSENTED;
    }
}
