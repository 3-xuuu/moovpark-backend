package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.EvidenceWorkspaceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
public class AdminEvidenceController {
    private final EvidenceWorkspaceService service;

    @GetMapping("/tenants/{rootId}/evidence-batches")
    public List<EvidenceWorkspaceService.Batch> list(@PathVariable Integer rootId) {
        return service.list(rootId);
    }

    @PostMapping(path = "/tenants/{rootId}/evidence-batches", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public EvidenceWorkspaceService.Batch create(@PathVariable Integer rootId,
            @RequestParam String period, @RequestParam String type,
            @RequestParam(required = false) String note,
            @RequestPart("file") MultipartFile file,
            @AuthenticationPrincipal User user) {
        return service.create(rootId, period, type, note, file, user.getId());
    }

    @GetMapping("/evidence-batches/{batchId}")
    public EvidenceWorkspaceService.Batch detail(@PathVariable Integer batchId) {
        return service.detail(batchId);
    }

    @GetMapping("/evidence-files/{fileId}")
    public ResponseEntity<byte[]> download(@PathVariable Integer fileId) {
        var file = service.download(fileId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(file.mimeType()))
                .body(file.content());
    }

    @PostMapping("/evidence-batches/{batchId}/links")
    public EvidenceWorkspaceService.Link addLink(@PathVariable Integer batchId,
            @RequestBody EvidenceWorkspaceService.LinkRequest request,
            @AuthenticationPrincipal User user) {
        return service.addLink(batchId, request, user.getId());
    }

    @PutMapping("/evidence-links/{linkId}/status")
    public EvidenceWorkspaceService.Link status(@PathVariable Integer linkId, @RequestParam String status) {
        return service.setLinkStatus(linkId, status);
    }
}
