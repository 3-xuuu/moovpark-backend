package com.moovpark.moovparkbackend.config;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
 * <h3>Nguyên tắc: fail closed</h3>
 * Chỉ destination được liệt kê ở {@code guardSubscribe} mới nghe được, chỉ {@code /app/chat/send} mới gửi được.
 * Thêm topic mới thì phải khai quyền ở đây, không khai là bị từ chối.
 *
 * <p>Luật membership KHÔNG nằm ở đây — nó nằm ở {@link ChatMembershipService}, dùng
 * chung với guard REST. Hai bản sao luật là hai bản sao để lệch nhau.</p>
 *
 * <h3>Cách xác thực:</h3>
 * FE gửi {@code Authorization: Bearer <jwt>} trong frame CONNECT. Ta resolve
 * username → User.id, lưu vào session attributes, rồi check ở SUBSCRIBE/SEND.
 * Token thiếu/sai/bị thu hồi → userId null → mọi SUBSCRIBE và SEND bị từ chối.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ChatChannelInterceptor implements ChannelInterceptor {

    private static final String SESSION_USER_ID = "chatUserId";
    private static final String CHAT_PREFIX = "/topic/chat/";
    private static final String NOTIFICATION_PREFIX = "/topic/notifications/";
    private static final String SEND_DESTINATION = "/app/chat/send";
    private static final String USER_SEGMENT = "user/";
    private static final String UNREAD_ROOM_PREFIX = "unread-";
    /** Room 1-1: {@code teacher_<userId>_<userId>} — hai đầu hội thoại nằm ngay trong tên. */
    private static final Pattern DIRECT_ROOM = Pattern.compile("teacher_(\\d{1,9})_(\\d{1,9})");
    /** {@code /topic/notifications/<rootTenantId>/<audience>}. */
    private static final Pattern TENANT_TOPIC = Pattern.compile("(\\d{1,9})/(parent|teacher|staff)");
    /** SimpleBroker coi destination lúc SUBSCRIBE là mẫu Ant, nên các ký tự này khớp nhiều topic cùng lúc. */
    private static final Pattern WILDCARD = Pattern.compile("[*?{}]");

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final StaffRepository staffRepository;
    private final ChatMembershipService membership;
    private final CallerContextService callerContextService;
    private final ObjectMapper objectMapper;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) return message;

        switch (accessor.getCommand()) {
            case CONNECT, STOMP -> resolveAndStoreUserId(accessor);
            case SUBSCRIBE -> guardSubscribe(accessor);
            // MESSAGE là frame của server, nhưng client vẫn gửi được và broker sẽ phát nó: chặn như SEND.
            case SEND, MESSAGE -> guardSend(accessor, message);
            default -> { /* các frame khác không mang dữ liệu */ }
        }
        return message;
    }

    /**
     * CONNECT: Bearer token → User.id → session attribute. Token phải đạt đúng các điều kiện như ở HTTP
     * ({@code JwtAuthenticationFilter}). Không đạt thì kết nối ẩn danh, và ẩn danh không nghe/gửi được gì.
     */
    private void resolveAndStoreUserId(StompHeaderAccessor accessor) {
        Map<String, Object> attrs = accessor.getSessionAttributes();
        if (attrs == null) return;
        attrs.remove(SESSION_USER_ID);
        try {
            String auth = accessor.getFirstNativeHeader("Authorization");
            if (auth == null || !auth.startsWith("Bearer ")) return;
            String token = auth.substring(7);
            if (!jwtService.isAccessToken(token)) return;
            userRepository.findByUsername(jwtService.extractUsername(token)) // ném nếu token tamper/expired
                    .filter(u -> isUsable(token, u))
                    .ifPresent(u -> attrs.put(SESSION_USER_ID, u.getId()));
        } catch (Exception e) {
            log.debug("WS CONNECT: không resolve được user từ token: {}", e.getClass().getSimpleName());
        }
    }

    private boolean isUsable(String token, User user) {
        return user.isEnabled()
                && staffRepository.findByUserId(user.getId()).map(Staff::isActive).orElse(true)
                && !jwtService.isRevoked(token, user)
                && jwtService.isTokenValid(token, user);
    }

    /**
     * SUBSCRIBE: chỉ cho đúng các topic liệt kê ở đây, mọi thứ khác bị từ chối (fail closed).
     * <ul>
     *   <li>{@code /topic/chat/unread-<uid>}, {@code /topic/notifications/user/<uid>} — chỉ chính chủ.</li>
     *   <li>{@code /topic/chat/<room nhóm>} — thành viên.</li>
     *   <li>{@code /topic/chat/teacher_<a>_<b>} — a hoặc b.</li>
     *   <li>{@code /topic/notifications/<root>/<audience>} — người của tenant đó, đúng audience.</li>
     * </ul>
     */
    private void guardSubscribe(StompHeaderAccessor accessor) {
        Integer userId = currentUserId(accessor);
        if (userId == null) throw new MessagingException("Not authenticated.");

        String dest = accessor.getDestination();
        if (dest == null || WILDCARD.matcher(dest).find()) throw new MessagingException("Invalid destination.");

        if (dest.startsWith(CHAT_PREFIX)) {
            guardChatRoom(userId, dest.substring(CHAT_PREFIX.length()));
        } else if (dest.startsWith(NOTIFICATION_PREFIX)) {
            guardNotificationTopic(userId, dest.substring(NOTIFICATION_PREFIX.length()));
        } else {
            throw new MessagingException("Invalid destination.");
        }
    }

    private void guardChatRoom(Integer userId, String room) {
        if (room.startsWith(UNREAD_ROOM_PREFIX)) {
            requireSelf(room.substring(UNREAD_ROOM_PREFIX.length()), userId,
                    "You do not have permission to track other users' unread messages.");
            return;
        }
        boolean allowed = membership.isGroupRoom(room)
                ? membership.isRoomMember(userId, room)
                : isDirectParticipant(userId, room);
        if (!allowed) throw new MessagingException("You do not have permission to join this chat room.");
    }

    private void guardNotificationTopic(Integer userId, String rest) {
        if (rest.startsWith(USER_SEGMENT)) {
            requireSelf(rest.substring(USER_SEGMENT.length()), userId,
                    "You do not have permission to listen to other users' notifications.");
            return;
        }
        Matcher m = TENANT_TOPIC.matcher(rest);
        if (!m.matches() || !hearsTenant(userId, Integer.parseInt(m.group(1)), m.group(2))) {
            throw new MessagingException("You do not have permission to listen to this notification channel.");
        }
    }

    /**
     * Cùng luật với {@code NotificationController.rootTenantOf}: client subscribe đúng root mà REST trả về.
     * Phụ huynh chỉ nghe kênh parent ở trung tâm của con. Người trong trung tâm nghe được root của mình;
     * giáo viên kiêm phụ huynh được REST trả root của trường dạy nên vẫn nghe được kênh parent ở đó.
     */
    private boolean hearsTenant(Integer userId, Integer rootId, String audience) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return false;
        try {
            CallerContext ctx = callerContextService.resolve(user);
            if (ctx.isParent()) {
                return "parent".equals(audience) && callerContextService.tenantsOfChildren(ctx).contains(rootId);
            }
            return rootId.equals(ctx.rootId()) && !(ctx.isTeacher() && "staff".equals(audience));
        } catch (ForbiddenException e) {
            return false; // tài khoản không gắn hồ sơ nào
        }
    }

    private boolean isDirectParticipant(Integer userId, String room) {
        Matcher m = DIRECT_ROOM.matcher(room);
        return m.matches()
                && (userId == Integer.parseInt(m.group(1)) || userId == Integer.parseInt(m.group(2)));
    }

    /** Topic mang userId trong tên thì chỉ chính chủ được nghe; hậu tố không phải số cũng bị chặn. */
    private void requireSelf(String suffix, Integer userId, String denyMessage) {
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
     * Client chỉ được gửi tới {@code /app/chat/send}. Gửi thẳng {@code /topic/**} là tự phát tin cho người khác
     * mà không qua server. {@code senderId} phải là chính mình; room 1-1 phải có mình ở trong, room nhóm theo
     * {@code ChatMembershipService.canSendToRoom}.
     */
    private void guardSend(StompHeaderAccessor accessor, Message<?> message) {
        if (!SEND_DESTINATION.equals(accessor.getDestination())) {
            throw new MessagingException("Invalid destination.");
        }
        Integer userId = currentUserId(accessor);
        if (userId == null) throw new MessagingException("Not authenticated.");

        JsonNode body = parseBody(message);
        if (body == null || !body.hasNonNull("senderId") || body.get("senderId").asInt() != userId) {
            throw new MessagingException("senderId does not match the signed-in user.");
        }

        String room = body.path("roomName").asText("");
        boolean allowed = membership.isGroupRoom(room)
                ? membership.canSendToRoom(userId, room)
                : isDirectParticipant(userId, room);
        if (!allowed) {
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
