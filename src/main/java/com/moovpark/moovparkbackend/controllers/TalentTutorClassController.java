package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.MyTake;
import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.TakeResult;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.enums.TalentClassTakerType;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.services.talent.TalentClassTakeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * "Nhận lớp" của gia sư cá nhân (đăng nhập TALENT bằng OTP, có hồ sơ). Miễn phí, không tạo tin tuyển. Token nhà tuyển dụng
 * không dùng được ở đây (subject có tiền tố, chain ứng viên không tra ra) và ngược lại.
 */
@RestController
@RequestMapping("/api/talent")
@RequiredArgsConstructor
@Tag(name = "Talent Tutor Classes", description = "Nhận lớp phụ huynh đăng (gia sư cá nhân)")
public class TalentTutorClassController {

    private final TalentClassTakeService takes;
    private final TalentProfileRepository profiles;

    @Operation(summary = "Gia sư nhận lớp")
    @PostMapping("/classes/{classId}/take")
    public ResponseEntity<TakeResult> take(@PathVariable Integer classId, @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(takes.takeAsTutor(profile(principal).getId(), classId));
    }

    @Operation(summary = "Các lớp gia sư đã nhận; liên hệ phụ huynh chỉ có ở lớp phụ huynh đã chọn gia sư")
    @GetMapping("/class-takes")
    public ResponseEntity<List<MyTake>> mine(@AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(takes.mine(TalentClassTakerType.TUTOR, profile(principal).getId()));
    }

    private TalentProfile profile(UserDetails principal) {
        if (principal == null) throw new ResourceNotFoundException("Could not identify the signed-in candidate.");
        return profiles.findByEmail(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found."));
    }
}
