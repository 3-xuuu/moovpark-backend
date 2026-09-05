package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.services.portal.PortalRoiService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/portal/roi")
@RequiredArgsConstructor
public class PortalRoiController {
    private final InvestmentRepository investmentRepository;
    private final PortalRoiService service;

    @GetMapping("/assumptions")
    public List<PortalRoiService.AssumptionResponse> assumptions() { return service.assumptions(current()); }

    @PostMapping("/calculate")
    public PortalRoiService.CalculationResponse calculate(@RequestBody PortalRoiService.CalculateRequest request) {
        return service.calculate(current(), request);
    }

    @PostMapping("/scenarios")
    public ResponseEntity<PortalRoiService.ScenarioResponse> save(@RequestBody PortalRoiService.CalculateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.save(current(), request));
    }

    @GetMapping("/scenarios")
    public List<PortalRoiService.ScenarioResponse> list() { return service.list(current()); }

    @GetMapping("/scenarios/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id, @RequestParam(required = false) String lang) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("MoovPark_ROI_" + id + ".pdf").build().toString())
                .body(service.renderPdf(current(), id, lang));
    }

    private Investment current() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return investmentRepository.findByEmail(email).orElseThrow(() -> new IllegalStateException("Investor not found"));
    }
}
