package com.moovpark.moovparkbackend.models.enums;

public enum CrmTemplateKind {
    ONE_TO_ONE, // Thư gửi riêng một khách, From sales@moovpark.com
    CAMPAIGN    // Thư hàng loạt, From news.moovpark.com, bắt buộc có link huỷ đăng ký
}
