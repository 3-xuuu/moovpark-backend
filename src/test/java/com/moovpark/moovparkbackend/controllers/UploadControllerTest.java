package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.ChatMembershipService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.repositories.TenantStorageObjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class UploadControllerTest {

    private FileService fileService;
    private PlanQuotaValidator quotaValidator;
    private ChatMembershipService membershipService;
    private TenantStorageObjectRepository storageObjectRepository;
    private UploadController controller;

    @BeforeEach
    void setUp() {
        fileService = mock(FileService.class);
        quotaValidator = mock(PlanQuotaValidator.class);
        membershipService = mock(ChatMembershipService.class);
        storageObjectRepository = mock(TenantStorageObjectRepository.class);
        controller = new UploadController(fileService, quotaValidator, membershipService, storageObjectRepository);
    }

    @Test
    void systemAdminUpload_skipsTenantQuota_andStoresPlatformAsset() {
        User admin = User.builder()
                .id(1)
                .roles(Set.of(UserRole.SYSTEM_ADMIN))
                .build();
        var file = new MockMultipartFile("file", "academy.png", "image/png", new byte[]{1, 2, 3});
        when(fileService.saveImageFile(file, "uploads", 10 * 1024 * 1024L))
                .thenReturn("https://cdn.moovpark.com/uploads/academy.png");

        var response = controller.uploadImage(file, admin);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).containsEntry(
                "url", "https://cdn.moovpark.com/uploads/academy.png");
        verifyNoInteractions(membershipService, quotaValidator, storageObjectRepository);
        verify(fileService).saveImageFile(file, "uploads", 10 * 1024 * 1024L);
    }

    @Test
    void tenantUpload_chargesQuotaToResolvedRoot_beforeStoringAsset() {
        User partner = User.builder()
                .id(7)
                .roles(Set.of(UserRole.PARTNER))
                .build();
        var file = new MockMultipartFile("file", "branch.png", "image/png", new byte[]{1});
        when(membershipService.rootIdForUser(7)).thenReturn(42);
        when(fileService.saveImageFile(file, "uploads", 10 * 1024 * 1024L))
                .thenReturn("https://cdn.moovpark.com/uploads/branch.png");

        controller.uploadImage(file, partner);

        verify(membershipService).rootIdForUser(7);
        verify(quotaValidator).assertCanStoreBytes(42, file.getSize(), 0L);
        verify(fileService).saveImageFile(file, "uploads", 10 * 1024 * 1024L);
        verify(storageObjectRepository).save(argThat(object ->
                object.getRootTenantId().equals(42)
                        && object.getFileSizeBytes().equals(file.getSize())
                        && object.getUploadKind().equals("IMAGE")));
    }
}
