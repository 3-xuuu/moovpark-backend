package com.moovpark.moovparkbackend.config;

import com.moovpark.moovparkbackend.security.JwtAccessDeniedHandler;
import com.moovpark.moovparkbackend.security.JwtAuthEntryPoint;
import com.moovpark.moovparkbackend.security.JwtAuthenticationFilter;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true) // cho phép @PreAuthorize
@RequiredArgsConstructor
public class SecurityConfig {

        private final JwtAuthenticationFilter jwtAuthFilter;
        private final JwtAuthEntryPoint jwtAuthEntryPoint;
        private final JwtAccessDeniedHandler jwtAccessDeniedHandler;
        private final AuthenticationProvider authenticationProvider;

        // ──────────────────── Public Routes ────────────────────

        private static final String[] PUBLIC_POST_ROUTES = {
                        "/api/auth/token", // Login — issue token
                        "/api/auth/token/refresh", // Refresh access token
                        "/api/auth/token/revoke", // Logout
                        "/api/partners/register", // Self-registration
                        "/api/partners/create-account", // Admin create account
                        "/api/subscription/webhook/stripe", // Stripe webhook (verified by signature)
                        "/api/subscription/callback/vnpay", // VNPay redirect callback (verified by signature)
                        "/api/subscription/callback/stripe", // Stripe fallback (verified via Stripe API)
        };

        private static final String[] PUBLIC_GET_ROUTES = {
                        "/wwwroot/**", // Static assets (images, banners, etc.)
                        "/partner/**",
                        "/banners/**",
                        "/course/**",
                        "/lesson/**",
                        "/certificates/**",
                        "/uploads/**",
                        "/api/kidsmoov/partners", // Public partner list (app)
                        "/api/public/tenants/**", // Public tenant landing pages (by slug)
                        "/api/subscription/ipn/vnpay", // VNPay IPN for subscription (server-to-server, signature-verified)
                        "/v3/api-docs/**", // OpenAPI JSON
                        "/swagger-ui/**", // Swagger UI static
                        "swagger-ui.html/",
                        "/actuator/health", // Health check
        };

        // ──────────────────── Security Filter Chain ────────────────────

        @Bean
        public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
                http
                                // 1. Disable CSRF — không cần vì stateless JWT
                                .csrf(AbstractHttpConfigurer::disable)

                                // 2. CORS configuration
                                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                                // 3. Exception handling — custom JSON responses
                                .exceptionHandling(ex -> ex
                                                .authenticationEntryPoint(jwtAuthEntryPoint) // 401
                                                .accessDeniedHandler(jwtAccessDeniedHandler) // 403
                                )

                                // 4. Stateless session — no HttpSession
                                .sessionManagement(session -> session
                                                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                                // 5. Authorization rules
                                .authorizeHttpRequests(auth -> auth
                                                // Public POST endpoints
                                                .requestMatchers(HttpMethod.POST, PUBLIC_POST_ROUTES).permitAll()
                                                // Public GET endpoints
                                                .requestMatchers(HttpMethod.GET, PUBLIC_GET_ROUTES).permitAll()
                                                // Legacy auth endpoints (old login endpoints)
                                                .requestMatchers("/api/auth/app/login",
                                                                "/api/auth/web/login",
                                                                "/api/auth/reset-password",
                                                                "/api/auth/web/reset-password")
                                                .permitAll()
                                                // Actuator — health only
                                                .requestMatchers("/actuator/health").permitAll()
                                                // Everything else requires authentication
                                                .anyRequest().authenticated())

                                // 6. Authentication provider
                                .authenticationProvider(authenticationProvider)

                                // 7. JWT filter BEFORE UsernamePasswordAuthenticationFilter
                                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

                return http.build();
        }

        // ──────────────────── CORS ────────────────────

        /**
         * CORS — cho phép frontend (admin.moovpark.com) và mobile app call API.
         *
         * WHY explicit CORS config thay vì @CrossOrigin:
         * GlobalConfig áp dụng cho tất cả routes.
         * 
         * @CrossOrigin chỉ áp dụng từng controller — dễ quên.
         */
        @Bean
        public CorsConfigurationSource corsConfigurationSource() {
                CorsConfiguration config = new CorsConfiguration();

                // Origins được phép — production & development
                config.setAllowedOriginPatterns(List.of(
                                "https://kidsmoov.moovpark.com/**", // app subdomain
                                "https://system.moovpark.com/**", // admin subdomain
                                "https://admin.moovpark.com/**",
                                "https://system.moovpark.com/**",
                                "https://app.moovpark.com",
                                "http://localhost:*", // local development
                                "http://127.0.0.1:*"));

                config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
                config.setAllowedHeaders(List.of(
                                "Authorization",
                                "Content-Type",
                                "Accept",
                                "X-Requested-With",
                                "Origin"));
                config.setExposedHeaders(List.of("Authorization", "X-Total-Count"));
                config.setAllowCredentials(true);
                config.setMaxAge(3600L); // pre-flight cache 1h

                UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
                source.registerCorsConfiguration("/**", config);
                return source;
        }

}
