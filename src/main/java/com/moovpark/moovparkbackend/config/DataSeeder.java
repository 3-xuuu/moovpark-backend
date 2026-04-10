package com.moovpark.moovparkbackend.config;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.UserRepository; // Repository của bạn
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Set;

@Configuration
public class DataSeeder {

    @Bean
    public CommandLineRunner initDatabase(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            // Chỉ tạo tài khoản nếu database đang trống
            if (userRepository.count() == 0) {

                User adminUser = User.builder()
                        .username("admin")
                        // QUAN TRỌNG: Phải dùng passwordEncoder để mã hóa mật khẩu
                        .password(passwordEncoder.encode("admin123"))
                        .email("admin@moovpark.com")
                        .fullName("System Admin")
                        .phoneNumber("0987654321")
                        .isActive(true)
                        .emailConfirmed(true)
                        .roles(Set.of(UserRole.SYSTEM_ADMIN))
                        .build();

                userRepository.save(adminUser);
                System.out.println("🚀 Đã khởi tạo tài khoản Admin mặc định: admin / admin123");
            }
        };
    }
}