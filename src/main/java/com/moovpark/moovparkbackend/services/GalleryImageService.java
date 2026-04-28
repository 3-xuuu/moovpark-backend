package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.GalleryImage;
import java.util.List;

public interface GalleryImageService {
    List<GalleryImage> getPublicImages(Integer partnerId, String lang);
    List<GalleryImage> getAdminImages(Integer partnerId);
    GalleryImage createImage(GalleryImage image);
    GalleryImage updateImage(Integer id, GalleryImage image);
    void deleteImage(Integer id);
}
