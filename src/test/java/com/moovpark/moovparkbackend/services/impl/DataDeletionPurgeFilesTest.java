package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.FileService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** TC-I-14: deleting a student must remove exported report PDFs and pickup photos, not only DB references. */
class DataDeletionPurgeFilesTest {

    @Test
    void purgeDeletesReportPdfsAndPickupPhotos() {
        EntityManager em = mock(EntityManager.class);
        FileService files = mock(FileService.class);
        Query q = mock(Query.class);
        when(em.createNativeQuery(anyString())).thenReturn(q);
        when(q.setParameter(anyString(), any())).thenReturn(q);
        when(q.executeUpdate()).thenReturn(0);
        when(q.getResultList()).thenAnswer(i -> List.of("f1"));

        DataDeletionRequestServiceImpl svc = mock(DataDeletionRequestServiceImpl.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(svc, "entityManager", em);
        ReflectionTestUtils.setField(svc, "fileService", files);

        svc.purgeLearningRecords(5);

        verify(files, times(3)).deleteFile("f1");
        verify(em).createNativeQuery(contains("FROM reports WHERE student_id"));
        verify(em).createNativeQuery(contains("UPDATE reports SET file_url = NULL"));
        verify(em).createNativeQuery(contains("SELECT photo_url FROM student_pickup_persons"));
    }
}
