package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.PeriodReportRequests.CreatePeriodReportRequest;
import com.moovpark.moovparkbackend.dto.request.PeriodReportRequests.GridRowInput;
import com.moovpark.moovparkbackend.dto.request.PeriodReportRequests.UpdatePeriodReportRequest;
import com.moovpark.moovparkbackend.dto.response.PeriodReportResponses.GridResult;
import com.moovpark.moovparkbackend.dto.response.PeriodReportResponses.GridRow;
import com.moovpark.moovparkbackend.dto.response.PeriodReportResponses.GridRowResult;
import com.moovpark.moovparkbackend.dto.response.PeriodReportResponses.PeriodReportDetail;
import com.moovpark.moovparkbackend.dto.response.PeriodReportResponses.ReportGrid;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.enums.ReportStatus;
import com.moovpark.moovparkbackend.services.PeriodReportService.ReportActor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Lưu và nộp cả lớp từ lưới chấm (docs/HOC_BA_DIEN_TU_PLAN.md H4, §3.6). Cố ý KHÔNG {@code @Transactional}: mỗi dòng gọi
 * {@link PeriodReportService} (đã có transaction riêng từng thao tác) nên một học viên sai điểm không làm mất việc của cả lớp —
 * dòng lỗi được báo lại kèm mã, các dòng còn lại vẫn lưu.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PeriodReportGridService {

    private final PeriodReportService reportService;

    /** Lưu từng dòng: chưa có phiếu thì tạo nháp (nếu dòng có điểm hoặc nhận xét), có rồi thì sửa. */
    public GridResult save(Integer periodId, Integer classId, List<GridRowInput> inputs, ReportActor actor) {
        Map<Integer, GridRow> current = rowsByStudent(reportService.grid(periodId, classId, actor));
        List<GridRowResult> results = new ArrayList<>();
        for (GridRowInput input : inputs) {
            GridRow row = current.get(input.studentId());
            if (row == null) {
                results.add(failure(input.studentId(), null, null, "NOT_IN_CLASS", "The student is not in this class."));
                continue;
            }
            boolean empty = (input.entries() == null || input.entries().isEmpty())
                    && (input.comment() == null || input.comment().isBlank())
                    && (input.subjectComments() == null || input.subjectComments().isEmpty());
            if (row.reportId() == null && empty) {
                results.add(new GridRowResult(row.studentId(), null, null, null, null, null));
                continue;
            }
            try {
                PeriodReportDetail saved = row.reportId() == null
                        ? reportService.create(new CreatePeriodReportRequest(periodId, classId, input.studentId(), null, null,
                                null, input.comment(), null, input.aiDraftComment(), input.aiStrengths(), input.aiImprovements(),
                                input.aiNextSteps(), input.entries(), input.subjectComments()), actor)
                        : reportService.update(row.reportId(), new UpdatePeriodReportRequest(null, null, input.comment(), null,
                                input.aiDraftComment(), input.aiStrengths(), input.aiImprovements(), input.aiNextSteps(),
                                input.entries(), null, input.subjectComments()), actor);
                results.add(new GridRowResult(row.studentId(), saved.summary().id(), saved.summary().status(), saved.calc(), null, null));
            } catch (RuntimeException ex) {
                results.add(failureOf(row, ex));
            }
        }
        return summarize(results);
    }

    /** Nộp những phiếu đang sửa được; phiếu còn thiếu điểm bắt buộc bị từ chối riêng (REPORT_INCOMPLETE), phiếu khác vẫn nộp. */
    public GridResult submit(Integer periodId, Integer classId, List<Integer> studentIds, ReportActor actor) {
        return submit(periodId, classId, studentIds, actor, null);
    }

    /** {@code ink}: một nét ký tay dùng chung cho mọi phiếu được nộp trong lượt này. */
    public GridResult submit(Integer periodId, Integer classId, List<Integer> studentIds, ReportActor actor,
                             com.moovpark.moovparkbackend.assessment.SignatureInk ink) {
        Set<Integer> wanted = studentIds == null ? null : Set.copyOf(studentIds);
        List<GridRowResult> results = new ArrayList<>();
        for (GridRow row : reportService.grid(periodId, classId, actor).rows()) {
            if (row.reportId() == null || !row.editable()) continue;
            if (wanted != null && !wanted.contains(row.studentId())) continue;
            try {
                PeriodReportDetail submitted = reportService.submit(row.reportId(), actor, ink);
                results.add(new GridRowResult(row.studentId(), row.reportId(), submitted.summary().status(), submitted.calc(), null, null));
            } catch (RuntimeException ex) {
                results.add(failureOf(row, ex));
            }
        }
        return summarize(results);
    }

    private static Map<Integer, GridRow> rowsByStudent(ReportGrid grid) {
        return grid.rows().stream().collect(Collectors.toMap(GridRow::studentId, r -> r, (a, b) -> a, HashMap::new));
    }

    private static GridRowResult failureOf(GridRow row, RuntimeException ex) {
        String code = ex instanceof BusinessException be ? be.getErrorCode()
                : ex instanceof ForbiddenException ? "FORBIDDEN"
                : ex instanceof ResourceNotFoundException ? "NOT_FOUND"
                : ex instanceof IllegalStateException ? "CONFLICT" : "ERROR";
        if ("ERROR".equals(code)) log.warn("Grid row failed: student={}, report={}", row.studentId(), row.reportId(), ex);
        return failure(row.studentId(), row.reportId(), row.status(), code, ex.getMessage());
    }

    private static GridRowResult failure(Integer studentId, Integer reportId, ReportStatus status, String code, String message) {
        return new GridRowResult(studentId, reportId, status, null, code, message);
    }

    private static GridResult summarize(List<GridRowResult> results) {
        int failed = (int) results.stream().filter(r -> r.error() != null).count();
        return new GridResult(results, results.size() - failed, failed);
    }
}
