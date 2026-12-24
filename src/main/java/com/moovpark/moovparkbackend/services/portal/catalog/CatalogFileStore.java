package com.moovpark.moovparkbackend.services.portal.catalog;

import org.springframework.core.io.Resource;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Franchise catalogue PDFs uploaded by a system administrator.
 *
 * <p>The files are lead-gated, so they never live in the repository or the container image (both are
 * public) and no URL to them is ever handed out: the backend reads the bytes and serves them only to
 * a caller holding a registration token.
 */
public interface CatalogFileStore {

    /** One uploaded PDF. {@code key} is {@code <catalogue id>-<language>}. */
    record StoredCatalog(String key, String originalName, long size, Instant uploadedAt) {}

    record CatalogContent(Resource resource, long size) {}

    /** The current file of every key that has one. */
    List<StoredCatalog> list();

    Optional<CatalogContent> open(String key);

    /** Replaces whatever the key held. */
    void save(String key, String originalName, byte[] pdf);

    void delete(String key);
}
