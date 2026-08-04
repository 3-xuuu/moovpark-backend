package com.moovpark.moovparkbackend.services;

public interface GoogleIndexingService {

    /**
     * Fire-and-forget — báo Google index/crawl lại ngay 1 URL JobPosting.
     * No-op (chỉ log) nếu chưa cấu hình credentials — xem GoogleIndexingServiceImpl.
     */
    void notifyUrlUpdated(String url);
}
