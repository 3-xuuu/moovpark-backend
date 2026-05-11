package com.moovpark.moovparkbackend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * WebConfig — Cấu hình phục vụ file tĩnh từ thư mục upload.
 * WHY: Mặc định Spring Boot chỉ phục vụ file trong /static hoặc /public. 
 *      Các file upload vào wwwroot/investor/... cần được map thủ công để có thể truy cập qua URL.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${app.upload.base-dir:wwwroot}")
    private String baseDir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        exposeDirectory("investor", registry);
        exposeDirectory("bank", registry);
        exposeDirectory("premises", registry);
        exposeDirectory("documents", registry);
    }

    private void exposeDirectory(String dirName, ResourceHandlerRegistry registry) {
        Path uploadDir = Paths.get(baseDir, dirName);
        String uploadPath = uploadDir.toFile().getAbsolutePath();

        if (dirName.startsWith("../")) dirName = dirName.replace("../", "");

        registry.addResourceHandler("/" + dirName + "/**")
                .addResourceLocations("file:/" + uploadPath + "/");
    }
}
