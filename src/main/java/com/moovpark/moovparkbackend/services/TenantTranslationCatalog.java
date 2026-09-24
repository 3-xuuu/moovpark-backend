package com.moovpark.moovparkbackend.services;

import java.util.List;

/** Source-of-truth catalog for every translatable field owned by a tenant. */
public interface TenantTranslationCatalog {
    List<TranslatableContentSavedEvent> scan(Integer partnerId);
}
