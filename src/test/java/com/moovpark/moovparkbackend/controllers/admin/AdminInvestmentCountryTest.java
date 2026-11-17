package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.repositories.InvestmentJourneyRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** TC-J-059: đổi quốc gia của hồ sơ chưa gán sales không được 500 (Map.of không nhận null). */
@ExtendWith(MockitoExtension.class)
class AdminInvestmentCountryTest {

    @Mock InvestmentRepository investmentRepository;
    @Mock InvestmentJourneyRepository journeyRepository;
    @InjectMocks AdminInvestmentController controller;

    @Test
    @DisplayName("Hồ sơ chưa gán sales → 200, assignedSalesId null")
    void countryChangeWithoutAssignedSales() {
        Investment investment = new Investment();
        investment.setAssignedSalesId(null);
        when(investmentRepository.findById(62)).thenReturn(Optional.of(investment));
        when(investmentRepository.save(any(Investment.class))).thenAnswer(i -> i.getArgument(0));

        ResponseEntity<?> response = controller.updateCountry(
                62, new AdminInvestmentController.UpdateCountryRequest("vn", false), null);

        assertEquals(200, response.getStatusCode().value());
        Map<?, ?> body = (Map<?, ?>) response.getBody();
        assertEquals("VN", body.get("country"));
        assertNull(body.get("assignedSalesId"));
    }
}
