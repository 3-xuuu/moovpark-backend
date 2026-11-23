package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.repositories.TranslationReviewRepository;
import com.moovpark.moovparkbackend.services.impl.TranslationListener;
import com.moovpark.moovparkbackend.services.impl.TranslationReviewServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class TranslationBackfillCatalogTest {
    @Test
    void queuesSourceCatalogEvenWhenNoReviewRowsExist() {
        TranslationReviewRepository reviews = mock(TranslationReviewRepository.class);
        TranslationListener listener = mock(TranslationListener.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        TenantTranslationCatalog catalog = mock(TenantTranslationCatalog.class);
        List<TranslatableContentSavedEvent> fields = List.of(
                new TranslatableContentSavedEvent("academic_program", 10, "name", "Boi", "vi", 7),
                new TranslatableContentSavedEvent("course", 20, "title", "Boi co ban", "vi", 7));
        when(catalog.scan(7)).thenReturn(fields);

        TranslationReviewServiceImpl service = new TranslationReviewServiceImpl(
                reviews, mock(com.moovpark.moovparkbackend.repositories.TranslationReviewVersionRepository.class),
                listener, publisher, catalog, mock(NotificationService.class),
                mock(com.moovpark.moovparkbackend.repositories.PartnerRepository.class));

        assertThat(service.backfillForTenant(7)).isEqualTo(2);
        verify(publisher).publishEvent(fields.get(0));
        verify(publisher).publishEvent(fields.get(1));
        verifyNoInteractions(reviews);
    }
}
