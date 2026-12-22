package com.moovpark.moovparkbackend.services.portal;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.cloud.storage.Storage;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.storage.StorageUrlSigner;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** An investor can delete only their own profile files. Runs on real Postgres because the sharing check is a query. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class InvestorProfileFileServiceIT {

    private static final String CDN = "https://cdn.example.test";

    @Autowired InvestmentRepository investments;
    @Autowired ObjectMapper objectMapper;
    @Autowired EntityManager em;

    private final FileService files = mock(FileService.class);
    private InvestorProfileFileService service;
    private Investment me;
    private Investment other;

    @BeforeEach
    void setUp() {
        var signer = new StorageUrlSigner(mock(Storage.class), "main-bucket", "", CDN, 300);
        service = new InvestorProfileFileService(files, signer, investments, objectMapper);
        me = investor("me@example.test");
        other = investor("other@example.test");
    }

    @Test
    void ownFileIsDeletedAndLeavesTheProfile() {
        String url = CDN + "/investor/bank/" + me.getId() + "/a.pdf";
        String kept = CDN + "/investor/bank/" + me.getId() + "/b.pdf";
        me.setBankConfirmationFiles("[\"" + url + "\",\"" + kept + "\"]");

        service.remove(me, url, "bank");

        verify(files).deleteFile(url);
        assertThat(me.getBankConfirmationFiles()).isEqualTo("[\"" + kept + "\"]");
    }

    @Test
    void ownFileNotSavedInTheProfileYetCanBeDeleted() {
        String url = CDN + "/investor/premises/" + me.getId() + "/a.webp";

        service.remove(me, url, "premises");

        verify(files).deleteFile(url);
    }

    @Test
    void anotherInvestorsFileIsRefusedEvenWhenListedInMyProfile() {
        String url = CDN + "/investor/bank/" + other.getId() + "/a.pdf";
        me.setBankConfirmationFiles("[\"" + url + "\"]");

        assertRefused(url, "bank");
    }

    @Test
    void oldFileListedOnlyInMyProfileCanBeDeleted() {
        String url = CDN + "/investor/bank/old.pdf";
        me.setBankConfirmationFiles("[\"" + url + "\"]");

        service.remove(me, url, "bank");

        verify(files).deleteFile(url);
        assertThat(me.getBankConfirmationFiles()).isEqualTo("[]");
    }

    @Test
    void oldFileThatAnotherInvestorUsesIsRefused() {
        String url = CDN + "/investor/bank/old.pdf";
        me.setBankConfirmationFiles("[\"" + url + "\"]");
        other.setBankConfirmationFiles("[\"" + url + "\"]");

        assertRefused(url, "bank");
    }

    @Test
    void oldFileOutsideMyProfileIsRefused() {
        assertRefused(CDN + "/investor/bank/old.pdf", "bank");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            CDN + "/investor/contracts/signed.pdf",
            CDN + "/talent-cv/cv.pdf",
            CDN + "/investor/bank/../contracts/signed.pdf",
            "https://elsewhere.example.test/investor/bank/old.pdf"})
    void filesOutsideTheProfileFoldersAreRefusedEvenWhenListed(String url) {
        me.setBankConfirmationFiles("[\"" + url + "\"]");

        assertRefused(url, "bank");
    }

    @Test
    void submittedProfileKeepsItsFiles() {
        String url = CDN + "/investor/bank/" + me.getId() + "/a.pdf";
        me.setStatus("PENDING");

        assertThatThrownBy(() -> service.remove(me, url, "bank")).isInstanceOf(BusinessException.class);
        verifyNoInteractions(files);
    }

    @Test
    void uploadsGoToTheInvestorsOwnFolder() {
        when(files.saveFile(any(), anyString())).thenReturn("doc");
        when(files.saveImageFile(any(), anyString(), anyLong())).thenReturn("image");
        var file = new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[]{1});

        assertThat(service.upload(me, file, "bank")).isEqualTo("doc");
        assertThat(service.upload(me, file, "premises")).isEqualTo("image");

        verify(files).saveFile(file, "investor/bank/" + me.getId());
        verify(files).saveImageFile(eq(file), eq("investor/premises/" + me.getId()), anyLong());
    }

    @ParameterizedTest
    @ValueSource(strings = {"contracts", "../talent-cv", ""})
    void unknownTypesCannotChooseAFolder(String type) {
        assertThatThrownBy(() -> service.upload(me, new MockMultipartFile("file", new byte[]{1}), type))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(files);
    }

    private void assertRefused(String url, String type) {
        em.flush();
        assertThatThrownBy(() -> service.remove(me, url, type)).isInstanceOf(AccessDeniedException.class);
        verify(files, never()).deleteFile(anyString());
    }

    private Investment investor(String email) {
        return investments.saveAndFlush(Investment.builder()
                .fullName("Test").email(email).phone("0900000000").password("x").hasPassword("true")
                .proposedLocation("TBD").availableCapital("TBD").status("DRAFT").build());
    }
}
