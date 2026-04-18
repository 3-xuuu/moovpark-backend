/*
 * @(#) $(NAME).java    1.0     4/15/2026
 *
 * Copyright (c) 2026 IUH. All rights reserved.
 */

package com.moovpark.moovparkbackend.config;

/*
 * @description
 * @author: Tran Tan Dat
 * @version: 1.0
 * @created: 15-April-2026 3:00 PM
 */

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Legacy/Direct support for wwwroot prefix
        registry.addResourceHandler("/wwwroot/**")
                .addResourceLocations("file:./wwwroot/");

        // Direct mapping for common assets folders (to support shorter URLs in DB)
        registry.addResourceHandler("/partner/**")
                .addResourceLocations("file:./wwwroot/partner/");
        registry.addResourceHandler("/banners/**")
                .addResourceLocations("file:./wwwroot/banners/");
        registry.addResourceHandler("/course/**")
                .addResourceLocations("file:./wwwroot/course/");
        registry.addResourceHandler("/certificates/**")
                .addResourceLocations("file:./wwwroot/certificates/");
        registry.addResourceHandler("/lesson/**")
                .addResourceLocations("file:./wwwroot/lesson/");
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:./wwwroot/uploads/");
    }
}
