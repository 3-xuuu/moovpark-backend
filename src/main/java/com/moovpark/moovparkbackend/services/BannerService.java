package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.BannerResponses.BannerResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface BannerService {

    List<BannerResponse> getBanners(Integer partnerId);

    BannerResponse getBanner(Integer id, Integer partnerId);

    BannerResponse saveBanner(Integer partnerId, MultipartFile imageFile, String link);

    BannerResponse toggleActive(Integer id, Integer partnerId);

    void deleteBanner(Integer id, Integer partnerId);
}
