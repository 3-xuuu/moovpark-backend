package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ComplexSignatureProgram;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ComplexSignatureProgramRepository extends JpaRepository<ComplexSignatureProgram, Integer> {

    /** Dùng cho admin — trả về tất cả (kể cả unpublished) để edit/preview. */
    List<ComplexSignatureProgram> findByPartnerIdOrderByDisplayOrderAsc(Integer partnerId);

    /** Dùng cho public endpoint — chỉ các item đã publish, sort theo displayOrder. */
    List<ComplexSignatureProgram> findByPartnerIdAndIsPublishedTrueOrderByDisplayOrderAsc(Integer partnerId);
}
