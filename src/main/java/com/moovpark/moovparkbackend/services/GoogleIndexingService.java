package com.moovpark.moovparkbackend.services;

public interface GoogleIndexingService {

    /**
     * Fire-and-forget — báo Google index/crawl lại ngay 1 URL JobPosting.
     * No-op (chỉ log) nếu chưa cấu hình credentials — xem GoogleIndexingServiceImpl.
     */
    void notifyUrlUpdated(String url);

    /**
     * Fire-and-forget — báo Google gỡ 1 URL JobPosting đã đóng/bị từ chối (URL_DELETED), tránh kết quả "tin hết hạn" lâu trong Search.
     * No-op khi chưa cấu hình credentials.
     */
    void notifyUrlDeleted(String url);
}
