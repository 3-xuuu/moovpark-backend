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

/**
 * SecurityConfig — cấu hình bảo mật toàn bộ hệ thống.
 *
 * ARCHITECTURE:
 *   Browser/App                  Spring Security Filter Chain
 *   ──────────      ──────────────────────────────────────────────────
 *   Request  ──►  CorsFilter ──► JwtAuthFilter ──► Authorization ──► Controller
 *                                    │
 *                                    ▼
 *                             JwtAuthEntryPoint (401)
 *                             JwtAccessDeniedHandler (403)
 *
 * ROUTE PERMISSIONS:
 *   PUBLIC:
 *     - POST /api/auth/token            (issue token — login)
 *     - POST /api/auth/token/refresh    (refresh token)
 *     - POST /api/auth/token/revoke     (logout hint)
 *     - POST /api/partners/register     (self-registration)
 *     - GET  /api/kidsmoov/partners     (partner list for app)
 *     - Swagger UI + OpenAPI docs
 *
 *   AUTHENTICATED (any valid JWT):
 *     - GET /api/auth/token/info
 *     - All other /api/** routes
 *
 *   ROLE-BASED (via @PreAuthorize — EnableMethodSecurity):
 *     - Admin-only routes use @PreAuthorize("hasRole('Center')")
 *     - Teacher routes use @PreAuthorize("hasAnyRole('Teacher', 'Partner')")
 *
 * WHY STATELESS session:
 *   REST API không dùng HttpSession — mỗi request tự mang token.
 *   Giảm memory leak, scale ngang dễ dàng hơn.
 *
 * WHY @EnableMethodSecurity:
 *   Cho phép dùng @PreAuthorize trên service/controller methods.
 *   Fine-grained permission control tốt hơn URL pattern matching.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)   // cho phép @PreAuthorize
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthFilter;
    private final JwtAuthEntryPoint jwtAuthEntryPoint;
    private final JwtAccessDeniedHandler jwtAccessDeniedHandler;
    private final UserRepository userRepository;

    // ──────────────────── Public Routes ────────────────────

    private static final String[] PUBLIC_POST_ROUTES = {
            "/api/auth/token",              // Login — issue token
            "/api/auth/token/refresh",      // Refresh access token
            "/api/auth/token/revoke",       // Logout
            "/api/partners/register",       // Self-registration
            "/api/partners/create-account", // Admin create account
    };

    private static final String[] PUBLIC_GET_ROUTES = {
            "/api/kidsmoov/partners",       // Public partner list (app)
            "/v3/api-docs/**",              // OpenAPI JSON
            "/swagger-ui/**",               // Swagger UI static
            "/swagger-ui.html",
            "/actuator/health",             // Health check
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
                    .authenticationEntryPoint(jwtAuthEntryPoint)    // 401
                    .accessDeniedHandler(jwtAccessDeniedHandler)    // 403
            )

            // 4. Stateless session — no HttpSession
            .sessionManagement(session ->
                    session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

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
                                     "/api/auth/web/reset-password").permitAll()
                    // Actuator — health only
                    .requestMatchers("/actuator/health").permitAll()
                    // Everything else requires authentication
                    .anyRequest().authenticated()
            )

            // 6. Authentication provider
            .authenticationProvider(authenticationProvider())

            // 7. JWT filter BEFORE UsernamePasswordAuthenticationFilter
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    // ──────────────────── CORS ────────────────────

    /**
     * CORS — cho phép frontend (admin.moovpark.com) và mobile app call API.
     *
     * WHY explicit CORS config thay vì @CrossOrigin:
     *   GlobalConfig áp dụng cho tất cả routes.
     *   @CrossOrigin chỉ áp dụng từng controller — dễ quên.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        // Origins được phép — production & development
        config.setAllowedOriginPatterns(List.of(
                "https://admin.moovpark.com",
                "https://app.moovpark.com",
                "http://localhost:*",       // local development
                "http://127.0.0.1:*"
        ));

        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        config.setAllowedHeaders(List.of(
                "Authorization",
                "Content-Type",
                "Accept",
                "X-Requested-With",
                "Origin"
        ));
        config.setExposedHeaders(List.of("Authorization", "X-Total-Count"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);   // pre-flight cache 1h

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    // ──────────────────── Auth Beans ────────────────────

    @Bean
    public UserDetailsService userDetailsService() {
        return username -> userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService());
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config)
            throws Exception {
        return config.getAuthenticationManager();
    }

    /**
     * BCrypt strength = 12 (default 10).
     * WHY 12: Cân bằng security vs performance.
     *   Strength 10 ≈ 100ms, strength 12 ≈ 400ms — chấp nhận được cho login flow.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
