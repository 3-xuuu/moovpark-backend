package com.moovpark.moovparkbackend.services.talent;

/** Admin vừa từ chối một tin tuyển (chỉ mang id, listener đọc lại lý do sau commit). */
public record JobPostRejectedEvent(Integer jobPostId) {}
