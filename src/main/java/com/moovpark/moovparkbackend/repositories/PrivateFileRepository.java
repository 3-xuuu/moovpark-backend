package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PrivateFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PrivateFileRepository extends JpaRepository<PrivateFile, UUID> {
}
