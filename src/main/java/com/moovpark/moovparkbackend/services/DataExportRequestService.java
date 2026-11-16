package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.DataExportRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.repositories.DataExportRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Xuất dữ liệu cá nhân dưới dạng yêu cầu có bản ghi và hạn tải (TC-C-17). Trước đây là tải trực tiếp, không để lại dấu vết
 * và không hết hạn. Nay mỗi lần xuất là một bản ghi; bản tải chỉ lấy được trong {@link #TTL_HOURS} giờ, sau đó phải yêu
 * cầu lại. Tải vẫn đòi đăng nhập đúng phụ huynh đã yêu cầu (liên kết không dùng một mình được).
 */
@Service
@RequiredArgsConstructor
public class DataExportRequestService {

    public static final int TTL_HOURS = 24;

    /** Liên kết đã quá hạn (410). */
    public static class ExpiredException extends org.springframework.web.server.ResponseStatusException {
        public ExpiredException(String message) { super(org.springframework.http.HttpStatus.GONE, message); }
    }

    private final DataExportRequestRepository repository;
    private final StudentDataExportService exportService;

    @Transactional
    public DataExportRequest create(Student student, Integer parentId, LocalDateTime now) {
        // Xuất toàn bộ dữ liệu của con là quyền của người giám hộ chính, không phải người giám hộ phụ.
        if (!parentId.equals(student.getParentId())) {
            throw new ForbiddenException("Only the primary guardian can export the child's data.");
        }
        return repository.save(DataExportRequest.builder()
                .studentId(student.getId()).requestedByParentId(parentId)
                .status(DataExportRequest.Status.READY).expiresAt(now.plusHours(TTL_HOURS)).build());
    }

    @Transactional(readOnly = true)
    public List<DataExportRequest> list(Integer studentId, Integer parentId) {
        return repository.findByStudentIdAndRequestedByParentIdOrderByCreatedAtDesc(studentId, parentId);
    }

    @Transactional(noRollbackFor = ExpiredException.class)
    public Map<String, Object> download(Integer requestId, Integer parentId, LocalDateTime now) {
        DataExportRequest r = repository.findById(requestId)
                .filter(x -> parentId.equals(x.getRequestedByParentId()))
                .orElseThrow(() -> new ResourceNotFoundException("Export request not found."));
        if (r.getStatus() == DataExportRequest.Status.EXPIRED || now.isAfter(r.getExpiresAt())) {
            r.setStatus(DataExportRequest.Status.EXPIRED);
            repository.save(r);
            throw new ExpiredException("This export link has expired. Request a new export.");
        }
        r.setDownloadedAt(now);
        repository.save(r);
        return exportService.export(r.getStudentId());
    }
}
