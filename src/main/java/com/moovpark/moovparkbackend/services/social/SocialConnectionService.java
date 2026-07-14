package com.moovpark.moovparkbackend.services.social;

import com.moovpark.moovparkbackend.dto.request.SocialRequests.ConnectRequest;
import com.moovpark.moovparkbackend.dto.response.SocialResponses.ConnectUrlResponse;
import com.moovpark.moovparkbackend.dto.response.SocialResponses.ConnectionResponse;
import com.moovpark.moovparkbackend.dto.response.SocialResponses.PageOption;
import com.moovpark.moovparkbackend.models.User;

import java.util.List;

/**
 * Kết nối Page Facebook / Instagram của trung tâm để hứng lead (Lead Ads).
 *
 * <p>Chỉ CHỦ TRUNG TÂM (root owner) quản kết nối — giống webhook intake token: một
 * Page thuộc về cả trường, chi nhánh không được tự gắn/gỡ. Lead vẫn có thể định
 * tuyến về một chi nhánh qua {@code branchId} lúc kết nối.</p>
 */
public interface SocialConnectionService {

    /** URL mở hộp thoại đăng nhập Facebook. Root owner. */
    ConnectUrlResponse getConnectUrl(User user);

    /**
     * Đổi authorization code → liệt kê các Page người dùng quản lý để họ chọn.
     * CHƯA lưu gì; mỗi Page kèm token đã mã hoá để bước {@link #connect} dùng lại.
     */
    List<PageOption> handleCallback(User user, String code);

    /** Chốt kết nối một Page: subscribe webhook leadgen + lưu. Root owner. */
    ConnectionResponse connect(User user, ConnectRequest request);

    /** Các Page đã kết nối trong cả cây tenant. Root owner. */
    List<ConnectionResponse> listConnections(User user);

    /** Ngắt kết nối: gỡ subscribe ở Meta + xoá bản ghi. Root owner. */
    void disconnect(User user, Integer id);
}
