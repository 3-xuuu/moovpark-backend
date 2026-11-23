package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.PrivateFile;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.PrivateFileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** TC-I-04: authenticated, tenant-scoped proxy for private GCS files. */
@RestController
@RequestMapping("/api/files/private")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
@Tag(name = "Private files")
public class PrivateFileController {

    private final PrivateFileService files;
    private final CallerContextService callers;
    private final com.moovpark.moovparkbackend.services.PrivateFileAccessService access;

    @Operation(summary = "Download a private file by its opaque token")
    @GetMapping("/{token}")
    public ResponseEntity<byte[]> download(@PathVariable UUID token,
                                           @AuthenticationPrincipal User user) {
        PrivateFile file = files.load(token);
        CallerContext ctx = callers.resolve(user);
        // PARENT không có root tenant (ctx.rootId() sẽ ném 403): kiểm theo con của họ.
        boolean allowed = ctx.isParent()
                ? access.parentMayRead(ctx, token)
                : ctx.rootId() != null && ctx.rootId().equals(file.getRootTenantId());
        if (!allowed) {
            throw new ForbiddenException("File is outside your tenant.");
        }
        byte[] body = files.bytes(file);
        return ResponseEntity.ok()
                .header("Content-Type", file.getContentType() == null ? "application/octet-stream" : file.getContentType())
                .header("Content-Disposition", "attachment; filename=\"" + safe(file.getFileName()) + "\"")
                .header("Cache-Control", "private, no-store, max-age=0")
                .body(body);
    }

    private static String safe(String name) {
        return name == null ? "file" : name.replaceAll("[\\r\\n\"\\\\]", "_");
    }
}
