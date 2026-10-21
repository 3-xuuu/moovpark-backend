package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Message;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.ChatRoomReadRepository;
import com.moovpark.moovparkbackend.repositories.MessageRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.ChatMembershipService;
import com.moovpark.moovparkbackend.services.ChatUserNameResolver;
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
    private final ChatUserNameResolver nameResolver;
    private final com.moovpark.moovparkbackend.services.ChatRoomStatsService roomStats;

    /**
     * [WEB] Room hỗ trợ của người đang đăng nhập + số tin chưa đọc.
     *
     * <p>WHY server trả tên room chứ không để FE ghép: tên room chứa nodeId suy từ
     * HỒ SƠ nhân sự (chi nhánh của staff, hoặc chính partner của chủ node), không
     * phải partnerId mà JWT tiện tay mang theo. Ghép ở client là tạo ra room thứ hai
     * cho cùng một người, và guard sẽ chặn đúng người dùng thật.</p>
     */
    @Operation(summary = "[WEB] Room hỗ trợ MoovPark của tôi")
    @GetMapping("/my-room")
    public ResponseEntity<?> myRoom(@AuthenticationPrincipal User principal) {
        if (principal == null) throw new ForbiddenException("Authentication required.");

        Integer nodeId = membership.hqNodeIdOf(principal.getId());
        if (nodeId == null) {
            // Phụ huynh / giáo viên / SYSTEM_ADMIN không có kênh này để HỎI (admin là phía
            // trả lời). Trả 200 với room rỗng để FE ẩn tab, thay vì 403 buộc FE bắt lỗi
            // cho một trạng thái hoàn toàn bình thường.
            return ResponseEntity.ok(Map.of(
                    "room", "", "eligible", false, "unread", 0, "userId", principal.getId()));
        }

        String room = ChatMembershipService.hqRoom(nodeId, principal.getId());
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
            throw new ForbiddenException("Only MoovPark administrators can view the support inbox.");
        }

        // Tin cuối, chưa đọc, tên đơn vị, tên người hỏi: mỗi loại 1 câu cho cả hộp thư
        // (trước: 5–7 câu mỗi room — docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.1).
        List<String> openRooms = membership.openHqRooms();
        List<ChatMembershipService.HqRoom> parsed = new ArrayList<>();
        for (String room : openRooms) {
            ChatMembershipService.HqRoom hq = membership.parseHqRoom(room);
            if (hq != null) parsed.add(hq);
        }
        Map<String, Message> lastByRoom = roomStats.lastMessages(openRooms);
        Map<String, Long> unreadByRoom = roomStats.unreadByRoom(principal.getId(), openRooms);
        Map<Integer, String> tenantNames = new HashMap<>();
        for (Partner p : partnerRepository.findAllById(parsed.stream().map(ChatMembershipService.HqRoom::nodeId).distinct().toList())) {
            if (p.getName() != null) tenantNames.put(p.getId(), p.getName());
        }
        Map<Integer, String> askerNames = nameResolver.resolveAll(
                parsed.stream().map(ChatMembershipService.HqRoom::askerUserId).toList());

        List<Map<String, Object>> rows = new ArrayList<>();
        for (String room : openRooms) {
            ChatMembershipService.HqRoom hq = membership.parseHqRoom(room);
            if (hq == null) continue;
            Message last = lastByRoom.get(room);

            Map<String, Object> row = new HashMap<>();
            row.put("room", room);
            row.put("nodeId", hq.nodeId());
            // Tên ĐƠN VỊ là nhãn chính, tên NGƯỜI HỎI là nhãn phụ: hai luồng của
            // hai người cùng một chi nhánh chỉ phân biệt được bằng tên người.
            row.put("tenantName", tenantNames.getOrDefault(hq.nodeId(), "#" + hq.nodeId()));
            row.put("askerName", hq.askerUserId() == null
                    ? nameResolver.resolve(null) : askerNames.get(hq.askerUserId()));
            row.put("lastMessage", last == null ? "" : last.getMessageText());
            row.put("lastSentAt", last == null ? null : last.getSentAt());
            row.put("unread", unreadByRoom.getOrDefault(room, 0L));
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
