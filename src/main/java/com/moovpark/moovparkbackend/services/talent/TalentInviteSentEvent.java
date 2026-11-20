package com.moovpark.moovparkbackend.services.talent;

/** Một tổ chức vừa mời gia sư ứng tuyển (chỉ mang id, listener đọc lại sau commit). */
public record TalentInviteSentEvent(Integer inviteId) {}
