package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Message;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.ChatRoomReadRepository;
import com.moovpark.moovparkbackend.repositories.MessageRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.ChatMembershipService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Kênh hỗ trợ giữa TRUNG TÂM và QUẢN TRỊ VIÊN MOOVPARK — room {@code hq_<rootId>}.
 *
 * <p>Controller này CHỈ giải quyết hai câu hỏi mà luồng chat chung không trả lời
 * được: "room của tôi tên gì" (phía trung tâm) và "những trung tâm nào đang chờ
 * trả lời" (phía MoovPark). Đọc lịch sử, gửi tin và đánh dấu đã đọc dùng lại
 * nguyên các endpoint room nhóm sẵn có trong {@code ChatController}
 * ({@code /api/app/chat/rooms/...}) — luật vào room nằm ở
 * {@link ChatMembershipService}, nên thêm một đường gửi tin thứ hai ở đây chỉ tạo
 * ra chỗ để hai bản guard lệch nhau.</p>
 */
@RestController
@RequestMapping("/api/support/chat")
@RequiredArgsConstructor
@Tag(name = "Support Chat", description = "Trung tâm ↔ quản trị viên MoovPark")
public class SupportChatController {

    private final ChatMembershipService membership;
    private final MessageRepository messageRepository;
    private final ChatRoomReadRepository chatRoomReadRepository;
    private final PartnerRepository partnerRepository;

    /**
     * [WEB] Room hỗ trợ của người đang đăng nhập + số tin chưa đọc.
     *
     * <p>WHY server trả tên room chứ không để FE ghép {@code "hq_" + partnerId}:
     * FE chỉ cầm partnerId của NODE đang đăng nhập (có thể là chi nhánh/zone), còn
     * room neo ở ROOT. Ghép ở client là tạo ra một room thứ hai cho cùng một
     * trung tâm, và guard sẽ chặn đúng người dùng thật.</p>
     */
    @Operation(summary = "[WEB] Room hỗ trợ MoovPark của tôi")
    @GetMapping("/my-room")
    public ResponseEntity<?> myRoom(@AuthenticationPrincipal User principal) {
        if (principal == null) throw new ForbiddenException("Authentication required.");

        Integer rootId = membership.rootIdForUser(principal.getId());
        if (rootId == null || !membership.isHqMember(principal.getId(), rootId)) {
            // Phụ huynh / giáo viên không có kênh này (xem isHqMember). Trả 200 với
            // room=null để FE ẩn tab, thay vì 403 buộc FE bắt lỗi cho một trạng thái
            // hoàn toàn bình thường.
            return ResponseEntity.ok(Map.of(
                    "room", "", "eligible", false, "unread", 0, "userId", principal.getId()));
        }

        String room = ChatMembershipService.hqRoom(rootId);
        Map<String, Object> body = new HashMap<>();
        body.put("room", room);
        body.put("eligible", true);
        // WHY trả userId: FE cần biết "tin nào của tôi" và phải truyền userId khi
        // đánh dấu đã đọc. UserInfo trong store chỉ mang id dạng chuỗi từ JWT và
        // đã từng bị lẫn với partnerId — đọc từ principal là nguồn khỏi đoán.
        body.put("userId", principal.getId());
        body.put("unread", unreadOf(principal.getId(), room));
        return ResponseEntity.ok(body);
    }

    /**
     * [WEB] Hộp thư hỗ trợ của quản trị viên MoovPark — mỗi trung tâm một dòng,
     * mới nhất lên đầu.
     *
     * <p>Chỉ liệt kê room ĐÃ có tin: room chỉ tồn tại kể từ tin đầu tiên, cùng quy
     * ước với hàng đợi lễ tân.</p>
     */
    @Operation(summary = "[WEB] Danh sách hội thoại hỗ trợ (chỉ SYSTEM_ADMIN)")
    @GetMapping("/inbox")
    public ResponseEntity<?> inbox(@AuthenticationPrincipal User principal) {
        if (principal == null) throw new ForbiddenException("Authentication required.");
        if (!membership.isSystemAdmin(principal.getId())) {
            throw new ForbiddenException("Chỉ quản trị viên MoovPark xem được hộp thư hỗ trợ.");
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        for (String room : membership.openHqRooms()) {
            Integer rootId = membership.parseHqRootId(room);
            if (rootId == null) continue;
            Message last = messageRepository.findFirstByRoomNameOrderBySentAtDesc(room).orElse(null);

            Map<String, Object> row = new HashMap<>();
            row.put("room", room);
            row.put("rootId", rootId);
            row.put("tenantName", partnerRepository.findById(rootId)
                    .map(Partner::getName).orElse("#" + rootId));
            row.put("lastMessage", last == null ? "" : last.getMessageText());
            row.put("lastSentAt", last == null ? null : last.getSentAt());
            row.put("unread", unreadOf(principal.getId(), room));
            rows.add(row);
        }

        rows.sort(Comparator.comparing(
                r -> (java.time.LocalDateTime) r.get("lastSentAt"),
                Comparator.nullsLast(Comparator.reverseOrder())));
        return ResponseEntity.ok(rows);
    }

    /** Tin của người khác gửi sau mốc đã đọc; chưa từng đọc → đếm tất cả. */
    private long unreadOf(Integer userId, String room) {
        return chatRoomReadRepository.findByUserIdAndRoomName(userId, room)
                .map(r -> messageRepository.countByRoomNameAndSenderIdNotAndSentAtAfter(
                        room, userId, r.getLastReadAt()))
                .orElseGet(() -> messageRepository.countByRoomNameAndSenderIdNot(room, userId));
    }
}
