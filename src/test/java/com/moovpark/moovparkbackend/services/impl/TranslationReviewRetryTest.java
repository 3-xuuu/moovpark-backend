package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.TranslationReview;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TranslationReviewRepository;
import com.moovpark.moovparkbackend.repositories.TranslationReviewVersionRepository;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.TranslationJobService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/** "Dịch lại" một hàng không còn bắn lại event (listener không dịch nữa) mà chạy job cho đúng field đó. */
class TranslationReviewRetryTest {

    private TranslationReviewRepository reviews;
    private TranslationJobService jobs;
    private TranslationReviewServiceImpl service;

    @BeforeEach
    void setUp() {
        reviews = mock(TranslationReviewRepository.class);
        jobs = mock(TranslationJobService.class);
        service = new TranslationReviewServiceImpl(reviews, mock(TranslationReviewVersionRepository.class),
                mock(TranslationListener.class), jobs, mock(NotificationService.class), mock(PartnerRepository.class));
    }

    private void row(Integer partnerId) {
        TranslationReview row = TranslationReview.builder().entityType("faq").entityId(5).fieldName("question")
                .partnerId(partnerId).status(TranslationStatus.FAILED).build();
        when(reviews.findById(1)).thenReturn(Optional.of(row));
    }

    @Test
    void tenantCallerUsesItsOwnNodeAsTheJobScope() {
        // Root bấm dịch lại hàng của chi nhánh con (partnerId 9): khóa phải là root để không chạy song song với job cả site.
        row(9);
        service.retry(1, 7, 42);
        verify(jobs).startForField(7, "faq", 5, "question", 42);
    }

    @Test
    void systemAdminUsesTheRowsOwnPartner() {
        row(9);
        service.retry(1, null, 42);
        verify(jobs).startForField(9, "faq", 5, "question", 42);
    }

    @Test
    void systemContentWithoutPartnerStaysSystemScope() {
        row(null);
        service.retry(1, null, 42);
        verify(jobs).startForField(null, "faq", 5, "question", 42);
    }

    @Test
    void unknownRowIs404() {
        when(reviews.findById(1)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.retry(1, 7, 42)).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(jobs);
    }
}
