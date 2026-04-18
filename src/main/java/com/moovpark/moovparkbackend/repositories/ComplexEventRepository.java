package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ComplexEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ComplexEventRepository extends JpaRepository<ComplexEvent, Integer> {

    /** Admin view — tất cả event (kể cả unpublished). */
    List<ComplexEvent> findByPartnerIdOrderByDisplayOrderAsc(Integer partnerId);

    /**
     * Public view — chỉ published.
     * WHY không filter thời gian ở BE?
     * -> Để FE tự phân loại "upcoming / ongoing / past" tuỳ context hiển thị.
     *    Một số trang muốn khoe cả event đã diễn ra (gallery-style),
     *    một số chỉ muốn upcoming. Đẩy logic về FE giữ BE đơn giản.
     */
    List<ComplexEvent> findByPartnerIdAndIsPublishedTrueOrderByDisplayOrderAsc(Integer partnerId);
}
