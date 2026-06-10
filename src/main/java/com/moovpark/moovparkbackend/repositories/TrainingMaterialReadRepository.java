package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TrainingMaterialRead;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrainingMaterialReadRepository extends JpaRepository<TrainingMaterialRead, Integer> {

    /** Tất cả file mà 1 partner đã tick "đã đọc" — dùng đối chiếu với tập file bắt buộc. */
    List<TrainingMaterialRead> findByPartnerId(Integer partnerId);

    boolean existsByPartnerIdAndAttachmentId(Integer partnerId, Integer attachmentId);

    void deleteByPartnerIdAndAttachmentId(Integer partnerId, Integer attachmentId);
}
