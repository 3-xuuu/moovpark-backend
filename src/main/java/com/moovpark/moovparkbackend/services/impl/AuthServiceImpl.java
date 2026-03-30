package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.AuthService;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final TeacherRepository teacherRepository;
    private final ParentRepository parentRepository;
    private final StudentRepository studentRepository;
    private final StaffRepository staffRepository;
    private final PartnerRepository partnerRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final PasswordGeneratorService passwordGenerator;

    private static final String STATUS_CURRENTLY_STUDYING = "Currently studying";
    private static final String STATUS_DEACTIVATE = "Deactivate";

    @Override
    public LoginResult loginForApp(String username, String rawPassword, String deviceToken) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null || !Boolean.TRUE.equals(user.getIsActive())) {
            return LoginResult.fail("Incorrect username or your account is inactive.", "INACTIVE_USER");
        }

        if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
            return LoginResult.fail("Incorrect username or password.", "INVALID_CREDENTIALS");
        }

        // Check teacher first then parent based on some logic or the user profile
        Optional<Teacher> teacherOpt = teacherRepository.findWithPartnerByUserId(user.getId());
        if (teacherOpt.isPresent())
            return processTeacherLogin(user, teacherOpt.get());

        Optional<Parent> parentOpt = parentRepository.findWithPartnerByUserId(user.getId());
        if (parentOpt.isPresent())
            return processParentLogin(user, parentOpt.get());

        return LoginResult.fail("User profile not found.", "PROFILE_NOT_FOUND");
    }

    @Override
    public LoginResult loginForWeb(String username, String rawPassword) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) {
            return LoginResult.fail("Invalid credentials.", "USER_NOT_FOUND");
        }

        if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
            return LoginResult.fail("Invalid credentials.", "INVALID_PASSWORD");
        }

        // Staff login
        Optional<Staff> staffOpt = staffRepository.findByUserId(user.getId());
        if (staffOpt.isPresent()) {
            Staff staff = staffOpt.get();
            if (!staff.isActive()) {
                return LoginResult.fail("Access denied or staff account inactive.", "ACCOUNT_DEACTIVATED");
            }
            return LoginResult.ok("TOKEN_STUB", "Staff", staff);
        }

        // Partner/Center login
        Optional<Partner> partnerOpt = partnerRepository.findByUserId(user.getId());
        if (partnerOpt.isPresent()) {
            Partner p = partnerOpt.get();
            return LoginResult.ok("TOKEN_STUB", "Center", p);
        }

        return LoginResult.fail("Access denied. Unknown role.", "UNKNOWN_ROLE");
    }

    @Override
    @Transactional
    public void changePassword(String username, String currentPassword, String newPassword) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new IllegalStateException("Current password mismatch");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    @Override
    @Transactional
    public void resetTeacherPasswordByEmail(String email) {
        Teacher teacher = teacherRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("No teacher account found with this email."));

        User user = userRepository.findById(teacher.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("User account not found."));

        String newPassword = passwordGenerator.generate(10);
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        String html = "<p>Your password has been reset to: <b>" + newPassword + "</b></p>";
        emailService.sendEmail(email, "Password Reset - Teacher Account", html);
    }

    @Override
    @Transactional
    public void resetParentPasswordByEmail(String email) {
        Parent parent = parentRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("No parent account found with this email."));

        User user = userRepository.findById(parent.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("User account not found."));

        String newPassword = passwordGenerator.generate(10);
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        String html = "<p>Your password has been reset to: <b>" + newPassword + "</b></p>";
        emailService.sendEmail(email, "Password Reset - Parent Account", html);
    }

    @Override
    @Transactional
    public Optional<String> resetPasswordWithLink(String email, String baseUrl) {
        email = email.trim().toLowerCase();

        // Tìm theo Staff email trước
        Optional<Staff> staffOpt = staffRepository.findAll().stream()
                .filter(s -> email.equals(s.getEmail()))
                .findFirst();
        if (staffOpt.isPresent()) {
            return generateResetLink(staffOpt.get().getUserId(), email, "Staff", baseUrl);
        }

        // Tìm theo Partner email
        Optional<Partner> partnerOpt = partnerRepository.findByEmail(email);
        if (partnerOpt.isPresent()) {
            return generateResetLink(partnerOpt.get().getUserId(), email, "MoovPass", baseUrl);
        }

        return Optional.empty();
    }

    // ──────────────────── Private helpers ────────────────────

    private LoginResult processTeacherLogin(User user, Teacher teacher) {
        if (teacher.getPartner() != null
                && STATUS_DEACTIVATE.equals(teacher.getPartner().getStatus().name())) {
            return LoginResult.fail("Your center has been deactivated.", "CENTER_DEACTIVATED");
        }
        return LoginResult.ok("TOKEN_STUB", "Teacher", teacher);
    }

    private LoginResult processParentLogin(User user, Parent parent) {
        if (parent.getPartner() != null
                && STATUS_DEACTIVATE.equals(parent.getPartner().getStatus().name())) {
            return LoginResult.fail("Your center has been deactivated.", "CENTER_DEACTIVATED");
        }

        boolean hasStudying = studentRepository.existsByParentIdAndStatus(parent.getId(), STATUS_CURRENTLY_STUDYING);
        if (!hasStudying) {
            return LoginResult.fail("You have no students currently studying.", "NO_ACTIVE_STUDENTS");
        }

        return LoginResult.ok("TOKEN_STUB", "Parent", parent);
    }
}
