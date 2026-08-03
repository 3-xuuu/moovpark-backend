package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.JobInterview;
import com.moovpark.moovparkbackend.models.enums.InterviewStatus;

import java.time.LocalDateTime;
import java.util.List;

public interface JobInterviewService {

    /** Center hẹn 1 buổi phỏng vấn cho hồ sơ — gửi mail mời ứng viên. */
    JobInterview schedule(Integer jobPostId, Integer applicationId, Integer partnerId,
                          LocalDateTime scheduledAt, Integer durationMinutes, String note);

    List<JobInterview> listForApplication(Integer jobPostId, Integer applicationId, Integer partnerId);

    /** Mọi buổi phỏng vấn của các hồ sơ thuộc 1 tin — đổ vào kanban 1 lần, tránh N+1. */
    List<JobInterview> listForJobPost(Integer jobPostId, Integer partnerId);

    /**
     * Người phỏng vấn đã tạo phòng HybeLive (SignalR CreateSession trả code) →
     * ghi code, chuyển LIVE, mail "phòng đã mở" cho ứng viên.
     */
    JobInterview markLive(Integer interviewId, Integer partnerId, String code, String deepLink);

    JobInterview updateStatus(Integer interviewId, Integer partnerId, InterviewStatus status);

    /** Guard sở hữu, KHÔNG đổi gì — dùng trước khi cấp host-token. */
    JobInterview findOwned(Integer interviewId, Integer partnerId);

    /** Lịch phỏng vấn của chính ứng viên đang đăng nhập (talent.moovpark.com/me). */
    List<JobInterview> listForTalent(Integer talentProfileId);

    /** Buổi phỏng vấn ứng viên được phép vào — guard theo talentProfileId. */
    JobInterview findOwnedByTalent(Integer interviewId, Integer talentProfileId);
}
