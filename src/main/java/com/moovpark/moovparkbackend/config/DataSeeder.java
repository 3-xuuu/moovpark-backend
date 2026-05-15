package com.moovpark.moovparkbackend.config;

import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Set;

@Configuration
public class DataSeeder {

        @Bean
        public CommandLineRunner initDatabase(
                        UserRepository userRepository,
                        TeacherRepository teacherRepository,
                        PasswordEncoder passwordEncoder) {

                return args -> {
                        // Chỉ chạy seeder nếu DB đang trống hoàn toàn
                        if (userRepository.count() == 0) {
                                System.out.println("Bắt đầu khởi tạo dữ liệu mẫu cho MoovPark...");

                                String commonPass = passwordEncoder.encode("admin123");

                                // 1. SYSTEM_ADMIN (MoovPark Admin)
                                createBaseUser(userRepository, "admin@moovpark.com",
                                                "admin@moovpark.com", "MoovPark System Admin", commonPass,
                                                UserRole.SYSTEM_ADMIN);

                                // 2. UNASSIGNED TEACHER (Đăng ký vào mạng lưới, chưa thuộc Partner nào)
                                User teacherUser = createBaseUser(userRepository, "teacher@moovpark.com",
                                                "teacher@moovpark.com", "John Coach", commonPass,
                                                UserRole.TEACHER);

                                teacherRepository.save(Teacher.builder()
                                                .userId(teacherUser.getId())
                                                .fullName(teacherUser.getFullName())
                                                .email(teacherUser.getEmail())
                                                .areaOfExpertise("STEAM & Robotics")
                                                .yearsOfExperience("5+ years")
                                                .isActive(true)
                                                .rootTenantId(null) // pending public application
                                                .build());

                        }
                };
        }

        private User createBaseUser(UserRepository repo, String username, String email, String fullName,
                        String hashedPass, UserRole role) {
                User user = User.builder()
                                .username(username)
                                .email(email)
                                .fullName(fullName)
                                .password(hashedPass)
                                .phoneNumber("09" + (int) (Math.random() * 100000000))
                                .isActive(true)
                                .emailConfirmed(true)
                                .roles(Set.of(role))
                                .build();
                return repo.save(user);
        }
}