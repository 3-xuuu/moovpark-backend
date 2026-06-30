package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.FranchisePage;

public interface FranchisePageService {

    /** Admin: lấy trang của partner (lazy-create nếu chưa có). */
    FranchisePage getAdminPage(Integer partnerId);

    /** Public: trang đã bật, localized. Null nếu chưa bật. */
    FranchisePage getPublicPage(Integer partnerId, String lang);

    FranchisePage updatePage(Integer partnerId, FranchisePage incoming);
}
