package com.moovpark.moovparkbackend.services.portal.catalog;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Development counterpart of {@link GcsCatalogFileStore}. The directory is deliberately not the one
 * {@code LocalDiskFileServiceImpl} serves over HTTP.
 */
@Component
@ConditionalOnProperty(name = "app.file-service.mode", havingValue = "local")
public class LocalDiskCatalogFileStore implements CatalogFileStore {

    private final Path root;

    public LocalDiskCatalogFileStore(@Value("${app.file-service.catalog-dir:build/private-catalogs}") String dir) {
        this.root = Path.of(dir).toAbsolutePath().normalize();
    }

    @Override
    public List<StoredCatalog> list() {
        if (!Files.isDirectory(root)) return List.of();
        try (Stream<Path> files = Files.list(root)) {
            return files.filter(path -> path.getFileName().toString().endsWith(".pdf"))
                    .map(this::describe)
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public Optional<CatalogContent> open(String key) {
        Path file = pdf(key);
        if (!Files.isRegularFile(file)) return Optional.empty();
        try {
            return Optional.of(new CatalogContent(new FileSystemResource(file), Files.size(file)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void save(String key, String originalName, byte[] pdf) {
        try {
            Files.createDirectories(root);
            Files.write(pdf(key), pdf);
            Files.writeString(root.resolve(key + ".name"), originalName == null ? "" : originalName);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(pdf(key));
            Files.deleteIfExists(root.resolve(key + ".name"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private StoredCatalog describe(Path file) {
        String key = file.getFileName().toString().replaceFirst("\\.pdf$", "");
        try {
            Path name = root.resolve(key + ".name");
            return new StoredCatalog(key, Files.exists(name) ? Files.readString(name) : null,
                    Files.size(file), Files.getLastModifiedTime(file).toInstant());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path pdf(String key) {
        Path file = root.resolve(key + ".pdf").normalize();
        if (!root.equals(file.getParent())) throw new IllegalArgumentException("Invalid catalogue key");
        return file;
    }
}
