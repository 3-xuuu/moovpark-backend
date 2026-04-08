package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Attachment;
import com.moovpark.moovparkbackend.models.enums.AttachableType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AttachmentRepository extends JpaRepository<Attachment, Integer> {

    List<Attachment> findByAttachableTypeAndAttachableId(AttachableType attachableType, Integer attachableId);

    void deleteByAttachableTypeAndAttachableId(AttachableType attachableType, Integer attachableId);
}
