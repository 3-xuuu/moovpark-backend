package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.AboutPage;

public interface AboutPageService {

    /** Lấy trang About của partner (tạo rỗng nếu chưa có). Source map — cho admin sửa. */
    AboutPage getAdminPage(Integer partnerId);

    /** Trang About đã localize theo lang. Null nếu chưa bật. */
    AboutPage getPublicPage(Integer partnerId, String lang);

    /** Cập nhật trang About (diff block → dịch lại field đổi). Gate: chỉ tenant được quản trang. */
    AboutPage updatePage(Integer partnerId, AboutPage incoming);
}
