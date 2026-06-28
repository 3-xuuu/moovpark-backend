package com.moovpark.moovparkbackend.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.Components;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.util.List;

/**
 * SwaggerConfig — Springdoc OpenAPI 3.0 configuration.
 *
 * Tương đương C# AddSwaggerGen() trong Program.cs.
 * WHY Bearer JWT scheme: bảo mật tất cả endpoint theo JWT — consistent với SecurityConfig.
 */
@Configuration
public class SwaggerConfig {

    private static final String SECURITY_SCHEME_NAME = "Bearer Authentication";

    @Bean
    public OpenAPI moovParkOpenAPI() {
        return new OpenAPI()
                .servers(List.of(
                        new Server().url("https://api.moovpark.com").description("Production API Server"),
                        new Server().url("http://localhost:8080").description("Local Development API Server")
                ))
                .info(new Info()
                        .title("MoovPark API")
                        .version("1.0.0")
                        .description("MoovPark Backend API — migrated from .NET 8 to Java 21 Spring Boot 3.x")
                        .contact(new Contact()
                                .name("MoovPark Team")
                                .email("support@moovpark.com"))
                        .license(new License().name("Private")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME_NAME,
                                new SecurityScheme()
                                        .name(SECURITY_SCHEME_NAME)
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")));
    }
}
