package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.BlogPost;
import com.moovpark.moovparkbackend.services.BlogService;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Blog", description = "Quản lý blog per-tenant (nhượng quyền & chi nhánh)")
public class BlogController {

    private final BlogService blogService;

    // --- PUBLIC ---

    @Operation(summary = "[PUBLIC] Danh sách bài blog đã publish (localized)")
    @GetMapping("/public/blog/{partnerId}")
    public ResponseEntity<?> getPublicPosts(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        String resolved = (lang != null && !lang.isBlank())
                ? lang : LocalizationHelper.resolveLang(acceptLanguage);
        return ResponseEntity.ok(blogService.getPublicPosts(partnerId, resolved));
    }

    @Operation(summary = "[PUBLIC] Chi tiết 1 bài blog theo slug (localized)")
    @GetMapping("/public/blog/{partnerId}/{slug}")
    public ResponseEntity<?> getPublicPostBySlug(
            @PathVariable Integer partnerId,
            @PathVariable String slug,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        String resolved = (lang != null && !lang.isBlank())
                ? lang : LocalizationHelper.resolveLang(acceptLanguage);
        return ResponseEntity.ok(blogService.getPublicPostBySlug(partnerId, slug, resolved));
    }

    // --- ADMIN ---

    @Operation(summary = "[ADMIN] Tất cả bài blog của Partner")
    @GetMapping("/blog/by-partner/{partnerId}")
    public ResponseEntity<?> getAdminPosts(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(blogService.getAdminPosts(partnerId));
    }

    @Operation(summary = "[ADMIN] Tạo bài blog mới")
    @PostMapping("/blog")
    public ResponseEntity<?> createPost(@RequestBody BlogPost post) {
        return ResponseEntity.ok(blogService.createPost(post));
    }

    @Operation(summary = "[ADMIN] Cập nhật bài blog")
    @PutMapping("/blog/{id}")
    public ResponseEntity<?> updatePost(@PathVariable Integer id, @RequestBody BlogPost post) {
        return ResponseEntity.ok(blogService.updatePost(id, post));
    }

    @Operation(summary = "[ADMIN] Xóa bài blog")
    @DeleteMapping("/blog/{id}")
    public ResponseEntity<?> deletePost(@PathVariable Integer id) {
        blogService.deletePost(id);
        return ResponseEntity.ok().build();
    }
}
