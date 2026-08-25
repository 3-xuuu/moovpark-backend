package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.PayrollRequests.AddItemRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.GeneratePeriodRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.SetCompensationRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.BranchProposalRequest;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.CompensationView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.ItemView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.PeriodDetail;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.PeriodSummary;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.Payslip;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.BranchProposalView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.BranchPayrollStaff;
import com.moovpark.moovparkbackend.models.User;

import java.util.List;

/**
 * Payroll P1 — lương cứng theo hợp đồng có phiên bản + kỳ lương tháng (bảng
 * lương, không phải bảng tính: xem WHY ở migration payroll). Chỉ ROOT tạo/
 * khoá/duyệt/chi kỳ lương — nhân sự chi nhánh vẫn nằm trong bảng lương chung
 * của root (mirror KpiService leaderboard root-scope).
 */
public interface PayrollService {

    // --- Hợp đồng lương ---

    CompensationView setCompensation(User caller, SetCompensationRequest request);

    List<CompensationView> compensationHistory(User caller, Integer staffId);

    /** Hợp đồng đang áp dụng của mọi staff trong tầm nhìn của caller. */
    List<CompensationView> currentCompensations(User caller);

    // --- Kỳ lương ---

    List<PeriodSummary> listPeriods(User caller);

    /** Tạo kỳ (nếu chưa có) + sinh dòng BASE cho mọi staff active có hợp đồng — idempotent. */
    PeriodDetail generatePeriod(User caller, GeneratePeriodRequest request);

    PeriodDetail periodDetail(User caller, Integer periodId);

    ItemView addItem(User caller, Integer periodId, AddItemRequest request);

    void removeItem(User caller, Integer periodId, Integer itemId);

    PeriodDetail lockPeriod(User caller, Integer periodId);

    PeriodDetail approvePeriod(User caller, Integer periodId);

    PeriodDetail markPaid(User caller, Integer periodId);

    // --- Payslip ---

    Payslip myPayslip(User caller, Integer periodId);

    Payslip staffPayslip(User caller, Integer periodId, Integer staffId);

    byte[] payslipPdf(User caller, Integer periodId, Integer staffId, String lang);

    BranchProposalView submitBranchProposal(User caller, BranchProposalRequest request);
    List<BranchProposalView> myBranchProposals(User caller);
    List<BranchProposalView> pendingBranchProposals(User caller);
    void reviewBranchProposal(User caller, Integer proposalId, boolean approve);
    List<BranchPayrollStaff> branchPayrollStaff(User caller);
}
