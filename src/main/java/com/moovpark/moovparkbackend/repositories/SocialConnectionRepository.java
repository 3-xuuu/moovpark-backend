package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.SocialConnection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SocialConnectionRepository extends JpaRepository<SocialConnection, Integer> {

    /** Định tuyến webhook: từ page_id trong payload Meta ra kết nối (và trung tâm). */
    Optional<SocialConnection> findByPageId(String pageId);

    /** Các Page một node đã gắn — hiển thị ở màn kết nối của trung tâm/chi nhánh. */
    List<SocialConnection> findByPartnerId(Integer partnerId);

    /** Các Page của cả cây (root + chi nhánh) — chủ trung tâm xem toàn bộ. */
    List<SocialConnection> findByPartnerIdIn(List<Integer> partnerIds);

    boolean existsByPageId(String pageId);
}
