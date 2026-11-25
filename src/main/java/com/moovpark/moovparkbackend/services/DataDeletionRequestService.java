package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.DataDeletionRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * DataDeletionRequestService — "Right to be Forgotten" cho học sinh.
 * Xem WHY phạm vi (chỉ Student, không phải toàn bộ tài khoản Parent) và
 * trạng thái (không có APPROVED trung gian) ở migration V20260905_03.
 */
public interface DataDeletionRequestService {

    /**
     * Phụ huynh gửi yêu cầu xoá dữ liệu cho 1 con — verify studentId thuộc
     * đúng parent của {@code parentUserId} trước khi tạo.
     *
     * @throws com.moovpark.moovparkbackend.exceptions.ForbiddenException học sinh không thuộc parent này
     * @throws com.moovpark.moovparkbackend.exceptions.BusinessException đã có request PENDING cho học sinh này
     */
    DataDeletionRequest submit(Integer parentUserId, Integer studentId, String reason);

    /**
     * Phụ huynh rút yêu cầu của chính mình khi còn PENDING (TC-C-17). Không đụng dữ liệu học viên.
     *
     * @throws com.moovpark.moovparkbackend.exceptions.ForbiddenException yêu cầu không phải của phụ huynh này
     * @throws com.moovpark.moovparkbackend.exceptions.BusinessException yêu cầu không còn PENDING
     */
    DataDeletionRequest cancel(Integer parentUserId, Integer requestId);

    /** Lịch sử yêu cầu của chính phụ huynh (mọi trạng thái). */
    List<DataDeletionRequest> listForParent(Integer parentUserId);

    /** CENTER/COMPLEX xem hàng đợi của tenant mình, lọc theo trạng thái nếu truyền vào. */
    Page<DataDeletionRequest> listForTenant(Integer rootTenantId, String statusFilter, Pageable pageable);

    /**
     * Duyệt: ẨN DANH HOÁ NGAY học sinh (xoá tên/CCCD/mô tả, giữ dữ liệu tài
     * chính/điểm danh để đối soát pháp lý) rồi đóng request COMPLETED, cùng 1
     * transaction. Xem WHY giữ lại dữ liệu tài chính ở
     * {@link com.moovpark.moovparkbackend.services.impl.DataDeletionRequestServiceImpl#approveAndAnonymize}.
     *
     * @param acknowledgeOpenCharges mặc định false: còn khoản thu DUE thì từ chối (errorCode OPEN_CHARGES_REQUIRE_CONFIRMATION,
     *                               kèm openCharges[currencyCode,count,total]); true = admin đã xác nhận bỏ qua
     * @throws com.moovpark.moovparkbackend.exceptions.ForbiddenException request không thuộc tenant caller
     * @throws com.moovpark.moovparkbackend.exceptions.BusinessException request không còn ở trạng thái PENDING
     */
    DataDeletionRequest approveAndAnonymize(Integer requestId, Integer callerRootTenantId, Integer adminUserId, String note,
                                         boolean acknowledgeOpenCharges);

    /** Từ chối — request quay lại phụ huynh nguyên trạng, không đụng dữ liệu học sinh. */
    DataDeletionRequest reject(Integer requestId, Integer callerRootTenantId, Integer adminUserId, String note);
}
