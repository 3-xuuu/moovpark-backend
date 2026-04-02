package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.StaffService;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class StaffServiceImpl implements StaffService {

    private final StaffRepository staffRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final PasswordGeneratorService passwordGenerator;

    @Override
    @Transactional
    public Staff createStaff(String fullName, String email, String phone,
                             String position, Integer partnerId) {

        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already exists.");
        }

        String rawPassword = passwordGenerator.generate(12);
        User newUser = User.builder()
                .username(email)
                .email(email)
                .phoneNumber(phone)
                .fullName(fullName)
                .password(passwordEncoder.encode(rawPassword))
                .isActive(true)
                .build();
        userRepository.save(newUser);

        Staff staff = Staff.builder()
                .userId(newUser.getId())
                .fullName(fullName)
                .email(email)
                .phone(phone)
                .position(position)
                .partnerId(partnerId)
                .isActive(true)
                .build();
        
        Staff saved = staffRepository.save(staff);
        emailService.sendNewAccountEmail(email, email, rawPassword, "Staff");

        log.info("Staff created: {} (userId={})", email, newUser.getId());
        return saved;
    }

    @Override
    @Transactional
    public Staff updateStaff(Integer staffId, Integer ownerPartnerId,
                             String fullName, String email, String phone,
                             String position, boolean isActive) {

        Staff staff = staffRepository.findById(staffId)
                .filter(s -> s.getPartnerId().equals(ownerPartnerId))
                .orElseThrow(() -> new IllegalArgumentException("Staff not found."));

        staff.setFullName(fullName);
        staff.setEmail(email);
        staff.setPhone(phone);
        staff.setPosition(position);
        staff.setActive(isActive);

        return staffRepository.save(staff);
    }

    @Override
    @Transactional
    public boolean toggleStatus(Integer staffId, Integer ownerPartnerId) {
        Staff staff = staffRepository.findById(staffId)
                .filter(s -> ownerPartnerId.equals(s.getPartnerId()))
                .orElseThrow(() -> new IllegalArgumentException("Staff not found."));

        staff.setActive(!staff.isActive());
        staffRepository.save(staff);
        return staff.isActive();
    }

    @Override
    public List<Staff> findByPartnerId(Integer partnerId) {
        return staffRepository.findByPartnerId(partnerId);
    }

    @Override
    public Optional<Staff> findActiveByUserId(Integer userId) {
        return staffRepository.findByUserId(userId)
                .filter(Staff::isActive);
    }
}
