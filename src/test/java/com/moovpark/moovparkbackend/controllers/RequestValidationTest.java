package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.controllers.portal.PortalContractController;
import com.moovpark.moovparkbackend.repositories.ContractNegotiationRequestRepository;
import com.moovpark.moovparkbackend.services.PartnerService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Body rỗng phải ra 400, không rơi xuống DB/NPE rồi thành 500 (TC-J-228, TC-J-196). */
class RequestValidationTest {

    @Test
    @DisplayName("TC-J-228: negotiate với {} → 400, không lưu")
    void negotiateEmptyBodyIs400() throws Exception {
        ContractNegotiationRequestRepository negotiationRepository = mock(ContractNegotiationRequestRepository.class);
        PortalContractController controller = new PortalContractController(
                null, null, null, negotiationRepository, null, null, null, null, null, null, null);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(controller).build();

        mvc.perform(post("/api/portal/contract/negotiate")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        verify(negotiationRepository, never()).save(any());
    }

    @Test
    @DisplayName("TC-J-196: tạo complex với {} → 400, không gọi service")
    void createComplexEmptyBodyIs400() throws Exception {
        PartnerService partnerService = mock(PartnerService.class);
        PartnerController controller = new PartnerController(
                partnerService, null, null, null, null, null, null);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(controller).build();

        mvc.perform(post("/api/partners/admin/complexes")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        verify(partnerService, never()).createComplex(any());
    }
}
