package com.moovpark.moovparkbackend.controllers.web;

import com.moovpark.moovparkbackend.models.ComplexZone;
import com.moovpark.moovparkbackend.repositories.ComplexZoneRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/complex-zones")
@RequiredArgsConstructor
@Tag(name = "Complex Zones", description = "Manage zones inside a complex for landing page exhibition")
public class ComplexZoneController {

    private final ComplexZoneRepository complexZoneRepository;

    @Operation(summary = "Get all zones for a complex")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'COMPLEX')")
    @GetMapping("/partner/{partnerId}")
    public ResponseEntity<List<ComplexZone>> getZones(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(complexZoneRepository.findByPartnerId(partnerId));
    }

    @Operation(summary = "Create a new zone")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'COMPLEX')")
    @PostMapping
    public ResponseEntity<ComplexZone> createZone(@RequestBody ComplexZone zone) {
        return ResponseEntity.ok(complexZoneRepository.save(zone));
    }

    @Operation(summary = "Update a zone")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'COMPLEX')")
    @PutMapping("/{id}")
    public ResponseEntity<ComplexZone> updateZone(@PathVariable Integer id, @RequestBody ComplexZone updatedZone) {
        return complexZoneRepository.findById(id).map(zone -> {
            zone.setName(updatedZone.getName());
            zone.setType(updatedZone.getType());
            zone.setDescription(updatedZone.getDescription());
            zone.setIcon(updatedZone.getIcon());
            zone.setImageUrl(updatedZone.getImageUrl());
            zone.setGalleryJson(updatedZone.getGalleryJson());
            return ResponseEntity.ok(complexZoneRepository.save(zone));
        }).orElse(ResponseEntity.notFound().build());
    }

    @Operation(summary = "Delete a zone")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'COMPLEX')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteZone(@PathVariable Integer id) {
        complexZoneRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
