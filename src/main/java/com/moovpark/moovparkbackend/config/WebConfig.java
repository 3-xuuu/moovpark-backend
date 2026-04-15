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
        // Map request bắt đầu bằng /wwwroot/ vào thư mục vật lý wwwroot/
        registry.addResourceHandler("/wwwroot/**")
                .addResourceLocations("file:./wwwroot/");
    }
}
