package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.services.portal.FranchiseCatalogService;
import com.moovpark.moovparkbackend.services.portal.FranchiseCatalogService.CatalogSlot;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** Franchise documents offered on franchise.moovpark.com after registration. */
@RestController
@RequestMapping("/api/admin/franchise-catalogs")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
public class AdminFranchiseCatalogController {

    private final FranchiseCatalogService catalogs;

    @GetMapping
    public List<CatalogSlot> list() {
        return catalogs.slots();
    }

    @PostMapping(value = "/{id}/{language}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CatalogSlot upload(@PathVariable String id,
                              @PathVariable String language,
                              @RequestParam("file") MultipartFile file) {
        return catalogs.upload(id, language, file);
    }

    @DeleteMapping("/{id}/{language}")
    public ResponseEntity<Void> delete(@PathVariable String id, @PathVariable String language) {
        catalogs.remove(id, language);
        return ResponseEntity.noContent().build();
    }
}
