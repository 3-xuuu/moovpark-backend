package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.services.master.MasterFranchiseService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Master xem khu vực, điểm và khoản được chia của chính mình. 204 nếu tài khoản không phải Master. */
@RestController
@RequestMapping("/api/portal/master-franchise")
@RequiredArgsConstructor
public class PortalMasterFranchiseController {

    private final InvestmentRepository investments;
    private final MasterFranchiseService service;

    @GetMapping
    public ResponseEntity<MasterFranchiseService.View> mine() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        Investment investor = investments.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Investor not found"));
        MasterFranchiseService.View view = service.forInvestor(investor.getId());
        return view == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(view);
    }
}
