package com.moovpark.moovparkbackend.models.enums;

/**
 * Toàn bộ roles trong hệ thống MoovPark.
 * Mapping 1:1 với ASP.NET Identity roles từ legacy.
 */
public enum UserRole {
    ADMIN,
    PARTNER,
    TEACHER,
    PARENT,
    STAFF,
    ACADEMIC,
    SALES,
    RECEPTION
}
