package com.moovpark.moovparkbackend.models.enums;

/**
 * Nhà cung cấp trang mạng xã hội một trung tâm kết nối để hứng lead.
 *
 * <p>Facebook và Instagram cùng thuộc Meta, chung một App và một Page Access Token
 * (IG business account gắn vào một FB Page), nên một lượt kết nối OAuth phủ cả hai.
 * Provider ở đây phân biệt lead ĐẾN TỪ bề mặt nào để báo cáo kênh cho đúng.</p>
 */
public enum SocialProvider {
    FACEBOOK,
    INSTAGRAM
}
