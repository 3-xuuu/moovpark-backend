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

//        @Bean
//        public CommandLineRunner initDatabase(
//                        UserRepository userRepository,
//                        PartnerRepository partnerRepository,
//                        StaffRepository staffRepository,
//                        TeacherRepository teacherRepository,
//                        ParentRepository parentRepository,
//                        PasswordEncoder passwordEncoder) {
//
//                return args -> {
//                        // Chỉ chạy seeder nếu DB đang trống hoàn toàn
//                        if (userRepository.count() == 0) {
//                                System.out.println("🌱 Bắt đầu khởi tạo dữ liệu mẫu cho MoovPark...");
//
//                                String commonPass = passwordEncoder.encode("admin123");
//
//                                // 1. SYSTEM_ADMIN (MoovPark Admin)
//                                User systemAdminUser = createBaseUser(userRepository, "system_admin",
//                                                "admin@moovpark.com", "MoovPark System Admin", commonPass,
//                                                UserRole.SYSTEM_ADMIN);
//
//                                // 2. CENTER ADMIN (Quản lý chuỗi)
//                                User centerAdminUser = createBaseUser(userRepository, "center_admin",
//                                                "center@moovpark.com", "Chain Manager", commonPass, UserRole.CENTER);
//                                Partner centerPartner = partnerRepository.save(Partner.builder()
//                                                .userId(centerAdminUser.getId())
//                                                .type(PartnerType.CENTER)
//                                                .name("MoovPark Chain HQ")
//                                                .status(PartnerStatus.ACTIVATE)
//                                                .email("center@moovpark.com")
//                                                .isVerified(true)
//                                                .build());
//
//                                // 3. PARTNER ADMIN (Admin trung tâm con)
//                                User partnerAdminUser = createBaseUser(userRepository, "partner_admin",
//                                                "partner@moovpark.com", "District 1 Center Admin", commonPass,
//                                                UserRole.PARTNER);
//                                Partner subPartner = partnerRepository.save(Partner.builder()
//                                                .userId(partnerAdminUser.getId())
//                                                .type(PartnerType.PARTNER)
//                                                .parentId(centerPartner.getId())
//                                                .name("MoovPark District 1")
//                                                .status(PartnerStatus.ACTIVATE)
//                                                .email("partner@moovpark.com")
//                                                .isVerified(true)
//                                                .build());
//
//                                // 4. STAFF: RECEPTION (Lễ tân)
//                                User staffReceptionUser = createBaseUser(userRepository, "staff_reception",
//                                                "reception@moovpark.com", "Staff Receptionist", commonPass,
//                                                UserRole.RECEPTION);
//                                createStaff(staffRepository, staffReceptionUser.getId(), subPartner.getId(),
//                                                StaffRole.RECEPTION, "Front Desk");
//
//                                // 5. STAFF: ACADEMIC (Học vụ)
//                                User staffAcademicUser = createBaseUser(userRepository, "staff_academic",
//                                                "academic@moovpark.com", "Academic Officer", commonPass,
//                                                UserRole.ACADEMIC);
//                                createStaff(staffRepository, staffAcademicUser.getId(), subPartner.getId(),
//                                                StaffRole.ACADEMIC, "Academic Manager");
//
//                                // 6. STAFF: SALES (Kinh doanh)
//                                User staffSalesUser = createBaseUser(userRepository, "staff_sales",
//                                                "sales@moovpark.com", "Sales Manager", commonPass, UserRole.SALES);
//                                createStaff(staffRepository, staffSalesUser.getId(), subPartner.getId(),
//                                                StaffRole.SALES, "Sales Lead");
//
//                                // 7. STAFF: GATE_SCANNER (App - Quét MoovPass)
//                                User appGateUser = createBaseUser(userRepository, "app_gate", "gate@moovpark.com",
//                                                "Gate Security", commonPass, UserRole.GATE_SCANNER);
//                                createStaff(staffRepository, appGateUser.getId(), subPartner.getId(),
//                                                StaffRole.GATE_SCANNER, "Security Guard");
//
//                                // 8. APP: TEACHER (Giáo viên)
//                                User appTeacherUser = createBaseUser(userRepository, "app_teacher",
//                                                "teacher@moovpark.com", "English Teacher", commonPass,
//                                                UserRole.TEACHER);
//                                teacherRepository.save(Teacher.builder()
//                                                .userId(appTeacherUser.getId())
//                                                .partnerId(subPartner.getId())
//                                                .fullName("English Teacher")
//                                                .email("teacher@moovpark.com")
//                                                .isActive(true)
//                                                .degree("IELTS 8.5")
//                                                .areaOfExpertise("IELTS Prep")
//                                                .build());
//
//                                // 9. APP: PARENT (Phụ huynh)
//                                User appParentUser = createBaseUser(userRepository, "app_parent", "parent@moovpark.com",
//                                                "Học viên Phụ huynh", commonPass, UserRole.PARENT);
//                                parentRepository.save(Parent.builder()
//                                                .userId(appParentUser.getId())
//                                                .partnerId(subPartner.getId())
//                                                .fullName("Học viên Phụ huynh")
//                                                .email("parent@moovpark.com")
//                                                .phone("0123456789")
//                                                .build());
//
//                                System.out.println("✅ Đã khởi tạo 9 tài khoản test thành công với mật khẩu: admin123");
//                                System.out.println(
//                                                "🚀 Ready for testing: system_admin, center_admin, partner_admin, staff_reception, staff_academic, staff_sales, app_gate, app_teacher, app_parent");
//                        }
//                };
//        }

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

        private void createStaff(StaffRepository repo, Integer userId, Integer partnerId, StaffRole role,
                        String position) {
                repo.save(Staff.builder()
                                .userId(userId)
                                .partnerId(partnerId)
                                .role(role)
                                .position(position)
                                .isActive(true)
                                .build());
        }
}