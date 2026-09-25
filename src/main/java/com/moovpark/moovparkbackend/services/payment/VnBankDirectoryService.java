package com.moovpark.moovparkbackend.services.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.config.CacheConfig;
import com.moovpark.moovparkbackend.dto.response.VnBankResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * VnBankDirectoryService — danh sách ngân hàng VN hỗ trợ VietQR, nguồn từ API
 * công khai VietQR.io (api.vietqr.io/v2/banks — KHÔNG cần API key). Dùng cho
 * dropdown chọn ngân hàng ở FE khi tạo/sửa BankAccount, để lấy đúng `bin` cần
 * cho {@link VietQrService} (BankAccount.bankName hiện free-text, không tự suy
 * ra được mã ngân hàng chuẩn — xem VietQrService javadoc).
 *
 * Spec đã xác minh trực tiếp bằng curl thật vào API (2026-08-16), KHÔNG suy
 * đoán từ trí nhớ:
 *   GET https://api.vietqr.io/v2/banks → {"code":"00","data":[{...}, ...]}
 *   mỗi bank có: id, name, code, bin, shortName, logo, transferSupported (0/1),
 *   lookupSupported, short_name, support, isTransfer, swift_code.
 *
 * WHY parse qua JsonNode thay vì record typed (deserialize thẳng)?
 * -> Mirror MetaGraphClient.getJson() — convention sẵn có trong repo cho mọi
 *    lệnh gọi REST API bên thứ 3. JsonNode + .path().asText(default) chịu được
 *    field thừa/thiếu từ API ngoài (schema họ đổi không báo trước) mà không
 *    ném lỗi deserialize cứng như record — chỉ mất field đó, không sập cả list.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class VnBankDirectoryService {

    private static final String BANKS_API_URL = "https://api.vietqr.io/v2/banks";

    private final RestTemplate restTemplate;

    /**
     * @return danh sách ngân hàng CÓ hỗ trợ nhận chuyển khoản qua VietQR
     *         (transferSupported=1) — ngân hàng không hỗ trợ transfer không có
     *         ý nghĩa trong dropdown "chọn STK nhận tiền".
     */
    @Cacheable(CacheConfig.VN_BANKS)
    public List<VnBankResponse> listBanks() {
        log.info("Fetching VN bank list from VietQR API (cache miss)");
        JsonNode body = restTemplate.getForObject(BANKS_API_URL, JsonNode.class);
        if (body == null || !body.has("data")) {
            throw new IllegalStateException("VietQR bank list API returned an empty/invalid response");
        }

        List<VnBankResponse> result = new ArrayList<>();
        for (JsonNode bank : body.path("data")) {
            if (bank.path("transferSupported").asInt(0) != 1) continue;
            result.add(new VnBankResponse(
                    bank.path("bin").asText(null),
                    bank.path("code").asText(null),
                    bank.path("name").asText(null),
                    bank.path("shortName").asText(null),
                    bank.path("logo").asText(null)
            ));
        }
        log.info("VN bank list loaded: {} bank(s) hỗ trợ transfer / {} tổng", result.size(), body.path("data").size());
        // Sort theo shortName — API trả thứ tự nội bộ (không alphabet), FE dùng
        // native <select> nên sort sẵn ở đây giúp gõ-nhảy-chữ-cái hoạt động đúng.
        result.sort(java.util.Comparator.comparing(
                VnBankResponse::shortName, java.util.Comparator.nullsLast(String::compareTo)));
        return result;
    }
}
