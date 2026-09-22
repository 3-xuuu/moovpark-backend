package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.GenerateMoovPassRequest;
import com.moovpark.moovparkbackend.dto.request.TopUpSessionsRequest;
import com.moovpark.moovparkbackend.dto.response.MoovPassKeyResponses;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

/** Partner-side MoovPass key management — separate from staff-side MoovPassService. */
public interface MoovPassKeyService {

    /**
     * Auto-issue N session pass khi RegistrationRequest CONFIRMED.
     * <p>
     * <b>WHY tách thành method riêng thay vì gọi {@link #generateKeys}:</b>
     *  - {@code generateKeys} có guard {@code guardKeyConfigExists} — bundled
     *    pass KHÔNG phụ thuộc giá CenterKeyConfig (đã miễn phí), không nên
     *    bị chặn nếu center chưa cấu hình giá session pass.
     *  - Bundled pass có invariant riêng (source, issuePrice=0, FK registration)
     *    được enforce ở factory {@code MoovPassKey.bundledForRegistration}.
     *  - Logic resolve số buổi (từ class_schedules) chỉ áp dụng cho bundled.
     * <p>
     * Idempotent: nếu registration đã có bundled pass thì trả về list rỗng,
     * không re-issue.
     *
     * @param registration registration ở trạng thái CONFIRMED (caller assert)
     * @param sessionsOverride số buổi do admin nhập lúc confirm (linh hoạt theo
     *        từng HS). Null/≤0 → tự resolve theo lớp (numberOfSessions →
     *        đếm schedule → config → 10).
     * @return số pass đã issue (rỗng nếu đã issue trước đó)
     */
    List<Integer> issueBundledForRegistration(RegistrationRequest registration, Integer sessionsOverride);

    /**
     * Nạp thêm buổi vào 1 thẻ Session Pass hiện có (top-up) — cộng vào thẻ cũ,
     * không phát hành thẻ mới. Nếu {@code amount > 0} → ghi nhận doanh thu.
     *
     * @param keyId             id thẻ cần nạp
     * @param additionalSessions số buổi cộng thêm (> 0)
     * @param amount            số tiền thu (nullable → không ghi doanh thu)
     * @param note              ghi chú (vd "Học sinh đăng ký thêm 5 buổi")
     * @param bankAccountIndex  index tài khoản nhận tiền (trong list ROOT) — snapshot vào note
     * @param partnerId         partner của caller (authz center-aware)
     *
     * Invoice fields trong request (invoiceRequested/companyName/taxCode/...) — khi
     * invoiceRequested=true, tạo Invoice record gắn với moovPassKeyId.
     */
    /**
     * @param caller user nạp — ghi Invoice.confirmedBy khi có thu tiền (đợt A). ROLE-AUDIT
     *               P0-10 (Đợt D): đổi từ {@code Integer staffUserId} sang {@code User} vì
     *               cần resolve caller có phải chủ trường không (trần buổi miễn phí/giảm
     *               giá chỉ áp cho nhân viên).
     */
    void topUpSessions(Integer keyId, TopUpSessionsRequest request, Integer partnerId, User caller);

    /**
     * Revoke toàn bộ bundled pass CHƯA SCAN của 1 registration.
     * <p>
     * <b>WHY chỉ revoke pass chưa scan?</b> Pass đã quét = student đã sử dụng
     * dịch vụ thực tế (đã vào lớp). Ghi đè lịch sử = sai về mặt audit + sai
     * cho báo cáo "đã sử dụng X buổi". Pass đã scan giữ nguyên, chỉ ngăn
     * các pass tương lai còn lại.
     *
     * @return số pass bị revoke (0 nếu không có pass chưa scan)
     */
    int revokeBundledForRegistration(Integer registrationRequestId, String reason);

    /** Center-aware: CENTER sees all keys under hierarchy, PARTNER sees own. */
    List<MoovPassKeyResponses.KeySummary> listKeys(Integer partnerId);

    /**
     * Server-side paginated list — center-aware scope + search/status/category filter.
     * @param search   keyword (key_code/student/parent/class); null/blank = bo qua.
     * @param status   unused|used|expired|revoked; null/blank/ALL = tat ca.
     * @param category "1" = Entry (passCategory=1), "2"/"3" = passType; null/ALL = tat ca.
     */
    Page<MoovPassKeyResponses.KeySummary> searchKeys(
            Integer partnerId, String search, String status, String category, Pageable pageable);

    /** KPI counts cho card thong ke (toan scope, khong phan trang). */
    MoovPassKeyResponses.KeyStats getKeyStats(Integer partnerId);

    MoovPassKeyResponses.GenerateFormData getGenerateFormData(Integer partnerId);

    MoovPassKeyResponses.GenerateResult generateKeys(GenerateMoovPassRequest request, Integer partnerId);

    MoovPassKeyResponses.PrintKeyData getPrintKey(Integer keyId, Integer partnerId);

    List<MoovPassKeyResponses.PrintKeyData> getPrintKeys(List<Integer> keyIds, Integer partnerId);
}
