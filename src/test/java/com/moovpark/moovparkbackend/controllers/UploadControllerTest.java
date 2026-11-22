package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.TenantStorageObject;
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
    private com.moovpark.moovparkbackend.services.storage.StorageUrlSigner signer;
    private UploadController controller;

    @BeforeEach
    void setUp() {
        fileService = mock(FileService.class);
        quotaValidator = mock(PlanQuotaValidator.class);
        membershipService = mock(ChatMembershipService.class);
        storageObjectRepository = mock(TenantStorageObjectRepository.class);
        signer = mock(com.moovpark.moovparkbackend.services.storage.StorageUrlSigner.class);
        when(signer.sign(anyString())).thenAnswer(inv -> inv.getArgument(0));
        controller = new UploadController(fileService, quotaValidator, membershipService, storageObjectRepository, signer);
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

    @Test
    void documentUploadIsStoredPrivatelyAndAnswersWithTheCanonicalAndTheSignedUrl() {
        User partner = User.builder().id(7).roles(Set.of(UserRole.PARTNER)).build();
        var file = new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[]{1});
        when(membershipService.rootIdForUser(7)).thenReturn(42);
        when(fileService.saveDocumentFile(file, "uploads/docs", 20 * 1024 * 1024L))
                .thenReturn("https://cdn.moovpark.com/uploads/docs/a.pdf");
        when(signer.sign("https://cdn.moovpark.com/uploads/docs/a.pdf"))
                .thenReturn("https://cdn.moovpark.com/uploads/docs/a.pdf?X-Goog-Signature=abc");

        var body = controller.uploadDocument(file, partner).getBody();

        assertThat(body).containsEntry("url", "https://cdn.moovpark.com/uploads/docs/a.pdf")
                .containsEntry("signedUrl", "https://cdn.moovpark.com/uploads/docs/a.pdf?X-Goog-Signature=abc");
    }

    @Test
    void publicImageUploadHasNoSignedUrl() {
        User partner = User.builder().id(7).roles(Set.of(UserRole.PARTNER)).build();
        var file = new MockMultipartFile("file", "b.png", "image/png", new byte[]{1});
        when(membershipService.rootIdForUser(7)).thenReturn(42);
        when(fileService.saveImageFile(file, "uploads", 10 * 1024 * 1024L)).thenReturn("https://cdn.moovpark.com/uploads/b.png");

        assertThat(controller.uploadImage(file, partner).getBody()).doesNotContainKey("signedUrl");
    }

    private static TenantStorageObject tracked(int root, String url) {
        return TenantStorageObject.builder().rootTenantId(root).fileUrl(url).fileSizeBytes(1L).uploadKind("DOCUMENT").build();
    }

    @Test
    void deleteRemovesAnUploadOwnedByTheCallersTenantEvenWhenGivenTheSignedUrl() {
        User partner = User.builder().id(7).roles(Set.of(UserRole.PARTNER)).build();
        String stored = "https://cdn.moovpark.com/uploads/docs/a.pdf";
        when(membershipService.rootIdForUser(7)).thenReturn(42);
        when(storageObjectRepository.findByFileUrl(stored)).thenReturn(java.util.Optional.of(tracked(42, stored)));

        var response = controller.deleteUpload(stored + "?X-Goog-Signature=abc", partner);

        assertThat(response.getStatusCode().value()).isEqualTo(204);
        verify(fileService).deletePrivateFile(stored);
    }

    @Test
    void deleteRefusesAnotherTenantsUploadAndUnknownUrlsAndNeverTouchesStorage() {
        User partner = User.builder().id(7).roles(Set.of(UserRole.PARTNER)).build();
        String other = "https://cdn.moovpark.com/uploads/docs/other.pdf";
        when(membershipService.rootIdForUser(7)).thenReturn(42);
        when(storageObjectRepository.findByFileUrl(other)).thenReturn(java.util.Optional.of(tracked(99, other)));
        when(storageObjectRepository.findByFileUrl("https://cdn.moovpark.com/uploads/docs/none.pdf"))
                .thenReturn(java.util.Optional.empty());

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> controller.deleteUpload(other, partner))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.ForbiddenException.class);
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> controller.deleteUpload("https://cdn.moovpark.com/uploads/docs/none.pdf", partner))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException.class);
        verify(fileService, never()).deletePrivateFile(anyString());
    }

    @Test
    void deleteWithoutATenantIsForbidden() {
        User admin = User.builder().id(1).roles(Set.of(UserRole.SYSTEM_ADMIN)).build();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> controller.deleteUpload("https://cdn.moovpark.com/x", admin))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.ForbiddenException.class);
        verifyNoInteractions(fileService);
    }
}
