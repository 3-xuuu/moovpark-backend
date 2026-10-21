package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.MessageRequests.*;
import com.moovpark.moovparkbackend.dto.response.MessageResponses.*;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.ChatRoomRead;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Message;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.ChatRoomReadRepository;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.MessageRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.services.MessageService;
import org.springframework.transaction.annotation.Transactional;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import com.moovpark.moovparkbackend.services.CallerContextService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * ChatController — Unified controller cho messaging & real-time chat.
 *
 * <h3>Audience tag convention:</h3>
 * <ul>
 *   <li><b>[APP]</b>  — chỉ mobile app (Flutter) gọi</li>
 *   <li><b>[WEB]</b>  — chỉ web portal (Next.js) gọi</li>
 *   <li><b>[BOTH]</b> — cả app và web đều gọi</li>
 * </ul>
 *
 * <p>WHY gộp {@code MessageController} + {@code AppChatController}: cùng domain
 * "messaging", cùng {@link MessageService} + {@link MessageRepository}, chỉ khác
 * audience. Tách 2 controller sẽ:
 * <ul>
 *   <li>Duplicate dependency injection ({@link SimpMessagingTemplate},
 *       {@link TeacherRepository}, {@link ParentRepository}).</li>
 *   <li>Gây confusion khi debug conversation flow.</li>
 * </ul>
 * Gộp vào đây + tag audience rõ ràng là clean nhất.</p>
 *
 * <p>WHY method-level absolute path: web dùng {@code /api/messages/*}
 * và app dùng {@code /api/app/chat/*} — không thể gộp chung class-level mapping.</p>
 */
@RestController
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Chat & Messages", description = "Messaging & real-time chat — [APP] mobile, [WEB] web portal")
public class ChatController {

    private final MessageService messageService;
    private final MessageRepository messageRepository;
    private final TeacherRepository teacherRepository;
    private final ParentRepository parentRepository;
    private final StaffRepository staffRepository;
    private final PartnerRepository partnerRepository;
    private final ClassRepository classRepository;
    private final ChatRoomReadRepository chatRoomReadRepository;
    private final com.moovpark.moovparkbackend.services.ChatUserNameResolver userNameResolver;
    private final com.moovpark.moovparkbackend.services.ChatMembershipService membership;
    private final com.moovpark.moovparkbackend.services.NotificationService notificationService;
    private final com.moovpark.moovparkbackend.services.ClassMeetingService meetingService;
    private final com.moovpark.moovparkbackend.services.ChatRoomStatsService roomStats;
    private final SimpMessagingTemplate messagingTemplate;
    private final CallerContextService callerContextService;

    /** Prefix room nhóm lớp — phân biệt với room 1-1 ("teacher_lo_hi"). */
    private static final String CLASS_ROOM_PREFIX = "class_";

    // ══════════════════════════════════════════════════════════════
    //                      Identity guard
    // ══════════════════════════════════════════════════════════════

    /**
     * Mọi endpoint chat nhận id "của tôi" qua path/query đều PHẢI đi qua đây.
     *
     * <p>WHY: trước đây controller tin thẳng {@code userId}/{@code senderId} từ
     * client. Ai có token hợp lệ cũng đọc được hội thoại của user khác chỉ bằng
     * cách đổi số trong URL (IDOR). Ràng id vào principal là chốt chặn duy nhất
     * — service layer không biết ai đang gọi.</p>
     *
     * <p>Không dùng {@code AccessDeniedException} của Spring: exception ném từ
     * controller không qua filter chain nên sẽ rơi vào handler chung → 500.</p>
     */
    private void assertSelf(User principal, Integer claimedUserId) {
        if (principal == null || claimedUserId == null
                || !claimedUserId.equals(principal.getId())) {
            throw new ForbiddenException("You may only access your own conversations.");
        }
    }

    // ══════════════════════════════════════════════════════════════
    //                      [WEB] Web endpoints
    // ══════════════════════════════════════════════════════════════

    @Operation(summary = "[WEB] List messages for a partner")
    @GetMapping("/api/messages")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC','ACCOUNTANT')")
    public ResponseEntity<List<MessageSummary>> listMessages(
            @RequestParam Integer partnerId, @AuthenticationPrincipal User principal) {
        var context = callerContextService.resolve(principal);
        if (!callerContextService.ownsNode(context, partnerId)) {
            throw new ForbiddenException("Messages are outside your tenant scope.");
        }
        return ResponseEntity.ok(messageService.getMessagesByPartner(partnerId));
    }

    @Operation(summary = "[WEB] Get conversation thread between two users")
    @GetMapping("/api/messages/thread")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC','ACCOUNTANT')")
    public ResponseEntity<List<MessageSummary>> getThread(
            @AuthenticationPrincipal User principal,
            @RequestParam Integer userId1,
            @RequestParam Integer userId2) {
        // Caller phải là một trong hai đầu của thread, không được đọc thread của người khác.
        if (principal == null
                || (!userId1.equals(principal.getId()) && !userId2.equals(principal.getId()))) {
            throw new ForbiddenException("You may only read a thread you take part in.");
        }
        return ResponseEntity.ok(messageService.getThread(userId1, userId2));
    }

    @Operation(summary = "[WEB] Send a message")
    @PostMapping("/api/messages")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC','ACCOUNTANT')")
    public ResponseEntity<MessageSummary> sendWebMessage(
            @AuthenticationPrincipal User principal,
            @Valid @RequestBody SendMessageRequest request,
            @RequestParam Integer senderId,
            @RequestParam Integer partnerId) {
        assertSelf(principal, senderId);
        if (!membership.canDirectMessage(senderId, request.receiverId())) {
            throw new ForbiddenException("Direct-message recipient is outside your school relationship.");
        }
        Integer effectivePartnerId = membership.rootIdForUser(senderId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(messageService.sendMessage(request, senderId, effectivePartnerId));
    }

    @Operation(summary = "[WEB] Get unread message count for a user")
    @GetMapping("/api/messages/unread-count")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC','ACCOUNTANT')")
    public ResponseEntity<UnreadCount> getUnreadCount(
            @AuthenticationPrincipal User principal,
            @RequestParam Integer userId) {
        assertSelf(principal, userId);
        return ResponseEntity.ok(messageService.getUnreadCount(userId));
    }

    // ══════════════════════════════════════════════════════════════
    //                      [APP] Mobile endpoints
    // ══════════════════════════════════════════════════════════════

    /**
     * [APP] Lấy/tạo thông tin chat room giữa Teacher và Parent.
     * <p>Thay thế {@code /api/Chat/room/{senderId}/{parentId}/{teacherId}} .NET cũ.</p>
     */
    @Operation(summary = "[APP] Get or create chat room info between Teacher and Parent")
    @GetMapping("/api/app/chat/room/{senderId}/{parentId}/{teacherId}")
    public ResponseEntity<?> getChatRoom(@AuthenticationPrincipal User principal,
                                         @PathVariable Integer senderId,
                                         @PathVariable Integer parentId,
                                         @PathVariable Integer teacherId) {
        assertSelf(principal, senderId);

        var teacher = teacherRepository.findById(teacherId).orElse(null);
        var parent = parentRepository.findById(parentId).orElse(null);

        if (teacher == null || parent == null) {
            return ResponseEntity.status(404).body(Map.of("error", "Profile not found."));
        }
        if (!senderId.equals(teacher.getUserId()) && !senderId.equals(parent.getUserId())) {
            throw new ForbiddenException("Sender is not one of the requested chat participants.");
        }

        Integer receiverId = senderId.equals(teacher.getUserId()) ? parent.getUserId() : teacher.getUserId();
        if (!membership.canDirectMessage(senderId, receiverId)) {
            throw new ForbiddenException("Parent and teacher do not share an active class.");
        }

        // WHY sort id rồi ghép roomName: đảm bảo 1 cặp (A,B) và (B,A) đều ra cùng roomName.
        Integer[] ids = {senderId, receiverId};
        java.util.Arrays.sort(ids);
        String roomName = "teacher_" + ids[0] + "_" + ids[1];

        return ResponseEntity.ok(Map.of(
                "roomName", roomName,
                "senderId", senderId,
                "receiverId", receiverId
        ));
    }

    /**
     * [APP] Lấy lịch sử message trong 1 chat room.
     * <p>Thay thế {@code /api/chat/rooms/{r}/history} .NET cũ.</p>
     *
     * <p>Phân trang TUỲ CHỌN (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.1): gửi {@code limit} (1–200) để chỉ
     * lấy {@code limit} tin mới nhất, kèm {@code before=<messageId>} để lấy trang cũ hơn tin đó. Kết quả
     * vẫn sắp cũ → mới như trước. Không gửi {@code limit} = trả TOÀN BỘ như cũ — app bản cũ trên máy
     * người dùng không đổi hành vi.</p>
     */
    @Operation(summary = "[APP] Get message history in a chat room (1-1 or class group)")
    @GetMapping("/api/app/chat/rooms/{roomName}/history")
    public ResponseEntity<?> getHistory(@AuthenticationPrincipal User principal,
                                        @PathVariable String roomName,
                                        @RequestParam(required = false) Integer userId,
                                        @RequestParam(required = false) Integer limit,
                                        @RequestParam(required = false) Integer before) {
        if (principal == null) {
            throw new ForbiddenException("Authentication required.");
        }
        // Param userId chỉ còn là gợi ý của client; người xem LUÔN là principal.
        // Trước đây guard bị bỏ qua hoàn toàn khi client không gửi userId.
        if (userId != null) {
            assertSelf(principal, userId);
        }
        final Integer viewerId = principal.getId();

        // Mọi room nhóm (class_ / dept_ / desk_) — history theo room_name, kèm senderName
        // để UI nhóm hiển thị "ai gửi". Luật membership nằm ở ChatMembershipService.
        if (membership.isGroupRoom(roomName)) {
            if (!membership.isRoomMember(viewerId, roomName)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Not a member of this room."));
            }
            List<Message> roomMsgs = limit == null
                    ? messageRepository.findByRoomNameOrderBySentAtAsc(roomName)
                    : oldestFirst(withCursor(before, roomName, null, (at, id, page) ->
                            at == null ? messageRepository.findByRoomNameOrderBySentAtDescIdDesc(roomName, page)
                                    : messageRepository.pageRoomHistory(roomName, at, id, page), limit));
            // Tên người gửi + thẻ lịch họp tra theo lô cho cả room — trước đây 1–3 câu tên và
            // 2–3 câu lịch họp cho MỖI tin (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.1).
            java.util.Map<Integer, String> senderNames = userNameResolver.resolveAll(
                    roomMsgs.stream().map(Message::getSenderId).toList());
            java.util.Map<Integer, com.moovpark.moovparkbackend.dto.response.ClassMeetingResponses.MeetingSummary> meetings =
                    meetingService.summariesByIds(roomMsgs.stream().map(Message::getMeetingId).toList(), viewerId);
            var groupMsgs = roomMsgs.stream()
                    .map(m -> {
                        java.util.Map<String, Object> row = new java.util.HashMap<>();
                        row.put("id", m.getId());
                        row.put("senderId", m.getSenderId());
                        row.put("senderName", m.getSenderId() == null
                                ? resolveUserName(null) : senderNames.get(m.getSenderId()));
                        row.put("messageText", m.getMessageText() != null ? m.getMessageText() : "");
                        row.put("sentAt", m.getSentAt());
                        row.put("isRead", m.getIsRead() != null ? m.getIsRead() : false);
                        putAttachment(row, m);
                        // Card lịch: nhúng summary (goingCount + iAmGoing của người xem) để
                        // FE render card RSVP thay bubble text.
                        if (m.getMeetingId() != null) {
                            row.put("meetingId", m.getMeetingId());
                            var meeting = meetings.get(m.getMeetingId());
                            if (meeting != null) {
                                row.put("meeting", meeting);
                            }
                        }
                        return row;
                    }).toList();
            return ResponseEntity.ok(groupMsgs);
        }

        String[] parts = roomName.split("_", 3);
        if (parts.length != 3 || !"teacher".equals(parts[0])) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid format."));
        }

        try {
            Integer userId1 = Integer.parseInt(parts[1]);
            Integer userId2 = Integer.parseInt(parts[2]);

            // Room 1-1 mã hoá hai đầu ngay trong tên. Không kiểm tra thì bịa
            // "teacher_<a>_<b>" là đọc được thread của người khác.
            if (!viewerId.equals(userId1) && !viewerId.equals(userId2)) {
                throw new ForbiddenException("You are not part of this conversation.");
            }

            List<Message> messages = limit == null
                    ? messageRepository.findThreadBetween(userId1, userId2)
                    : oldestFirst(withCursor(before, null, List.of(userId1, userId2), (at, id, page) ->
                            at == null ? messageRepository.pageThreadLatest(userId1, userId2, page)
                                    : messageRepository.pageThreadBetween(userId1, userId2, at, id, page), limit));

            // HashMap (không Map.of): attachment* có thể null → Map.of ném NPE.
            var result = messages.stream().map(m -> {
                Map<String, Object> row = new java.util.HashMap<>();
                row.put("id", m.getId());
                row.put("senderId", m.getSenderId());
                row.put("receiverId", m.getReceiverId());
                row.put("messageText", m.getMessageText() != null ? m.getMessageText() : "");
                row.put("sentAt", m.getSentAt());
                row.put("isRead", m.getIsRead() != null ? m.getIsRead() : false);
                putAttachment(row, m);
                return row;
            }).toList();

            return ResponseEntity.ok(result);
        } catch (NumberFormatException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid room IDs."));
        }
    }

    /**
     * [APP] Danh sách conversation của 1 user — màn hình "Tin nhắn" trong app.
     * <p>Thay thế {@code /api/Chat/conversations/{id}} .NET cũ.</p>
     */
    @Operation(summary = "[APP] Get conversation list for a user")
    @GetMapping("/api/app/chat/conversations/{userId}")
    public ResponseEntity<?> getConversations(@AuthenticationPrincipal User principal,
                                             @PathVariable Integer userId) {
        assertSelf(principal, userId);
        // WHY group by "đối phương" rồi lấy message mới nhất: mobile UI hiển thị
        //      1 row / conversation với nội dung + thời gian của tin mới nhất.
        // Lấy thẳng tin mới nhất mỗi đối phương bằng SQL (trước: nạp MỌI tin của user rồi gom
        // bằng Java), và tra hồ sơ/unread theo lô (trước: findAll() toàn bộ parents + teachers
        // của mọi tenant, cộng 1–5 câu cho mỗi hội thoại) — docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.1.
        var latestByOther = new java.util.HashMap<Integer, Message>();
        for (Message m : messageRepository.findAllById(messageRepository.findLatestDirectIdPerCounterpart(userId))) {
            latestByOther.put(m.getSenderId().equals(userId) ? m.getReceiverId() : m.getSenderId(), m);
        }

        var peers = userNameResolver.peers(latestByOther.keySet());
        java.util.Map<Integer, Long> unreadBySender = roomStats.unreadDirectBySender(userId);
        java.util.Map<Integer, String> staffSideNames = userNameResolver.resolveAll(latestByOther.keySet().stream()
                .filter(id -> !peers.parents().containsKey(id) && !peers.teachers().containsKey(id))
                .toList());

        var convos = latestByOther.entrySet().stream()
                .map(entry -> {
                    Integer otherId = entry.getKey();
                    Message msg = entry.getValue();

                    // Unread 1-1: tin từ otherId gửi cho userId chưa đọc.
                    long unread = unreadBySender.getOrDefault(otherId, 0L);

                    var parentOpt = java.util.Optional.ofNullable(peers.parents().get(otherId));
                    if (parentOpt.isPresent()) {
                        return Map.<String, Object>of(
                                "partnerType", "Parent",
                                "partnerId", parentOpt.get().getId(),
                                "partnerUserId", otherId,
                                "partnerName", parentOpt.get().getFullName(),
                                "lastMessage", previewFor(msg.getMessageText(), msg),
                                "lastAt", msg.getSentAt(),
                                "unread", unread
                        );
                    }
                    var teacherOpt = java.util.Optional.ofNullable(peers.teachers().get(otherId));
                    if (teacherOpt.isPresent()) {
                        return Map.<String, Object>of(
                                "partnerType", "Teacher",
                                "partnerId", teacherOpt.get().getId(),
                                "partnerUserId", otherId,
                                "partnerName", teacherOpt.get().getFullName(),
                                "lastMessage", previewFor(msg.getMessageText(), msg),
                                "lastAt", msg.getSentAt(),
                                "unread", unread
                        );
                    }

                    // Nhân viên trường (hoặc chủ trường) nhắn thẳng cho phụ huynh từ danh bạ
                    // school-web — đối phương không nằm ở bảng Teacher lẫn Parent. Rơi vào
                    // nhánh "Teacher" như trước là phụ huynh thấy một "Giáo viên" tên "Unknown".
                    // ROLE-AUDIT P1-3: tra định danh người KHÁC (không phải scope của
                    // caller) qua ChatUserNameResolver thay vì gọi thẳng repository ở đây.
                    var staffIdOpt = java.util.Optional.ofNullable(peers.staffIds().get(otherId));
                    boolean schoolSide = peers.isSchoolSide(otherId);
                    return Map.<String, Object>of(
                            "partnerType", schoolSide ? "Staff" : "Teacher",
                            "partnerId", staffIdOpt.map(id -> (Object) id).orElse(0),
                            "partnerUserId", otherId,
                            "partnerName", staffSideNames.get(otherId),
                            "lastMessage", previewFor(msg.getMessageText(), msg),
                            "lastAt", msg.getSentAt(),
                            "unread", unread
                    );
                })
                .sorted((a, b) -> ((LocalDateTime) b.get("lastAt")).compareTo((LocalDateTime) a.get("lastAt")))
                .toList();

        return ResponseEntity.ok(convos);
    }

    // ══════════════════════════════════════════════════════════════
    //                      [APP] WebSocket handler
    // ══════════════════════════════════════════════════════════════

    /**
     * [APP] STOMP WebSocket handler — client Flutter gửi message real-time
     * qua endpoint {@code /chat/send}, server broadcast về topic
     * {@code /topic/chat/{roomName}} cho các subscriber của room đó.
     *
     * <p>WHY không qua REST: cần realtime push + avoid polling overhead.
     * SignalR phía Flutter (signalr_netcore) map sang STOMP qua adapter.</p>
     */
    @MessageMapping("/chat/send")
    public void sendMessageOverWebSocket(@Payload ChatMessageRequest request) {
        String room = request.roomName();

        // ── Mọi room nhóm (class_ / dept_ / desk_): receiverId null, lưu room_name,
        //    broadcast kèm senderName để mọi thành viên biết ai gửi.
        //    Guard đã chạy ở ChatChannelInterceptor.guardSend — handler này không có principal.
        if (membership.isGroupRoom(room)) {
            Integer effectivePartnerId = membership.partnerIdForRoom(room);
            if (effectivePartnerId == null) throw new ForbiddenException("Room tenant could not be resolved.");
            Message gm = Message.builder()
                    .senderId(request.senderId())
                    .receiverId(null)
                    .messageText(request.messageText())
                    .attachmentUrl(request.attachmentUrl())
                    .attachmentType(request.attachmentType())
                    .attachmentName(request.attachmentName())
                    .attachmentSizeBytes(request.attachmentSizeBytes())
                    .sentAt(LocalDateTime.now())
                    .isRead(false)
                    .partnerId(effectivePartnerId)
                    .roomName(room)
                    .build();
            messageRepository.save(gm);

            messagingTemplate.convertAndSend("/topic/chat/" + room,
                    broadcastBody(request.senderId(), resolveUserName(request.senderId()), request.messageText(), gm));
            notifyRoomMembers(room, request.senderId(), previewFor(request.messageText(), gm));
            return;
        }

        // ── 1-1: "teacher_lo_hi" — logic cũ giữ nguyên.
        String[] parts = room.split("_");
        Integer u1 = Integer.parseInt(parts[1]);
        Integer u2 = Integer.parseInt(parts[2]);
        Integer receiverId = request.senderId().equals(u1) ? u2 : u1;
        if (!membership.canDirectMessage(request.senderId(), receiverId)) {
            throw new ForbiddenException("Direct-message recipient is outside your school relationship.");
        }

        Message message = Message.builder()
                .senderId(request.senderId())
                .receiverId(receiverId)
                .messageText(request.messageText())
                .attachmentUrl(request.attachmentUrl())
                .attachmentType(request.attachmentType())
                .attachmentName(request.attachmentName())
                .attachmentSizeBytes(request.attachmentSizeBytes())
                .sentAt(LocalDateTime.now())
                .isRead(false)
                .partnerId(membership.rootIdForUser(request.senderId()))
                .build();

        messageRepository.save(message);

        // senderName null cho 1-1 (client tự biết đối phương) → broadcastBody bỏ khỏi payload.
        messagingTemplate.convertAndSend("/topic/chat/" + room,
                broadcastBody(request.senderId(), null, request.messageText(), message));
        pushUnreadBump(receiverId);
        // OS push cho người nhận (app đóng/nền). STOMP ở trên chỉ tới khi app mở.
        notificationService.pushChatMessage(
                resolveUserName(request.senderId()), previewFor(request.messageText(), message),
                room, List.of(receiverId));
    }

    // ══════════════════════════════════════════════════════════════
    //                   [APP] Group chat (class room)
    // ══════════════════════════════════════════════════════════════

    /**
     * [APP] Danh sách group lớp của 1 user (GV dạy lớp HOẶC phụ huynh có con
     * trong lớp). Mỗi row = 1 lớp → room {@code "class_<id>"} + last message.
     *
     * <p>WHY tách khỏi {@code /conversations}: group dựng từ membership lớp
     * (luôn hiện dù chưa có tin nhắn nào), 1-1 dựng từ bảng messages. Gộp 2
     * nguồn ở FE đơn giản hơn là nhồi vào 1 query SQL.</p>
     */
    @Operation(summary = "[APP] List class group chats for a user (teacher or parent)")
    @GetMapping("/api/app/chat/groups/{userId}")
    public ResponseEntity<?> getGroups(@AuthenticationPrincipal User principal,
                                      @PathVariable Integer userId) {
        assertSelf(principal, userId);
        List<ClassEntity> classes = resolveClassesForUser(userId).stream().distinct().toList();
        // Tin cuối + chưa đọc của mọi lớp: 2 câu cho cả danh sách (trước: 3 câu mỗi lớp).
        List<String> rooms = classes.stream().map(c -> CLASS_ROOM_PREFIX + c.getId()).toList();
        Map<String, Message> lastByRoom = roomStats.lastMessages(rooms);
        Map<String, Long> unreadByRoom = roomStats.unreadByRoom(userId, rooms);

        var groups = classes.stream()
                .map(c -> {
                    String room = CLASS_ROOM_PREFIX + c.getId();
                    var last = lastByRoom.get(room);
                    java.util.Map<String, Object> row = new java.util.HashMap<>();
                    row.put("classId", c.getId());
                    row.put("className", c.getClassName() != null ? c.getClassName() : ("Class #" + c.getId()));
                    row.put("room", room);
                    row.put("lastMessage", last != null ? previewFor(last.getMessageText(), last) : "");
                    row.put("lastAt", last != null ? last.getSentAt() : null);
                    row.put("unread", unreadByRoom.getOrDefault(room, 0L));
                    return row;
                })
                .sorted((a, b) -> {
                    LocalDateTime ta = (LocalDateTime) a.get("lastAt");
                    LocalDateTime tb = (LocalDateTime) b.get("lastAt");
                    if (ta == null && tb == null) return 0;
                    if (ta == null) return 1;       // lớp chưa có tin xuống dưới
                    if (tb == null) return -1;
                    return tb.compareTo(ta);
                })
                .toList();

        return ResponseEntity.ok(groups);
    }

    /**
     * [APP] REST fallback gửi tin nhóm khi WS không kết nối được.
     * <p>Guard membership trước khi lưu. WS là path chính (xem
     * {@link #sendMessageOverWebSocket}); endpoint này chỉ là dự phòng.</p>
     */
    @Operation(summary = "[APP] Send a message to a class group (REST fallback)")
    @PostMapping("/api/app/chat/groups/{classId}/messages")
    public ResponseEntity<?> sendGroupMessage(@AuthenticationPrincipal User principal,
                                              @PathVariable Integer classId,
                                              @RequestParam Integer senderId,
                                              @RequestParam Integer partnerId,
                                              @Valid @RequestBody SendGroupMessageRequest body) {
        assertSelf(principal, senderId);
        // Chỉ GV phụ trách lớp được gửi tin nhóm; phụ huynh chỉ đọc.
        if (!membership.isClassTeacher(senderId, classId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Only the class teacher can send group messages."));
        }
        String room = CLASS_ROOM_PREFIX + classId;
        Message gm = Message.builder()
                .senderId(senderId)
                .receiverId(null)
                .messageText(body.messageText())
                .attachmentUrl(body.attachmentUrl())
                .attachmentType(body.attachmentType())
                .attachmentName(body.attachmentName())
                .attachmentSizeBytes(body.attachmentSizeBytes())
                .sentAt(LocalDateTime.now())
                .isRead(false)
                .partnerId(classRepository.findById(classId).map(ClassEntity::getPartnerId)
                        .orElseThrow(() -> new ForbiddenException("Class not found.")))
                .roomName(room)
                .build();
        messageRepository.save(gm);

        // Broadcast luôn để client đang subscribe (kể cả người gửi qua REST) thấy ngay.
        messagingTemplate.convertAndSend("/topic/chat/" + room,
                broadcastBody(senderId, resolveUserName(senderId), body.messageText(), gm));
        pushGroupUnreadBumps(classId, senderId);
        pushChatPushGroup(classId, senderId, previewFor(body.messageText(), gm), room);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("room", room, "sentAt", gm.getSentAt().toString()));
    }

    // ══════════════════════════════════════════════════════════════
    //          [BOTH] Room nhóm tổng quát (phòng ban + Nhà trường)
    // ══════════════════════════════════════════════════════════════

    /**
     * [BOTH] Phụ huynh / giáo viên mở hàng đợi "Nhà trường" của mình.
     *
     * <p>Trả về tên room, KHÔNG tạo gì trong DB — room tồn tại kể từ tin đầu tiên.
     * Tạo sẵn một row rỗng cho mỗi phụ huynh nghĩa là lễ tân mở app ra thấy hai nghìn
     * hội thoại trống.</p>
     */
    @Operation(summary = "[BOTH] Room hàng đợi 'Nhà trường' của người dùng hiện tại")
    @GetMapping("/api/app/chat/school-desk")
    public ResponseEntity<?> schoolDesk(@AuthenticationPrincipal User principal) {
        if (principal == null) throw new ForbiddenException("Authentication required.");

        String room = membership.deskRoomFor(principal.getId());
        if (room == null) {
            // Staff và chủ trường là phía TRẢ LỜI hàng đợi, không phải phía hỏi.
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Only parents and teachers have a school desk thread."));
        }
        var last = messageRepository.findFirstByRoomNameOrderBySentAtDesc(room).orElse(null);
        java.util.Map<String, Object> body = new java.util.HashMap<>();
        body.put("room", room);
        // Tên trường để client đặt lên hàng hội thoại. Không có nó, client chỉ còn cách
        // hiện một nhãn i18n cứng ("Nhà trường") — phụ huynh học hai trường thì thấy hai
        // hàng trùng tên.
        var deskRoom = membership.parseDeskRoom(room);
        if (deskRoom != null) {
            partnerRepository.findById(deskRoom.rootId())
                    .ifPresent(p -> body.put("schoolName", p.getName()));
        }
        body.put("lastMessage", last != null ? previewFor(last.getMessageText(), last) : "");
        body.put("lastAt", last != null ? last.getSentAt() : null);
        body.put("unread", computeGroupUnread(principal.getId(), room));
        return ResponseEntity.ok(body);
    }

    /**
     * [BOTH] REST fallback gửi tin vào một room NHÓM bất kỳ (lớp / phòng ban / Nhà trường).
     *
     * <p>WS là đường chính (xem {@link #sendMessageOverWebSocket}); endpoint này cho
     * client chưa kết nối được socket. Guard {@code canSendToRoom} là cùng một luật
     * mà interceptor WS dùng — nhóm lớp vẫn chỉ GV được gửi.</p>
     */
    @Operation(summary = "[BOTH] Gửi tin vào room nhóm (REST fallback)")
    @PostMapping("/api/app/chat/rooms/{roomName}/messages")
    public ResponseEntity<?> sendRoomMessage(@AuthenticationPrincipal User principal,
                                             @PathVariable String roomName,
                                             @RequestParam Integer partnerId,
                                             @Valid @RequestBody SendGroupMessageRequest body) {
        if (principal == null) throw new ForbiddenException("Authentication required.");
        if (!membership.isGroupRoom(roomName)) {
            return ResponseEntity.badRequest().body(Map.of("error", "Not a group room."));
        }
        Integer senderId = principal.getId();
        if (!membership.canSendToRoom(senderId, roomName)) {
            throw new ForbiddenException("You may not post in this room.");
        }

        Integer effectivePartnerId = membership.partnerIdForRoom(roomName);
        if (effectivePartnerId == null) throw new ForbiddenException("Room tenant could not be resolved.");
        Message gm = Message.builder()
                .senderId(senderId)
                .receiverId(null)
                .messageText(body.messageText())
                .attachmentUrl(body.attachmentUrl())
                .attachmentType(body.attachmentType())
                .attachmentName(body.attachmentName())
                .attachmentSizeBytes(body.attachmentSizeBytes())
                .sentAt(LocalDateTime.now())
                .isRead(false)
                .partnerId(effectivePartnerId)
                .roomName(roomName)
                .build();
        messageRepository.save(gm);

        // Broadcast luôn để client đang subscribe (kể cả người gửi qua REST) thấy ngay.
        messagingTemplate.convertAndSend("/topic/chat/" + roomName,
                broadcastBody(senderId, resolveUserName(senderId), body.messageText(), gm));
        notifyRoomMembers(roomName, senderId, previewFor(body.messageText(), gm));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("room", roomName, "sentAt", gm.getSentAt().toString()));
    }

    // ══════════════════════════════════════════════════════════════
    //                      [APP] Mark room as read
    // ══════════════════════════════════════════════════════════════

    /**
     * [APP] Đánh dấu đã đọc 1 room (1-1 hoặc group) cho user.
     * <ul>
     *   <li>Group "class_x": upsert mốc {@code last_read_at = now}.</li>
     *   <li>1-1 "teacher_lo_hi": set {@code is_read=true} cho tin của đối phương gửi cho user.</li>
     * </ul>
     */
    @Operation(summary = "[APP] Mark a chat room as read for a user")
    @PostMapping("/api/app/chat/rooms/{roomName}/read")
    @Transactional
    public ResponseEntity<?> markRoomRead(@AuthenticationPrincipal User principal,
                                          @PathVariable String roomName,
                                          @RequestParam Integer userId) {
        assertSelf(principal, userId);
        // Mọi room nhóm dùng chung mốc last_read_at; chỉ 1-1 mới có cờ is_read trên từng tin.
        if (membership.isGroupRoom(roomName)) {
            if (!membership.isRoomMember(userId, roomName)) {
                throw new ForbiddenException("You are not a member of this room.");
            }
            ChatRoomRead read = chatRoomReadRepository.findByUserIdAndRoomName(userId, roomName)
                    .orElseGet(() -> ChatRoomRead.builder().userId(userId).roomName(roomName).build());
            read.setLastReadAt(LocalDateTime.now());
            chatRoomReadRepository.save(read);
            return ResponseEntity.ok(Map.of("ok", true));
        }

        // 1-1: other = phần id trong room khác userId.
        String[] parts = roomName.split("_", 3);
        if (parts.length != 3 || !"teacher".equals(parts[0])) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid format."));
        }
        try {
            Integer u1 = Integer.parseInt(parts[1]);
            Integer u2 = Integer.parseInt(parts[2]);
            if (!userId.equals(u1) && !userId.equals(u2)) {
                throw new ForbiddenException("You are not part of this conversation.");
            }
            Integer other = userId.equals(u1) ? u2 : u1;
            int updated = messageRepository.markThreadRead(userId, other);
            return ResponseEntity.ok(Map.of("ok", true, "updated", updated));
        } catch (NumberFormatException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid room IDs."));
        }
    }

    /**
     * [APP] Tổng số tin chưa đọc (1-1 + group) — badge đỏ trên tab chat.
     */
    @Operation(summary = "[APP] Total unread message count for a user (1-1 + groups)")
    @GetMapping("/api/app/chat/unread-total/{userId}")
    public ResponseEntity<?> getUnreadTotal(@AuthenticationPrincipal User principal,
                                           @PathVariable Integer userId) {
        assertSelf(principal, userId);
        long oneToOne = messageRepository.countByReceiverIdAndIsReadFalse(userId);
        // groupRoomsOf() gom cả nhóm lớp, kênh phòng ban và hàng đợi lễ tân — badge phải
        // đếm hết, nếu không staff sẽ thấy chấm đỏ biến mất mà tin vẫn nằm đó.
        // 1 câu đếm cho mọi room (trước: 2 câu mỗi room — mà endpoint này bị gọi lại mỗi khi
        // có tin nhóm mới, từ app của MỌI thành viên).
        long group = roomStats.unreadByRoom(userId, membership.groupRoomsOf(userId)).values().stream()
                .mapToLong(Long::longValue)
                .sum();
        return ResponseEntity.ok(Map.of("count", oneToOne + group));
    }

    /** Group unread của user: tin của người khác gửi sau mốc đã đọc (chưa đọc → tất cả). */
    private long computeGroupUnread(Integer userId, String room) {
        return chatRoomReadRepository.findByUserIdAndRoomName(userId, room)
                .map(r -> messageRepository.countByRoomNameAndSenderIdNotAndSentAtAfter(room, userId, r.getLastReadAt()))
                .orElseGet(() -> messageRepository.countByRoomNameAndSenderIdNot(room, userId));
    }

    // ══════════════════════════════════════════════════════════════
    //                   [APP] Class meetings (lịch họp lớp)
    // ══════════════════════════════════════════════════════════════

    /**
     * [APP] GV tạo lịch họp cho lớp. Chỉ GV phụ trách lớp được tạo (như gửi tin
     * nhóm). Sau khi tạo: nhúng card lịch vào group chat (1 message row có
     * meetingId) + broadcast realtime + unread bump + OS push cho phụ huynh.
     */
    @Operation(summary = "[APP] Teacher creates a class meeting (posts a card into the class chat)")
    @PostMapping("/api/app/chat/groups/{classId}/meetings")
    public ResponseEntity<?> createMeeting(@AuthenticationPrincipal User principal,
                                           @PathVariable Integer classId,
                                           @RequestParam Integer senderId,
                                           @RequestParam Integer partnerId,
                                           @Valid @RequestBody com.moovpark.moovparkbackend.dto.request.ClassMeetingRequests.CreateMeetingRequest body) {
        assertSelf(principal, senderId);
        if (!membership.isClassTeacher(senderId, classId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Only the class teacher can create meetings."));
        }
        Integer effectivePartnerId = classRepository.findById(classId).map(ClassEntity::getPartnerId)
                .orElseThrow(() -> new ForbiddenException("Class not found."));
        var meeting = meetingService.create(classId, senderId, effectivePartnerId, body);

        // Card lịch nhúng chat: message row link meeting, text = tiêu đề (làm preview).
        String room = CLASS_ROOM_PREFIX + classId;
        Message card = Message.builder()
                .senderId(senderId)
                .receiverId(null)
                .messageText(meeting.getTitle())
                .sentAt(LocalDateTime.now())
                .isRead(false)
                .partnerId(effectivePartnerId)
                .roomName(room)
                .meetingId(meeting.getId())
                .build();
        messageRepository.save(card);

        var summary = meetingService.toSummary(meeting, senderId);
        Map<String, Object> broadcast = new java.util.HashMap<>();
        broadcast.put("senderId", senderId);
        broadcast.put("senderName", resolveUserName(senderId));
        broadcast.put("messageText", meeting.getTitle());
        broadcast.put("sentAt", card.getSentAt().toString());
        broadcast.put("meetingId", meeting.getId());
        broadcast.put("meeting", summary);
        messagingTemplate.convertAndSend("/topic/chat/" + room, broadcast);

        pushGroupUnreadBumps(classId, senderId);
        // Thông báo lịch mới: bell notification (type=parent, scope theo lớp) +
        // OneSignal push tới phụ huynh. Thay cho chat-push để tránh 2 lớp OS push
        // (card đã broadcast realtime + badge unread ở trên).
        notificationService.sendMeetingNotification(
                classId, effectivePartnerId, meeting.getTitle(), meeting.getMeetingAt(), resolveUserName(senderId), false);
        return ResponseEntity.status(HttpStatus.CREATED).body(summary);
    }

    /** [APP] Danh sách lịch họp của lớp — tab lịch. Guard membership. */
    @Operation(summary = "[APP] List meetings of a class")
    @GetMapping("/api/app/chat/groups/{classId}/meetings")
    public ResponseEntity<?> listMeetings(@AuthenticationPrincipal User principal,
                                          @PathVariable Integer classId,
                                          @RequestParam Integer userId) {
        assertSelf(principal, userId);
        if (!membership.isClassMember(userId, classId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Not a member of this class."));
        }
        return ResponseEntity.ok(meetingService.list(classId, userId));
    }

    /** [APP] RSVP "sẽ tham gia". Member của lớp (kể cả GV) được RSVP. */
    @Operation(summary = "[APP] RSVP going to a meeting")
    @PostMapping("/api/app/chat/meetings/{meetingId}/rsvp")
    public ResponseEntity<?> rsvpMeeting(@AuthenticationPrincipal User principal,
                                         @PathVariable Integer meetingId,
                                         @RequestParam Integer userId) {
        assertSelf(principal, userId);
        var meeting = meetingService.find(meetingId);
        if (meeting == null) return ResponseEntity.notFound().build();
        if (!membership.isClassMember(userId, meeting.getClassId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Not a member of this class."));
        }
        meetingService.rsvp(meetingId, userId);
        return ResponseEntity.ok(meetingService.toSummary(meeting, userId));
    }

    /** [APP] Huỷ RSVP. */
    @Operation(summary = "[APP] Cancel RSVP for a meeting")
    @DeleteMapping("/api/app/chat/meetings/{meetingId}/rsvp")
    public ResponseEntity<?> unrsvpMeeting(@AuthenticationPrincipal User principal,
                                           @PathVariable Integer meetingId,
                                           @RequestParam Integer userId) {
        assertSelf(principal, userId);
        var meeting = meetingService.find(meetingId);
        if (meeting == null) return ResponseEntity.notFound().build();
        if (!membership.isClassMember(userId, meeting.getClassId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Not a member of this class."));
        }
        meetingService.unrsvp(meetingId, userId);
        return ResponseEntity.ok(meetingService.toSummary(meeting, userId));
    }

    /** [APP] Danh sách ai sẽ đi — chỉ GV phụ trách lớp xem được. */
    @Operation(summary = "[APP] List attendees who RSVP'd (teacher only)")
    @GetMapping("/api/app/chat/meetings/{meetingId}/rsvps")
    public ResponseEntity<?> meetingAttendees(@AuthenticationPrincipal User principal,
                                              @PathVariable Integer meetingId,
                                              @RequestParam Integer userId) {
        assertSelf(principal, userId);
        var meeting = meetingService.find(meetingId);
        if (meeting == null) return ResponseEntity.notFound().build();
        if (!membership.isClassTeacher(userId, meeting.getClassId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Only the class teacher can view attendees."));
        }
        return ResponseEntity.ok(meetingService.attendees(meetingId));
    }

    @Operation(summary = "[APP] Build a private parent-meeting brief from approved growth profiles")
    @GetMapping("/api/app/chat/meetings/{meetingId}/brief")
    public ResponseEntity<?> meetingBrief(@AuthenticationPrincipal User principal,
                                          @PathVariable Integer meetingId,
                                          @RequestParam Integer userId) {
        assertSelf(principal, userId);
        var meeting = meetingService.find(meetingId);
        if (meeting == null) return ResponseEntity.notFound().build();
        if (!membership.isClassTeacher(userId, meeting.getClassId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Only the class teacher can view meeting briefs."));
        }
        return ResponseEntity.ok(meetingService.brief(meetingId));
    }

    // ──────────────────────── Group helpers ────────────────────────

    /** Lớp mà user được tham gia group chat: GV dạy lớp + lớp con đang theo (phụ huynh). */
    private List<ClassEntity> resolveClassesForUser(Integer userId) {
        List<ClassEntity> result = new java.util.ArrayList<>();

        teacherRepository.findByUserId(userId).ifPresent(t ->
                result.addAll(classRepository.findByTeacherId(t.getId())));

        parentRepository.findByUserId(userId).ifPresent(p -> {
            // Phụ huynh: lớp suy ra qua con (Student.parentId + student_classes),
            // KHÔNG qua parent_classes (bảng rỗng). Xem ChatMembershipService.
            List<Integer> classIds = membership.classIdsOfParent(p.getId());
            if (!classIds.isEmpty()) {
                result.addAll(classRepository.findAllById(classIds));
            }
        });

        return result;
    }

    /**
     * Push realtime "có tin mới" cho 1 user → FE shell reload badge unread.
     *
     * <p>Topic {@code /topic/chat/unread-<userId>}. Payload chỉ là một cú đánh thức,
     * không mang nội dung tin. {@code ChatChannelInterceptor} bắt {@code userId} trong
     * tên topic phải trùng người đang subscribe — mọi client đều nghe topic của chính
     * mình, nên đừng đổi sang một định danh khác {@code users.id}.</p>
     */
    private void pushUnreadBump(Integer userId) {
        if (userId == null) return;
        messagingTemplate.convertAndSend("/topic/chat/unread-" + userId, Map.of("bump", true));
    }

    /** Push bump cho mọi thành viên lớp trừ người gửi. */
    private void pushGroupUnreadBumps(Integer classId, Integer senderId) {
        for (Integer uid : membership.classMemberUserIds(classId)) {
            if (!uid.equals(senderId)) pushUnreadBump(uid);
        }
    }

    /**
     * OS push (OneSignal) tin nhóm tới mọi thành viên lớp trừ người gửi. Tiêu đề
     * kèm tên lớp + người gửi để recipient biết ngữ cảnh ngoài app.
     */
    private void pushChatPushGroup(Integer classId, Integer senderId, String previewBody, String room) {
        List<Integer> recipients = membership.classMemberUserIds(classId).stream()
                .filter(uid -> !uid.equals(senderId))
                .toList();
        if (recipients.isEmpty()) return;
        String className = classRepository.findById(classId)
                .map(ClassEntity::getClassName).filter(n -> n != null && !n.isBlank())
                .orElse("#" + classId);
        String heading = resolveUserName(senderId) + " · " + className;
        notificationService.pushChatMessage(heading, previewBody, room, recipients);
    }

    /**
     * Bump unread + OS push cho mọi thành viên room nhóm trừ người gửi.
     *
     * <p>Tiêu đề mang ngữ cảnh của room, vì ngoài app người nhận chỉ thấy dòng đó:
     * nhóm lớp thì kèm tên lớp, kênh phòng ban kèm tên phòng, hàng đợi lễ tân thì
     * nói rõ đây là tin gửi tới trường.</p>
     */
    private void notifyRoomMembers(String room, Integer senderId, String previewBody) {
        List<Integer> recipients = membership.roomMemberUserIds(room).stream()
                .filter(uid -> !uid.equals(senderId))
                .toList();
        if (recipients.isEmpty()) return;

        recipients.forEach(this::pushUnreadBump);
        notificationService.pushChatMessage(roomHeading(room, senderId), previewBody, room, recipients);
    }

    /** Dòng tiêu đề notification cho một room nhóm. */
    private String roomHeading(String room, Integer senderId) {
        String sender = resolveUserName(senderId);

        Integer classId = membership.parseClassId(room);
        if (classId != null) {
            String className = classRepository.findById(classId)
                    .map(ClassEntity::getClassName).filter(n -> n != null && !n.isBlank())
                    .orElse("#" + classId);
            return sender + " · " + className;
        }
        var dept = membership.parseDeptRoom(room);
        if (dept != null) {
            return sender + " · " + dept.role().name();
        }
        if (membership.isDeskRoom(room)) {
            // Tên trường (root) thay cho chữ "Nhà trường" cứng — dùng được ở mọi ngôn ngữ của người nhận.
            var desk = membership.parseDeskRoom(room);
            String school = desk == null ? null : partnerRepository.findById(desk.rootId())
                    .map(p -> p.getName()).filter(n -> n != null && !n.isBlank()).orElse(null);
            return school != null ? sender + " · " + school : sender;
        }
        return sender;
    }

    /** Rút gọn nội dung tin cho notification (tránh body quá dài). */
    private String preview(String text) {
        if (text == null) return "";
        String s = text.strip();
        return s.length() > 140 ? s.substring(0, 140) + "…" : s;
    }

    /** Tên hiển thị của 1 userId (teacher hoặc parent). "Unknown" nếu không tìm thấy. */
    @FunctionalInterface
    private interface HistoryPage {
        List<Message> load(LocalDateTime beforeAt, Integer beforeId, org.springframework.data.domain.Pageable page);
    }

    /**
     * Trang lịch sử mới → cũ. Cursor {@code before} chỉ được dùng khi tin đó thuộc ĐÚNG room/luồng đang
     * xem — không thì coi như không có cursor (không để lộ mốc thời gian của tin ở room khác).
     */
    private List<Message> withCursor(Integer before, String room, List<Integer> pair, HistoryPage loader, int limit) {
        int size = Math.max(1, Math.min(limit, 200));
        LocalDateTime beforeAt = null;
        Integer beforeId = null;
        if (before != null) {
            Message cursor = messageRepository.findById(before).orElse(null);
            boolean sameThread = cursor != null && (room != null
                    ? room.equals(cursor.getRoomName())
                    : cursor.getRoomName() == null && pair.contains(cursor.getSenderId()) && pair.contains(cursor.getReceiverId()));
            if (sameThread && cursor.getSentAt() != null) {
                beforeAt = cursor.getSentAt();
                beforeId = cursor.getId();
            }
        }
        return loader.load(beforeAt, beforeId, org.springframework.data.domain.PageRequest.of(0, size));
    }

    private static List<Message> oldestFirst(List<Message> newestFirst) {
        List<Message> out = new java.util.ArrayList<>(newestFirst);
        java.util.Collections.reverse(out);
        return out;
    }

    private String resolveUserName(Integer userId) {
        return userNameResolver.resolve(userId);
    }

    /**
     * Inline DTO cho WebSocket payload — không dùng ở REST nên co-locate ở đây.
     * attachment* nullable: tin có thể chỉ mang text (đính kèm null) hoặc chỉ ảnh
     * (text null). {@code "image"}/{@code "file"} ở attachmentType quyết định render.
     */
    public record ChatMessageRequest(String roomName, Integer senderId, String messageText,
                                     Integer partnerId,
                                     String attachmentUrl, String attachmentType, String attachmentName,
                                     Long attachmentSizeBytes) {}

    /**
     * Body REST fallback gửi tin nhóm. messageText KHÔNG còn bắt buộc — một tin có
     * thể chỉ mang đính kèm. Ràng buộc "text HOẶC đính kèm" ở {@link #hasContent()}.
     */
    public record SendGroupMessageRequest(String messageText,
                                          String attachmentUrl, String attachmentType, String attachmentName,
                                          Long attachmentSizeBytes) {
        @jakarta.validation.constraints.AssertTrue(message = "A message needs text or an attachment")
        public boolean hasContent() {
            return (messageText != null && !messageText.isBlank())
                    || (attachmentUrl != null && !attachmentUrl.isBlank());
        }
    }

    // ──────────────────────── Attachment helpers ────────────────────────

    /**
     * Payload broadcast cho một tin. Dùng {@link java.util.HashMap} chứ KHÔNG
     * {@code Map.of} vì {@code Map.of} ném NPE khi value null — mà attachment và
     * senderName đều có thể null. senderName null (1-1) thì bỏ hẳn khỏi payload.
     */
    private Map<String, Object> broadcastBody(Integer senderId, String senderName, String text, Message m) {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("senderId", senderId);
        if (senderName != null) body.put("senderName", senderName);
        body.put("messageText", text != null ? text : "");
        body.put("sentAt", m.getSentAt().toString());
        putAttachment(body, m);
        return body;
    }

    /** Nhét attachment* vào một row/payload khi tin có đính kèm. */
    private void putAttachment(Map<String, Object> body, Message m) {
        if (m.getAttachmentUrl() != null) {
            body.put("attachmentUrl", m.getAttachmentUrl());
            body.put("attachmentType", m.getAttachmentType());
            body.put("attachmentName", m.getAttachmentName());
        }
    }

    /**
     * Dòng preview cho notification/last-message: ưu tiên text; nếu chỉ có đính kèm
     * thì mô tả tệp (📷 ảnh / 📎 tên) — ngoài app người nhận chỉ thấy dòng này.
     */
    /**
     * Preview cho danh sách hội thoại + nội dung push. Tin chỉ có tệp đính kèm: chỉ emoji (+ tên tệp) — không chữ, vì
     * một chuỗi này đi tới mọi ngôn ngữ của app (trước đây "📷 Ảnh" / "📎 Tệp" lộ tiếng Việt ở app tiếng Anh, Thái...).
     */
    private String previewFor(String text, Message m) {
        if (text != null && !text.isBlank()) return preview(text);
        if (m.getAttachmentUrl() != null) {
            return "image".equals(m.getAttachmentType())
                    ? "📷"
                    : m.getAttachmentName() != null ? "📎 " + m.getAttachmentName() : "📎";
        }
        return preview(text);
    }
}
