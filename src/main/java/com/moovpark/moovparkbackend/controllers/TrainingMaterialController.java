package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.SetTrainingMandatoryRequest;
import com.moovpark.moovparkbackend.dto.response.TrainingMaterialResponse;
import com.moovpark.moovparkbackend.services.TrainingMaterialService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/training-materials")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Training Materials", description = "Training Materials management — [WEB] admin subdomain")
public class TrainingMaterialController {

    private final TrainingMaterialService trainingMaterialService;

    @Operation(summary = "Get list of all training materials")
    @GetMapping
    public ResponseEntity<List<TrainingMaterialResponse>> getTrainingMaterials() {
        return ResponseEntity.ok(trainingMaterialService.getTrainingMaterials());
    }

    @Operation(summary = "Upload training materials (SYSTEM_ADMIN only)")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<List<TrainingMaterialResponse>> uploadTrainingMaterials(
            @RequestParam("category") String category,
            @RequestParam(value = "language", defaultValue = "all") String language,
            @RequestParam("files") List<MultipartFile> files) {
        List<TrainingMaterialResponse> uploaded = trainingMaterialService.uploadTrainingMaterials(category, language, files);
        return ResponseEntity.status(HttpStatus.CREATED).body(uploaded);
    }

    @Operation(summary = "Toggle 'mandatory to read' flag for onboarding gate (SYSTEM_ADMIN only)")
    @PatchMapping("/{id}/mandatory")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<TrainingMaterialResponse> setMandatory(
            @PathVariable Integer id,
            @RequestBody SetTrainingMandatoryRequest request) {
        return ResponseEntity.ok(trainingMaterialService.setMandatory(id, request.mandatory()));
    }

    @Operation(summary = "Delete a training material (SYSTEM_ADMIN only)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public void deleteTrainingMaterial(@PathVariable Integer id) {
        trainingMaterialService.deleteTrainingMaterial(id);
    }
}
