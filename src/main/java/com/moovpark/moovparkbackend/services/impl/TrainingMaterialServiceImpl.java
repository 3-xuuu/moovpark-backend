package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.TrainingMaterialResponse;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Attachment;
import com.moovpark.moovparkbackend.models.enums.AttachableType;
import com.moovpark.moovparkbackend.repositories.AttachmentRepository;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.TrainingMaterialService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class TrainingMaterialServiceImpl implements TrainingMaterialService {

    private final AttachmentRepository attachmentRepository;
    private final FileService fileService;

    @Override
    @Transactional(readOnly = true)
    public List<TrainingMaterialResponse> getTrainingMaterials() {
        return attachmentRepository.findByAttachableType(AttachableType.TRAINING_MATERIAL)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public List<TrainingMaterialResponse> uploadTrainingMaterials(String category, String language, List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            return List.of();
        }

        List<TrainingMaterialResponse> responses = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) continue;

            // Upload lên thư mục "training" của Cloudinary
            String fileUrl = fileService.saveFile(file, "training");

            Attachment attachment = Attachment.builder()
                    .attachableType(AttachableType.TRAINING_MATERIAL)
                    .attachableId(0) // Không liên kết với thực thể cụ thể nào
                    .fileUrl(fileUrl)
                    .fileType(file.getContentType())
                    .description(file.getOriginalFilename())
                    .category(category)
                    .fileSize(file.getSize())
                    .language(language != null ? language : "all")
                    .build();

            Attachment saved = attachmentRepository.save(attachment);
            responses.add(toResponse(saved));
        }

        return responses;
    }

    @Override
    @Transactional
    public TrainingMaterialResponse setMandatory(Integer id, boolean mandatory) {
        Attachment attachment = attachmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Training material not found with ID: " + id));

        if (attachment.getAttachableType() != AttachableType.TRAINING_MATERIAL) {
            throw new IllegalArgumentException("Attachment is not a training material");
        }

        attachment.setMandatory(mandatory);
        return toResponse(attachmentRepository.save(attachment));
    }

    @Override
    @Transactional
    public void deleteTrainingMaterial(Integer id) {
        Attachment attachment = attachmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Training material not found with ID: " + id));

        if (attachment.getAttachableType() != AttachableType.TRAINING_MATERIAL) {
            throw new IllegalArgumentException("Attachment is not a training material");
        }

        // Xóa file vật lý trên Cloudinary
        fileService.deleteFile(attachment.getFileUrl());

        // Xóa bản ghi trong DB
        attachmentRepository.delete(attachment);
    }

    private TrainingMaterialResponse toResponse(Attachment a) {
        String derivedType = "document";
        if (a.getFileType() != null) {
            if (a.getFileType().startsWith("image/")) {
                derivedType = "image";
            } else if (a.getFileType().startsWith("video/")) {
                derivedType = "video";
            }
        }
        return new TrainingMaterialResponse(
                a.getId(),
                a.getDescription(), // Lưu tên file gốc
                derivedType,
                a.getFileSize() != null ? a.getFileSize() : 0L,
                a.getFileUrl(),
                a.getCategory(),
                a.getLanguage() != null ? a.getLanguage() : "all",
                a.isMandatory(),
                a.getCreatedAt()
        );
    }
}
