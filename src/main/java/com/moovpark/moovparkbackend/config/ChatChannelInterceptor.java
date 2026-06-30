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
 * ChatChannelInterceptor — guard membership cho group chat lớp ở tầng WebSocket.
 *
 * <h3>Vì sao cần:</h3>
 * Topic STOMP {@code /topic/chat/class_<id>} không tự bảo vệ — bất kỳ ai biết
 * room đều subscribe/đọc được. Interceptor này CHẶN subscribe + send vào room
 * nhóm nếu user không phải thành viên lớp.
 *
 * <h3>Phạm vi:</h3>
 * CHỈ áp room {@code class_*}. Room 1-1 {@code teacher_lo_hi} giữ nguyên hành vi
 * cũ (không đụng) để tránh regression luồng đang chạy.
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
    private static final String CLASS_TOPIC_PREFIX = "/topic/chat/" + ChatMembershipService.CLASS_ROOM_PREFIX;
    private static final String SEND_DESTINATION = "/app/chat/send";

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

    /** SUBSCRIBE: chỉ chặn room nhóm class_* nếu user không phải thành viên. */
    private void guardSubscribe(StompHeaderAccessor accessor) {
        String dest = accessor.getDestination();
        if (dest == null || !dest.startsWith(CLASS_TOPIC_PREFIX)) return;

        String room = dest.substring("/topic/chat/".length());
        Integer classId = membership.parseClassId(room);
        Integer userId = currentUserId(accessor);
        if (classId == null || !membership.isClassMember(userId, classId)) {
            throw new MessagingException("Không có quyền vào nhóm lớp này.");
        }
    }

    /** SEND tới /app/chat/send: nếu room là class_*, bắt buộc member + senderId khớp user đăng nhập. */
    private void guardSend(StompHeaderAccessor accessor, Message<?> message) {
        if (!SEND_DESTINATION.equals(accessor.getDestination())) return;

        JsonNode body = parseBody(message);
        if (body == null) return;
        String room = body.path("roomName").asText(null);
        if (room == null || !membership.isClassRoom(room)) return; // 1-1: không đụng

        Integer classId = membership.parseClassId(room);
        Integer userId = currentUserId(accessor);
        // Chỉ GV phụ trách lớp được GỬI tin nhóm; phụ huynh chỉ đọc (subscribe vẫn cho member).
        if (classId == null || !membership.isClassTeacher(userId, classId)) {
            throw new MessagingException("Chỉ giáo viên được gửi tin trong nhóm lớp.");
        }
        // Chống giả mạo senderId: phải đúng user đăng nhập.
        if (body.hasNonNull("senderId") && !Integer.valueOf(body.get("senderId").asInt()).equals(userId)) {
            throw new MessagingException("senderId không khớp người dùng đăng nhập.");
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
