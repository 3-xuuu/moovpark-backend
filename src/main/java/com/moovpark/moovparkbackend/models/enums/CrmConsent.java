package com.moovpark.moovparkbackend.models.enums;

/** Khớp CHECK constraint của crm_contacts.marketing_consent (V104_11). */
public enum CrmConsent {
    GRANTED,    // Có căn cứ đồng ý nhận thư marketing: đủ điều kiện vào chiến dịch (nếu không bị chặn khác)
    NOT_GIVEN,  // Chưa có căn cứ đồng ý (hỏi thông tin, người lạ viết thư tới...): không vào chiến dịch
    WITHDRAWN   // Khách đã rút lại đồng ý hoặc huỷ đăng ký: không vào chiến dịch
}
