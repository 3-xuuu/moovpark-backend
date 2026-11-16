package com.moovpark.moovparkbackend.services.social;

import com.moovpark.moovparkbackend.dto.request.SocialRequests.ConnectRequest;
import com.moovpark.moovparkbackend.dto.response.SocialResponses.ConnectUrlResponse;
import com.moovpark.moovparkbackend.dto.response.SocialResponses.ConnectionResponse;
import com.moovpark.moovparkbackend.dto.response.SocialResponses.PageOption;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.integration.meta.MetaGraphClient;
import com.moovpark.moovparkbackend.integration.meta.MetaGraphClient.Page;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.SocialConnection;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.SocialProvider;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.SocialConnectionRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.utils.TokenCipher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Xem hợp đồng ở {@link SocialConnectionService}.
 *
 * <p>Bảo mật kết nối dựa trên hai điều: (1) chỉ root owner gọi được; (2) Page Access
 * Token chỉ tồn tại ở dạng mã hoá — kể cả blob FE cầm giữa hai bước cũng không giải
 * mã được. Một Page chỉ gắn vào đúng một trung tâm (page_id UNIQUE) để chống một
 * trường cướp lead của trường khác.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SocialConnectionServiceImpl implements SocialConnectionService {

    /** Field webhook cần cho luồng Lead Ads. Thêm messenger/instagram khi làm inbox DM. */
    private static final String LEADGEN_FIELDS = "leadgen";

    private final SocialConnectionRepository connectionRepository;
    private final PartnerRepository partnerRepository;
    private final CallerContextService callerContextService;
    private final MetaGraphClient meta;
    private final TokenCipher cipher;

    @Override
    @Transactional(readOnly = true)
    public ConnectUrlResponse getConnectUrl(User user) {
        Partner root = rootOwnerPartner(user);
        if (!meta.isConfigured()) {
            return ConnectUrlResponse.builder().configured(false).url(null).build();
        }
        // State mang rootId để callback biết trung tâm nào; callback vẫn xác thực bằng
        // JWT nên đây chỉ là mối buộc phụ, không phải rào chắn chính.
        String state = "mp_" + root.getId();
        return ConnectUrlResponse.builder()
                .configured(true)
                .url(meta.buildLoginUrl(state))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PageOption> handleCallback(User user, String code) {
        rootOwnerPartner(user); // gate
        List<Page> pages;
        try {
            String userToken = meta.exchangeCodeForUserToken(code);
            // Đổi sang token dài hạn TRƯỚC khi lấy Page token: Page token thừa hưởng thời
            // hạn của user token, token ngắn hạn cho ra Page token cũng ngắn hạn.
            String longLived = meta.exchangeForLongLivedUserToken(userToken);
            pages = meta.listManagedPages(longLived);
        } catch (org.springframework.web.client.HttpClientErrorException ex) {
            // Graph trả 4xx = mã OAuth sai/hết hạn/đã dùng. Lỗi của người gọi, không phải lỗi máy chủ; không đưa
            // nội dung phản hồi thô của Graph ra client.
            log.warn("Meta rejected the OAuth code: status={}", ex.getStatusCode().value());
            throw new BusinessException("Meta did not accept this authorization code. Reconnect and try again.");
        }
        return pages.stream().map(p -> PageOption.builder()
                .pageId(p.id())
                .pageName(p.name())
                .igLinked(p.igAccountId() != null)
                .igAccountId(p.igAccountId())
                .igUsername(p.igUsername())
                // Mã hoá Page token để FE cầm tạm — không lộ credential ra client.
                .encryptedToken(cipher.encrypt(p.accessToken()))
                .build())
                .toList();
    }

    @Override
    @Transactional
    public ConnectionResponse connect(User user, ConnectRequest request) {
        Partner root = rootOwnerPartner(user);

        Integer targetPartnerId = resolveTarget(root, request.branchId());

        // Page token thật chỉ hiện ở đây (giải mã blob FE gửi lại) để gọi subscribe.
        String pageToken = cipher.decrypt(request.encryptedToken());

        // Một Page chỉ thuộc một trung tâm. Nếu Page đã gắn nơi khác → chặn; nếu đã gắn
        // chính node này → cập nhật (kết nối lại sau khi token hỏng).
        SocialConnection conn = connectionRepository.findByPageId(request.pageId())
                .orElseGet(SocialConnection::new);
        if (conn.getId() != null && !belongsToTree(conn.getPartnerId(), root.getId())) {
            throw new BusinessException("This page is already connected by another center.");
        }

        // Bật webhook leadgen cho Page. Cú này cần quyền leads_retrieval — quyền Meta
        // CHỈ cấp sau App Review + Business Verification, KHÔNG có ở Standard Access.
        // Trước khi được duyệt, subscribe sẽ 403; nhưng Page + token vẫn hợp lệ, nên ta
        // LƯU kết nối ở trạng thái PENDING_PERMISSION thay vì rollback cả luồng (500).
        // Người dùng thấy "chờ Meta duyệt" thay vì lỗi vỡ; kết nối lại sau khi duyệt sẽ
        // subscribe thành công và tự lên ACTIVE.
        SocialConnection.Status status = SocialConnection.Status.ACTIVE;
        String lastError = null;
        try {
            meta.subscribePage(request.pageId(), pageToken, LEADGEN_FIELDS);
        } catch (Exception e) {
            status = SocialConnection.Status.PENDING_PERMISSION;
            lastError = truncate(e.getMessage());
            log.warn("Social: subscribe leadgen page {} chưa được (lưu PENDING): {}",
                    request.pageId(), e.getMessage());
        }

        conn.setPartnerId(targetPartnerId);
        conn.setProvider(SocialProvider.FACEBOOK); // Page FB; IG hứng qua cùng Page nếu có
        conn.setPageId(request.pageId());
        conn.setPageName(request.pageName());
        conn.setIgAccountId(request.igAccountId());
        conn.setPageAccessToken(request.encryptedToken()); // đã là ciphertext, lưu nguyên
        conn.setSubscribedFields(LEADGEN_FIELDS);
        conn.setStatus(status);
        conn.setLastError(lastError);
        connectionRepository.save(conn);

        log.info("Social: connected page {} → partner {} (status={})",
                request.pageId(), targetPartnerId, status);
        return toResponse(conn, request.igUsername());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConnectionResponse> listConnections(User user) {
        Partner root = rootOwnerPartner(user);
        List<Integer> scope = treeIds(root.getId());
        return connectionRepository.findByPartnerIdIn(scope).stream()
                .map(c -> toResponse(c, null))
                .toList();
    }

    @Override
    @Transactional
    public void disconnect(User user, Integer id) {
        Partner root = rootOwnerPartner(user);
        SocialConnection conn = connectionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Connection does not exist: " + id));
        if (!belongsToTree(conn.getPartnerId(), root.getId())) {
            throw new ForbiddenException("The connection does not belong to your center.");
        }
        try {
            meta.unsubscribePage(conn.getPageId(), cipher.decrypt(conn.getPageAccessToken()));
        } catch (Exception e) {
            // Token có thể đã hỏng — vẫn xoá bản ghi phía ta để người dùng kết nối lại sạch.
            log.warn("Social: gỡ subscribe page {} lỗi (vẫn xoá bản ghi): {}", conn.getPageId(), e.getMessage());
        }
        connectionRepository.delete(conn);
    }

    // ─────────────────────────── Helpers ───────────────────────────

    private Partner rootOwnerPartner(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isRootOwner()) {
            throw new ForbiddenException("Only the center owner can manage social media connections.");
        }
        return partnerRepository.findById(ctx.rootId())
                .orElseThrow(() -> new ResourceNotFoundException("Partner does not exist: " + ctx.rootId()));
    }

    /** Node nhận lead: root, hoặc một chi nhánh con trực tiếp nếu có truyền branchId. */
    private Integer resolveTarget(Partner root, Integer branchId) {
        if (branchId == null || branchId.equals(root.getId())) {
            return root.getId();
        }
        Partner branch = partnerRepository.findById(branchId)
                .orElseThrow(() -> new ResourceNotFoundException("Branch does not exist"));
        if (!root.getId().equals(branch.getParentId())) {
            throw new BusinessException("The branch does not belong to this center.");
        }
        return branch.getId();
    }

    private boolean belongsToTree(Integer nodePartnerId, Integer rootId) {
        return treeIds(rootId).contains(nodePartnerId);
    }

    /** Cắt cho vừa cột last_error (VARCHAR 500) — lỗi Graph có thể dài. */
    private static String truncate(String s) {
        if (s == null) return null;
        return s.length() <= 500 ? s : s.substring(0, 500);
    }

    /** rootId + id các chi nhánh con trực tiếp. */
    private List<Integer> treeIds(Integer rootId) {
        List<Integer> ids = new java.util.ArrayList<>();
        ids.add(rootId);
        partnerRepository.findByParentId(rootId).forEach(p -> ids.add(p.getId()));
        return ids;
    }

    private ConnectionResponse toResponse(SocialConnection c, String igUsername) {
        return ConnectionResponse.builder()
                .id(c.getId())
                .pageId(c.getPageId())
                .pageName(c.getPageName())
                .igLinked(c.getIgAccountId() != null)
                .igUsername(igUsername)
                .status(c.getStatus() != null ? c.getStatus().name() : null)
                .lastError(c.getLastError())
                .partnerId(c.getPartnerId())
                .createdAt(c.getCreatedAt())
                .build();
    }
}
