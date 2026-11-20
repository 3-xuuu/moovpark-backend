package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.TalentEmployerRequests.TopUpRequest;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.TopUpResult;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.WalletLedgerRow;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.WalletView;
import com.moovpark.moovparkbackend.security.TalentEmployerPrincipal;
import com.moovpark.moovparkbackend.services.talent.TalentEmployerWalletService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Ví Moov Credits của Talent Lite (role TALENT_EMPLOYER, cùng chain bảo mật với TalentEmployerController). partnerId lấy từ
 * token. Cố ý không có endpoint hoàn / rút tiền: Credits trả trước, không hoàn.
 */
@RestController
@RequestMapping("/api/talent/employer/wallet")
@RequiredArgsConstructor
@Tag(name = "Talent Employer Wallet", description = "Talent Lite: Moov Credits (số dư, sổ, nạp)")
public class TalentEmployerWalletController {

    private final TalentEmployerWalletService walletService;

    @Operation(summary = "Số dư Credits, Credits sắp hết hạn, bảng giá và khoảng nạp")
    @GetMapping
    public ResponseEntity<WalletView> get(@AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(walletService.view(principal.partnerId()));
    }

    @Operation(summary = "Sổ Credits, mới nhất trước")
    @GetMapping("/ledger")
    public ResponseEntity<Page<WalletLedgerRow>> ledger(@RequestParam(defaultValue = "0") int page,
                                                        @RequestParam(defaultValue = "20") int size,
                                                        @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        // Chặn size để một request không kéo cả sổ.
        PageRequest paging = PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100)));
        return ResponseEntity.ok(walletService.ledger(principal.partnerId(), paging));
    }

    @Operation(summary = "Nạp Credits: trả URL checkout (VNPAY cho VN, PayPal nơi khác), quay về talent.moovpark.com/employer/wallet")
    @PostMapping("/top-up")
    public ResponseEntity<TopUpResult> topUp(@Valid @RequestBody TopUpRequest request,
                                             @AuthenticationPrincipal TalentEmployerPrincipal principal,
                                             HttpServletRequest httpRequest) {
        return ResponseEntity.ok(walletService.topUp(principal.partnerId(), request.credits(), clientIp(httpRequest)));
    }

    private static String clientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        return ip;
    }
}
