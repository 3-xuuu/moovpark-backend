package com.moovpark.moovparkbackend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;

/** LOCAL QA ONLY: serves files written by LocalDiskFileServiceImpl at /local-files/**. */
@Configuration
@ConditionalOnProperty(name = "app.file-service.mode", havingValue = "local")
public class LocalFilesWebConfig implements WebMvcConfigurer {

    @Value("${app.file-service.local-dir:build/local-files}")
    private String dir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/local-files/**")
                .addResourceLocations(Path.of(dir).toAbsolutePath().normalize().toUri().toString());
    }
}
