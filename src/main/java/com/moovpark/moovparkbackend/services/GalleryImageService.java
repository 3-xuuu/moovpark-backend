package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.GalleryImage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface GalleryImageService {
    List<GalleryImage> getPublicImages(Integer partnerId, String lang);

    /** @deprecated Use {@link #pageAdminImages}. */
    @Deprecated
    List<GalleryImage> getAdminImages(Integer partnerId);

    Page<GalleryImage> pageAdminImages(Integer partnerId, String search, Pageable pageable);

    GalleryImage createImage(GalleryImage image);
    GalleryImage updateImage(Integer id, GalleryImage image);
    void deleteImage(Integer id);
}
