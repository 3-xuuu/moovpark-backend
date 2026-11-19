package com.moovpark.moovparkbackend.services.talent;

/** Phụ huynh vừa gửi yêu cầu tìm gia sư tới một trung tâm (chỉ mang id, listener đọc lại sau commit). */
public record TalentParentRequestSubmittedEvent(Integer requestId) {}
