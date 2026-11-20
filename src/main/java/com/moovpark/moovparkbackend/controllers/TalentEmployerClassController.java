package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.MyTake;
import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.TakeResult;
import com.moovpark.moovparkbackend.models.enums.TalentClassTakerType;
import com.moovpark.moovparkbackend.security.TalentEmployerPrincipal;
import com.moovpark.moovparkbackend.services.talent.TalentClassTakeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * "Nhận lớp" của tổ chức Talent Lite (role TALENT_EMPLOYER, chain riêng). Miễn phí. partnerId lấy từ token, không bao giờ
 * từ request. Duyệt bảng tin dùng API công khai /api/public/talent/classes.
 */
@RestController
@RequestMapping("/api/talent/employer/classes")
@RequiredArgsConstructor
@Tag(name = "Talent Employer Classes", description = "Nhận lớp phụ huynh đăng (tổ chức)")
public class TalentEmployerClassController {

    private final TalentClassTakeService takes;

    @Operation(summary = "Nhận lớp: tạo lượt nhận + tin nháp điền sẵn môn và khối")
    @PostMapping("/{classId}/take")
    public ResponseEntity<TakeResult> take(@PathVariable Integer classId, @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(takes.takeAsEmployer(principal.partnerId(), classId));
    }

    @Operation(summary = "Các lớp tổ chức đã nhận; liên hệ phụ huynh chỉ có ở lớp phụ huynh đã chọn tổ chức")
    @GetMapping("/takes")
    public ResponseEntity<List<MyTake>> mine(@AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(takes.mine(TalentClassTakerType.EMPLOYER, principal.partnerId()));
    }
}
