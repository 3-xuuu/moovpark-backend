package com.moovpark.moovparkbackend.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.security.JwtService;
import com.moovpark.moovparkbackend.services.ChatMembershipService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * ChatChannelInterceptor — guard cho MỌI destination STOMP nhạy cảm.
 *
 * <p>Tên class nói "Chat" vì đó là việc đầu tiên nó làm; nay nó còn gác cả topic
 * thông báo riêng của từng người. Đổi tên sẽ động vào cấu hình WebSocket, nên nó ở
 * lại như một cái tên riêng — nhưng <b>mọi topic mới mang nội dung riêng tư đều phải
 * được khai báo ở đây</b>, không có nơi nào khác chặn giúp.</p>
 *
 * <h3>Vì sao cần:</h3>
 * {@code SimpleBroker} không authorize theo destination. Topic STOMP không tự bảo vệ
 * — bất kỳ ai biết (hoặc đoán ra) tên topic đều subscribe được. Interceptor này CHẶN
 * subscribe + send nếu user không có quyền.
 *
 * <h3>Phạm vi:</h3>
 * <ul>
 *   <li>Room nhóm: {@code class_*} (lớp), {@code dept_*} (phòng ban), {@code desk_*}
 *       (hàng đợi Nhà trường). Room 1-1 {@code teacher_lo_hi} chỉ chịu check chống
 *       giả mạo {@code senderId}: hai đầu đã mã hoá trong tên room và REST tự kiểm.</li>
 *   <li>{@code /topic/notifications/user/<userId>} — thông báo nhắm đích một người.
 *       Chỉ chính chủ được nghe.</li>
 *   <li>{@code /topic/chat/unread-<userId>} — cú đánh thức badge chưa đọc. Không mang
 *       nội dung tin, nhưng lộ việc người đó đang nhận tin lúc nào.</li>
 * </ul>
 *
 * <p>Topic thông báo theo tenant ({@code /topic/notifications/<rootId>/<audience>})
 * KHÔNG gác: nội dung ở đó vốn đã phát cho cả nhóm.</p>
 *
 * <p>Luật membership KHÔNG nằm ở đây — nó nằm ở {@link ChatMembershipService}, dùng
 * chung với guard REST. Hai bản sao luật là hai bản sao để lệch nhau.</p>
 *
 * <h3>Cách xác thực:</h3>
 * FE gửi {@code Authorization: Bearer <jwt>} trong frame CONNECT. Ta resolve
 * username → User.id, lưu vào session attributes, rồi check ở SUBSCRIBE/SEND.
 * Token thiếu/sai → userId null → mọi thao tác room nhóm bị từ chối.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ChatChannelInterceptor implements ChannelInterceptor {

    private static final String SESSION_USER_ID = "chatUserId";
    private static final String TOPIC_PREFIX = "/topic/chat/";
    private static final String SEND_DESTINATION = "/app/chat/send";

    /**
     * Topic thông báo nhắm đích một người: {@code /topic/notifications/user/<userId>}.
     *
     * <p>Khác các topic notification theo tenant ({@code .../<rootId>/<audience>}),
     * topic này mang nội dung CHỈ dành cho một người — tên phụ huynh trong "Bạn có
     * lead mới" chẳng hạn. Tên topic là thứ duy nhất phân biệt, và tên topic thì đoán
     * được.</p>
     */
    private static final String NOTIFICATION_USER_PREFIX = "/topic/notifications/user/";

    /**
     * Topic đánh thức badge chưa đọc: {@code /topic/chat/unread-<userId>}.
     *
     * <p>Payload chỉ là một cú "có tin mới", không mang nội dung tin. Nhưng ai đoán
     * được userId thì biết người đó đang nhận tin nhắn vào lúc nào — metadata vẫn là
     * thứ đáng giấu. Nó không phải room nhóm nên {@code isGroupRoom} không bắt được,
     * phải nhận diện riêng.</p>
     */
    private static final String UNREAD_ROOM_PREFIX = "unread-";

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final ChatMembershipService membership;
    private final ObjectMapper objectMapper;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) return message;

        switch (accessor.getCommand()) {
            case CONNECT -> resolveAndStoreUserId(accessor);
            case SUBSCRIBE -> guardSubscribe(accessor);
            case SEND -> guardSend(accessor, message);
            default -> { /* các frame khác bỏ qua */ }
        }
        return message;
    }

    /** CONNECT: đọc Bearer token → User.id → lưu session attribute. Fail-safe: bỏ qua nếu lỗi. */
    private void resolveAndStoreUserId(StompHeaderAccessor accessor) {
        Map<String, Object> attrs = accessor.getSessionAttributes();
        if (attrs == null) return;
        try {
            String auth = accessor.getFirstNativeHeader("Authorization");
            if (auth == null || !auth.startsWith("Bearer ")) return;
            String token = auth.substring(7);
            String username = jwtService.extractUsername(token); // ném nếu token tamper/expired
            userRepository.findByUsername(username)
                    .ifPresent(u -> attrs.put(SESSION_USER_ID, u.getId()));
        } catch (Exception e) {
            log.debug("WS CONNECT: không resolve được user từ token: {}", e.getMessage());
        }
    }

    /**
     * SUBSCRIBE: chặn mọi room NHÓM nếu user không phải thành viên, và chặn topic
     * thông báo riêng của người khác.
     *
     * <p>Topic không phải room nhóm (1-1, unread bump) đi qua: chúng mang userId của
     * chính người nghe trong tên topic và không lộ nội dung của người khác.</p>
     */
    private void guardSubscribe(StompHeaderAccessor accessor) {
        String dest = accessor.getDestination();
        if (dest == null) return;

        if (dest.startsWith(NOTIFICATION_USER_PREFIX)) {
            requireSelf(dest.substring(NOTIFICATION_USER_PREFIX.length()),
                    currentUserId(accessor),
                    "You do not have permission to listen to other users' notifications.");
            return;
        }
        if (!dest.startsWith(TOPIC_PREFIX)) return;

        String room = dest.substring(TOPIC_PREFIX.length());

        if (room.startsWith(UNREAD_ROOM_PREFIX)) {
            requireSelf(room.substring(UNREAD_ROOM_PREFIX.length()),
                    currentUserId(accessor),
                    "You do not have permission to track other users' unread messages.");
            return;
        }

        if (!membership.isGroupRoom(room)) return;

        if (!membership.isRoomMember(currentUserId(accessor), room)) {
            throw new MessagingException("You do not have permission to join this chat room.");
        }
    }

    /**
     * Topic mang userId trong tên thì chỉ chính chủ được nghe.
     *
     * <p>Fail closed ở cả hai hướng: token hỏng → {@code userId} null → chặn; hậu tố
     * không parse ra số → chặn. Chỉ kiểm hướng thứ nhất thì một destination lạ mang
     * đúng tiền tố vẫn lọt qua, và lỗ còn nguyên.</p>
     *
     * @param suffix phần sau tiền tố — phải là {@code users.id} dạng số.
     */
    private void requireSelf(String suffix, Integer userId, String denyMessage) {
        if (userId == null) {
            throw new MessagingException("Not authenticated.");
        }
        Integer target;
        try {
            target = Integer.valueOf(suffix);
        } catch (NumberFormatException e) {
            throw new MessagingException("Invalid destination.");
        }
        if (!userId.equals(target)) {
            throw new MessagingException(denyMessage);
        }
    }

    /**
     * SEND tới /app/chat/send.
     *
     * <p>Chống giả mạo {@code senderId} áp cho MỌI room, kể cả 1-1. Trước đây hàm
     * thoát sớm ở room 1-1 nên bất kỳ client nào đã CONNECT cũng gửi được tin mang
     * danh người khác — chỉ cần đổi {@code senderId} trong payload. Check phải đứng
     * TRƯỚC nhánh rẽ theo loại room.</p>
     *
     * <p>Room nhóm chịu thêm ràng buộc riêng theo loại — nhóm lớp chỉ GV được gửi,
     * kênh phòng ban và hàng đợi lễ tân thì thành viên nào cũng gửi. Luật nằm ở
     * {@code ChatMembershipService.canSendToRoom}.</p>
     */
    private void guardSend(StompHeaderAccessor accessor, Message<?> message) {
        if (!SEND_DESTINATION.equals(accessor.getDestination())) return;

        JsonNode body = parseBody(message);
        if (body == null) return;

        Integer userId = currentUserId(accessor);

        // Fail closed: token hỏng/thiếu → userId null → mọi senderId đều lệch → chặn.
        if (body.hasNonNull("senderId")
                && !Integer.valueOf(body.get("senderId").asInt()).equals(userId)) {
            throw new MessagingException("senderId does not match the signed-in user.");
        }

        String room = body.path("roomName").asText(null);
        if (room == null || !membership.isGroupRoom(room)) return; // 1-1: đã check senderId ở trên

        if (!membership.canSendToRoom(userId, room)) {
            throw new MessagingException("You do not have permission to send messages to this chat room.");
        }
    }

    private Integer currentUserId(StompHeaderAccessor accessor) {
        Map<String, Object> attrs = accessor.getSessionAttributes();
        Object v = attrs != null ? attrs.get(SESSION_USER_ID) : null;
        return v instanceof Integer i ? i : null;
    }

    private JsonNode parseBody(Message<?> message) {
        Object payload = message.getPayload();
        if (!(payload instanceof byte[] bytes)) return null;
        try {
            return objectMapper.readTree(new String(bytes, StandardCharsets.UTF_8));
        } catch (Exception e) {
            return null;
        }
    }
}
