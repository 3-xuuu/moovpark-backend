package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.TrainingMaterialResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface TrainingMaterialService {
    List<TrainingMaterialResponse> getTrainingMaterials();
    List<TrainingMaterialResponse> uploadTrainingMaterials(String category, String language, List<MultipartFile> files);
    void deleteTrainingMaterial(Integer id);
}
