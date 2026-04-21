package com.moovpark.moovparkbackend.config;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.*;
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
                        PartnerRepository partnerRepository,
                        StaffRepository staffRepository,
                        TeacherRepository teacherRepository,
                        ParentRepository parentRepository,
                        PasswordEncoder passwordEncoder) {

                return args -> {
                        // Chỉ chạy seeder nếu DB đang trống hoàn toàn
                        if (userRepository.count() == 0) {
                                System.out.println("🌱 Bắt đầu khởi tạo dữ liệu mẫu cho MoovPark...");

                                String commonPass = passwordEncoder.encode("admin123");

                                // 1. SYSTEM_ADMIN (MoovPark Admin)
                                User systemAdminUser = createBaseUser(userRepository, "admin@moovpark.com",
                                                "admin@moovpark.com", "MoovPark System Admin", commonPass,
                                                UserRole.SYSTEM_ADMIN);

                                // 2. CENTER ADMIN (Quản lý chuỗi)
                                User centerAdminUser = createBaseUser(userRepository, "center@moovpark.com",
                                                "center@moovpark.com", "Chain Manager", commonPass, UserRole.CENTER);
                                Partner centerPartner = partnerRepository.save(Partner.builder()
                                                .userId(centerAdminUser.getId())
                                                .type(PartnerType.CENTER)
                                                .name("MoovPark Chain HQ")
                                                .status(PartnerStatus.ACTIVATE)
                                                .email("center@moovpark.com")
                                                .isVerified(true)
                                                .build());

                                // 3. PARTNER ADMIN (Admin trung tâm con)
                                User partnerAdminUser = createBaseUser(userRepository, "center.partner@moovpark.com",
                                                "partner@moovpark.com", "District 1 Center Admin", commonPass,
                                                UserRole.PARTNER);
                                partnerRepository.save(Partner.builder()
                                                .userId(partnerAdminUser.getId())
                                                .type(PartnerType.PARTNER)
                                                .parentId(centerPartner.getId())
                                                .name("MoovPark District 1")
                                                .status(PartnerStatus.ACTIVATE)
                                                .email("partner@moovpark.com")
                                                .isVerified(true)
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