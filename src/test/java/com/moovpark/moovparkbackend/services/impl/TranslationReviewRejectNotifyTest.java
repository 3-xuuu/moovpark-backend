package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TranslationReview;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TranslationReviewRepository;
import com.moovpark.moovparkbackend.repositories.TranslationReviewVersionRepository;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.StaffNotice;
import com.moovpark.moovparkbackend.services.TenantTranslationCatalog;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** TC-F-10: rejecting a translation tells the submitter and the tenant owner. */
class TranslationReviewRejectNotifyTest {

    private static final int ROOT_ID = 7;
    private static final int OWNER_USER = 100;
    private static final int SUBMITTER = 200;

    private TranslationReviewRepository reviews;
    private NotificationService notifications;
    private PartnerRepository partners;
    private TranslationReviewServiceImpl service;

    @BeforeEach
    void setUp() {
        reviews = mock(TranslationReviewRepository.class);
        notifications = mock(NotificationService.class);
        partners = mock(PartnerRepository.class);
        service = new TranslationReviewServiceImpl(reviews, mock(TranslationReviewVersionRepository.class),
                mock(TranslationListener.class), mock(ApplicationEventPublisher.class),
                mock(TenantTranslationCatalog.class), notifications, partners);
        when(reviews.save(any(TranslationReview.class))).thenAnswer(i -> i.getArgument(0));
    }

    private TranslationReview review(Integer submittedBy, Integer partnerId) {
        TranslationReview row = TranslationReview.builder().entityType("faq").entityId(5).fieldName("question")
                .partnerId(partnerId).status(TranslationStatus.NEEDS_REVIEW).build();
        row.setSubmittedByUserId(submittedBy);
        when(reviews.findById(1)).thenReturn(Optional.of(row));
        return row;
    }

    private void rootOwnedBy(int userId) {
        Partner root = mock(Partner.class);
        when(root.getId()).thenReturn(ROOT_ID);
        when(root.getUserId()).thenReturn(userId);
        when(root.resolveTenantRootId()).thenReturn(ROOT_ID);
        when(partners.findById(ROOT_ID)).thenReturn(Optional.of(root));
    }

    @Test
    void rejectNotifiesSubmitterAndOwner_withReason() {
        rootOwnedBy(OWNER_USER);
        review(SUBMITTER, ROOT_ID);

        service.reject(1, "  Wrong tone  ", 999);

        verify(notifications).notifyStaffUser(eq(ROOT_ID), eq(SUBMITTER), eq(StaffNotice.TRANSLATION_REJECTED),
                contains("Wrong tone"), anyString());
        verify(notifications).notifyStaffUser(eq(ROOT_ID), eq(OWNER_USER), eq(StaffNotice.TRANSLATION_REJECTED),
                contains("Wrong tone"), anyString());
    }

    @Test
    void legacyRowWithoutSubmitter_notifiesOwnerOnly() {
        rootOwnedBy(OWNER_USER);
        review(null, ROOT_ID);

        service.reject(1, "Nope", 999);

        verify(notifications).notifyStaffUser(eq(ROOT_ID), eq(OWNER_USER), eq(StaffNotice.TRANSLATION_REJECTED),
                anyString(), anyString());
        verify(notifications, never()).notifyStaffUser(any(), eq(SUBMITTER), any(), anyString(), anyString());
    }

    @Test
    void ownerWhoSubmittedIsNotifiedOnce() {
        rootOwnedBy(OWNER_USER);
        review(OWNER_USER, ROOT_ID);

        service.reject(1, "Nope", 999);

        verify(notifications, org.mockito.Mockito.times(1)).notifyStaffUser(any(), eq(OWNER_USER),
                eq(StaffNotice.TRANSLATION_REJECTED), anyString(), anyString());
    }

    @Test
    void notificationFailureDoesNotUndoTheRejection() {
        rootOwnedBy(OWNER_USER);
        TranslationReview row = review(SUBMITTER, ROOT_ID);
        org.mockito.Mockito.doThrow(new IllegalStateException("push down")).when(notifications)
                .notifyStaffUser(any(), any(), any(), anyString(), anyString());

        service.reject(1, "Nope", 999);

        assertThat(row.getStatus()).isEqualTo(TranslationStatus.REJECTED);
    }

    @Test
    void eventOutsideARequestHasNoSubmitter() {
        // No SecurityContext on this thread: job/system saves must give null, not throw.
        var event = new TranslatableContentSavedEvent("faq", 5, "question", "Hi", "en", ROOT_ID);
        assertThat(event.submittedByUserId()).isNull();
    }
}
