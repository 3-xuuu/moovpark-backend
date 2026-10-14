package com.moovpark.moovparkbackend.models.enums;

/** Vòng đời một đề nghị tái tục (docs/VONG_DOI_HOC_VIEN_PLAN.md L5). Chỉ {@link #OFFERED} giữ chỗ của lớp đích. */
public enum RenewalOfferStatus {
    OFFERED, ACCEPTED, DECLINED, EXPIRED, WITHDRAWN
}
