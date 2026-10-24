package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.PayrollRequests.AddItemRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.GeneratePeriodRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.SetCompensationRequest;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.CompensationView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.ItemView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.PayrollOverview;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.UpdateItemRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.SetWorkUnitsRequest;
import com.moovpark.moovparkbackend.dto.response.BulkImportResult;
import org.springframework.web.multipart.MultipartFile;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.DeductionRuleRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.PayoutRequest;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.DeductionRuleView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.DeductionRuleSuggestion;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.AuditView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.PeriodDetail;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.PeriodSummary;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.MyPeriod;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.Payslip;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.PayrollSubject;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;

import java.util.List;

/**
 * Payroll P1 — lương cứng theo hợp đồng có phiên bản + kỳ lương tháng (bảng
 * lương, không phải bảng tính: xem WHY ở migration payroll).
 *
 * <p>P4.10 (docs/ROLE_FUNCTION_MAP.md §11.13): mỗi ĐƠN VỊ trả lương chạy kỳ của mình — root,
 * hoặc chi nhánh được bật "Tự chạy bảng lương". Chi nhánh chốt → root duyệt → chi nhánh chi;
 * chi nhánh tắt công tắc thì nằm trong bảng lương của root như trước.</p>
 */
public interface PayrollService {

    // --- Hợp đồng lương ---

    /** Người ĐANG HOẠT ĐỘNG mà đơn vị của caller trả lương — danh sách chọn khi ký hợp đồng. */
    List<PayrollSubject> payrollSubjects(User caller);

    CompensationView setCompensation(User caller, SetCompensationRequest request);

    /**
     * Mở hợp đồng lương THEO BUỔI cho giáo viên vừa được tuyển (Hired), hiệu lực từ hôm nay. Ký với đơn vị TRẢ LƯƠNG buổi dạy:
     * chi nhánh của {@code teachingNodeId} nếu chi nhánh đó tự chạy lương, còn lại là trung tâm gốc (kỳ lương của trụ sở không
     * tính buổi của chi nhánh tự chạy lương). Không ghi đè: giáo viên đã có hợp đồng mở với đơn vị đó thì giữ nguyên (kế toán đổi ở
     * màn lương). Việc kiểm quyền người gọi do bên gọi lo (Hired chỉ chủ trung tâm được nhập mức lương), khác
     * {@link #setCompensation} yêu cầu quyền quản lý lương.
     *
     * @param teachingNodeId node nơi giáo viên sẽ dạy (lớp được giao, hoặc nơi đăng tin); null = trung tâm gốc
     * @return true nếu đã tạo hợp đồng mới, false nếu giáo viên đã có hợp đồng mở
     */
    boolean openTeacherContract(Integer rootId, Integer teacherId, java.math.BigDecimal ratePerSession, Integer teachingNodeId);

    List<CompensationView> compensationHistory(User caller, Integer staffId, PayrollSubjectType subjectType);

    /** Hợp đồng đang áp dụng của mọi staff trong tầm nhìn của caller. */
    List<CompensationView> currentCompensations(User caller);

    // --- Kỳ lương ---

    List<PeriodSummary> listPeriods(User caller);

    /** % hoa hồng tái tục đang áp dụng cho cả cây tenant (0 = tắt). */
    java.math.BigDecimal renewalCommissionPercent(User caller);

    /** Đặt % hoa hồng tái tục. Chỉ ảnh hưởng kỳ sinh SAU đó — dòng cũ giữ snapshot riêng. */
    java.math.BigDecimal setRenewalCommissionPercent(User caller, java.math.BigDecimal percent);

    /** Tạo kỳ (nếu chưa có) + sinh dòng BASE cho mọi staff active có hợp đồng — idempotent. */
    PeriodDetail generatePeriod(User caller, GeneratePeriodRequest request);

    PeriodDetail periodDetail(User caller, Integer periodId);
    PeriodDetail periodDetail(User caller, Integer periodId, Integer branchId);

    ItemView addItem(User caller, Integer periodId, AddItemRequest request);

    /** Sửa dòng nhập tay — chỉ khi kỳ DRAFT, không đụng BASE/dòng sinh tự động. */
    ItemView updateItem(User caller, Integer periodId, Integer itemId, UpdateItemRequest request);

    PeriodDetail setWorkUnits(User caller, Integer periodId, SetWorkUnitsRequest request);

    /**
     * Nhập hàng loạt phụ cấp/thưởng/trừ từ Excel (Tên | Loại | Số tiền | Nhãn | Ghi chú).
     * {@code commit=false} chỉ preview. Khớp người theo tên (không phân biệt hoa/thường).
     */
    BulkImportResult importItems(User caller, Integer periodId, MultipartFile file, boolean commit);

    /** File mẫu cho importItems. */
    byte[] importTemplateXlsx();

    /** Bảng lương kỳ dạng xlsx cho kế toán (1 dòng/người, cột theo loại + thực nhận). */
    byte[] exportPeriodXlsx(User caller, Integer periodId);

    /** Card dashboard: kỳ tháng hiện tại + việc đang chờ. */
    PayrollOverview overview(User caller);

    /** Chi phí lương 6 tháng gần nhất của chi nhánh người gọi (chủ / kế toán chi nhánh). */
    com.moovpark.moovparkbackend.dto.response.PayrollResponses.BranchPayrollCost branchCost(User caller);

    // --- Chi trả từng người (kỳ APPROVED) ---
    PeriodDetail recordPayout(User caller, Integer periodId, PayoutRequest request);

    // --- Quy tắc khấu trừ ---
    List<DeductionRuleView> listDeductionRules(User caller);
    DeductionRuleView createDeductionRule(User caller, DeductionRuleRequest request);
    DeductionRuleView updateDeductionRule(User caller, Integer ruleId, DeductionRuleRequest request);
    void deleteDeductionRule(User caller, Integer ruleId);
    /** Gợi ý theo country của tenant (VN/SG/MY/TH/ID). Không lưu gì. */
    List<DeductionRuleSuggestion> suggestDeductionRules(User caller);

    // --- Audit ---
    List<AuditView> periodAudit(User caller, Integer periodId);

    void removeItem(User caller, Integer periodId, Integer itemId);

    PeriodDetail lockPeriod(User caller, Integer periodId);

    PeriodDetail approvePeriod(User caller, Integer periodId);

    PeriodDetail markPaid(User caller, Integer periodId);

    // --- Payslip ---

    /**
     * Các kỳ mà chính người đang đăng nhập được xem phiếu (đã duyệt chi trở đi).
     *
     * <p>WHY cần endpoint riêng thay vì dùng {@link #listPeriods}: danh sách kỳ của
     * quản lý mang tổng chi toàn trung tâm. Không có đường này thì người nhận lương
     * không biết periodId nào tồn tại để mà gọi phiếu của mình.</p>
     */
    List<MyPeriod> myPeriods(User caller);

    Payslip myPayslip(User caller, Integer periodId);

    Payslip staffPayslip(User caller, Integer periodId, Integer staffId, PayrollSubjectType subjectType);

    byte[] payslipPdf(User caller, Integer periodId, Integer staffId, PayrollSubjectType subjectType, String lang);

    /** Phần lương đã kiếm trong tháng của giáo viên trả theo buổi đang đăng nhập và phần còn xin nhận trước được. */
    com.moovpark.moovparkbackend.dto.response.PayrollResponses.MyAdvance myAdvance(User caller);

    /** Giáo viên xin nhận trước; {@code amount} null = toàn bộ phần còn xin được. Trung tâm tự chuyển khoản. */
    com.moovpark.moovparkbackend.dto.response.PayrollResponses.MyAdvance requestAdvance(User caller, java.math.BigDecimal amount);

    /** Yêu cầu ứng lương thuộc các đơn vị người gọi quản lương. */
    List<com.moovpark.moovparkbackend.dto.response.PayrollResponses.AdvanceView> listAdvances(User caller);

    /** Ghi nhận đã chuyển khoản ({@code paid}) hoặc từ chối một yêu cầu đang chờ. */
    com.moovpark.moovparkbackend.dto.response.PayrollResponses.AdvanceView decideAdvance(User caller, Integer advanceId,
                                                                                         boolean paid, String note);
}
