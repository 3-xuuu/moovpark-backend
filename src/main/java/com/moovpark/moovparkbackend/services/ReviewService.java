package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.ReviewResponses.*;
import com.moovpark.moovparkbackend.models.enums.ReviewTargetType;

/**
 * ReviewService — phu huynh danh gia (sao 1-5 + nhan xet) SESSION/CLASS/TEACHER.
 */
public interface ReviewService {

    /**
     * Upsert review cua 1 con cho 1 target. Guard: con thuoc parent + con co
     * hoc target (enrollment). rating phai 1..5.
     */
    ReviewItem submit(Integer parentId, Integer studentId, ReviewTargetType targetType,
                      Integer targetId, int rating, String comment, Integer partnerId);

    /** Review hien tai cua con cho 1 target (seed form sua) — null neu chua co. */
    MyReview getMine(Integer parentId, Integer studentId, ReviewTargetType targetType, Integer targetId);

    /** Summary + list review cua 1 target (teacher/admin xem). */
    ReviewList forTarget(ReviewTargetType targetType, Integer targetId);

    /** Tong hop review lien quan 1 GV: chinh GV + cac lop + cac buoi GV day. */
    ReviewList forTeacher(Integer teacherId);

    /** Toan bo review cua 1 root tenant (admin dashboard). */
    ReviewList forPartner(Integer partnerId);
}
