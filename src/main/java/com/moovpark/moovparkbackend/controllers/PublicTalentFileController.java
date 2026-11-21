package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.services.talent.TalentFileLinks;
import com.moovpark.moovparkbackend.services.talent.TalentFileLinks.Content;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Tải CV / chứng chỉ bằng link có chữ ký, hết hạn sau 15 phút (xem {@link TalentFileLinks}). Không cần đăng nhập: chữ ký là quyền. */
@RestController
@RequestMapping("/api/public/talent/files")
@RequiredArgsConstructor
@Tag(name = "Talent files (public, signed)", description = "Link tải CV và chứng chỉ có chữ ký")
public class PublicTalentFileController {

    private final TalentFileLinks links;

    @Operation(summary = "Tải một file ứng viên bằng link có chữ ký")
    @GetMapping
    public ResponseEntity<byte[]> download(@RequestParam("o") String object, @RequestParam("e") long exp, @RequestParam("s") String sig) {
        Content c = links.open(object, exp, sig);
        return ResponseEntity.ok()
                .header("Content-Type", c.contentType() == null ? "application/octet-stream" : c.contentType())
                .header("Content-Disposition", "attachment; filename=\"" + c.fileName().replaceAll("[\\r\\n\"\\\\]", "_") + "\"")
                .header("Cache-Control", "private, no-store, max-age=0")
                .header("X-Content-Type-Options", "nosniff")
                .body(c.bytes());
    }
}
