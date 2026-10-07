package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.SchoolChatResponses.DeptChannel;
import com.moovpark.moovparkbackend.dto.response.SchoolChatResponses.DeskThread;
import com.moovpark.moovparkbackend.dto.response.SchoolChatResponses.ParentContact;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Message;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.ChatRoomReadRepository;
import com.moovpark.moovparkbackend.repositories.MessageRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Mặt tiền chat của school-web: kênh phòng ban, hàng đợi "Nhà trường", danh bạ phụ huynh.
 *
 * <p>Không tự đặt luật quyền — mọi câu hỏi "ai được vào đâu" chuyển cho
 * {@link ChatMembershipService}, cùng nguồn với guard REST và guard WebSocket.</p>
 */
@Service
@RequiredArgsConstructor
public class SchoolChatService {

    private final ChatMembershipService membership;
    private final ChatUserNameResolver userNameResolver;
    private final ChatRoomStatsService roomStats;
    private final CallerContextService callerContextService;
    private final MessageRepository messageRepository;
    private final ChatRoomReadRepository chatRoomReadRepository;
    private final PartnerRepository partnerRepository;
    private final ParentRepository parentRepository;
    private final com.moovpark.moovparkbackend.utils.PhoneBlindIndex phoneBlindIndex;

    /** Trần kết quả danh bạ — dropdown, không phải trang duyệt. */
    private static final int CONTACT_LIMIT = 20;

    /**
     * Kênh phòng ban caller vào được.
     *
     * <p>Staff thấy đúng một kênh: phòng của mình. Chủ trường thấy mọi phòng của node
     * mình — họ chịu trách nhiệm về những gì nhân viên nói nhân danh trường.</p>
     */
    @Transactional(readOnly = true)
    public List<DeptChannel> deptChannels(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        Integer userId = user.getId();

        List<StaffRole> roles = ctx.isOwner()
                ? List.of(StaffRole.values())
                : ctx.role() != null ? List.of(ctx.role()) : List.of();

        String partnerName = partnerRepository.findById(ctx.partnerId()).map(Partner::getName).orElse(null);

        // Tin cuối + chưa đọc của mọi kênh: 2 câu (trước: 3 câu mỗi kênh).
        List<String> rooms = roles.stream().map(role -> ChatMembershipService.deptRoom(ctx.partnerId(), role)).toList();
        Map<String, Message> lastByRoom = roomStats.lastMessages(rooms);
        Map<String, Long> unreadByRoom = roomStats.unreadByRoom(userId, rooms);

        List<DeptChannel> out = new ArrayList<>(roles.size());
        for (StaffRole role : roles) {
            String room = ChatMembershipService.deptRoom(ctx.partnerId(), role);
            Message last = lastByRoom.get(room);
            out.add(DeptChannel.builder()
                    .room(room)
                    .role(role.name())
                    .partnerId(ctx.partnerId())
                    .partnerName(partnerName)
                    .lastMessage(last != null && last.getMessageText() != null ? last.getMessageText() : "")
                    .lastAt(fmt(last != null ? last.getSentAt() : null))
                    .unread(unreadByRoom.getOrDefault(room, 0L))
                    .build());
        }
        return out;
    }

    /**
     * Hàng đợi "Nhà trường": phụ huynh / giáo viên đã nhắn tới trường.
     *
     * <p>Chỉ lễ tân và chủ trường. Sắp theo tin cuối, mới nhất trước — và cờ
     * {@code awaiting} nói ai đang chờ, thứ mà "số tin chưa đọc" không nói được: một
     * lễ tân đã MỞ tin ra đọc rồi bỏ đó vẫn để phụ huynh chờ.</p>
     */
    @Transactional(readOnly = true)
    public List<DeskThread> deskThreads(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        requireFrontDeskAccess(ctx);

        Integer userId = user.getId();
        List<DeskThread> out = new ArrayList<>();

        // Tin cuối, chưa đọc, tên người hỏi: mỗi loại 1 câu cho cả hàng đợi (trước: 3–5 câu mỗi luồng).
        List<String> rooms = membership.visibleDeskRooms(userId, ctx.rootId());
        Map<String, Message> lastByRoom = roomStats.lastMessages(rooms);
        Map<String, Long> unreadByRoom = roomStats.unreadByRoom(userId, rooms);
        Map<Integer, String> askerNames = userNameResolver.resolveAll(rooms.stream()
                .map(membership::parseDeskRoom)
                .filter(java.util.Objects::nonNull)
                .map(ChatMembershipService.DeskRoom::askerUserId)
                .toList());

        for (String room : rooms) {
            var parsed = membership.parseDeskRoom(room);
            if (parsed == null) continue;

            Message last = lastByRoom.get(room);
            boolean awaiting = last != null && parsed.askerUserId().equals(last.getSenderId());

            out.add(DeskThread.builder()
                    .room(room)
                    .askerUserId(parsed.askerUserId())
                    .askerName(parsed.askerUserId() == null
                            ? userNameResolver.resolve(null) : askerNames.get(parsed.askerUserId()))
                    .lastMessage(last != null && last.getMessageText() != null ? last.getMessageText() : "")
                    .lastAt(fmt(last != null ? last.getSentAt() : null))
                    .unread(unreadByRoom.getOrDefault(room, 0L))
                    .awaiting(awaiting)
                    .build());
        }

        // Người đang chờ lên trước; trong cùng nhóm thì tin mới nhất trước.
        out.sort((a, b) -> {
            if (a.awaiting() != b.awaiting()) return a.awaiting() ? -1 : 1;
            if (a.lastAt() == null) return 1;
            if (b.lastAt() == null) return -1;
            return b.lastAt().compareTo(a.lastAt());
        });
        return out;
    }

    /**
     * Danh bạ phụ huynh trong tenant — để staff CHỦ ĐỘNG mở hội thoại 1-1.
     *
     * <p>Trước đây staff chỉ trả lời được phụ huynh đã nhắn trước: danh sách hội thoại
     * dựng từ bảng {@code messages}, nên phụ huynh chưa từng nhắn là phụ huynh không
     * tồn tại. Gọi điện tư vấn xong muốn gửi bảng giá qua chat thì không có đường.</p>
     */
    @Transactional(readOnly = true)
    public List<ParentContact> parentDirectory(User user, String query) {
        CallerContext ctx = callerContextService.resolve(user);
        Integer callerUserId = user.getId();
        String q = query != null ? query.trim() : "";

        var phoneTerms = phoneBlindIndex.searchTerms(q);
        List<Parent> parents = parentRepository.searchByPartnerId(
                ctx.rootId(), q, phoneTerms.phoneHash(), phoneTerms.phoneTail(),
                com.moovpark.moovparkbackend.utils.IdentityBlindIndex.searchHash(q), PageRequest.of(0, CONTACT_LIMIT));

        return parents.stream()
                .map(p -> ParentContact.builder()
                        .parentId(p.getId())
                        .userId(p.getUserId())
                        .fullName(p.getFullName())
                        .phone(p.getPhone())
                        .email(p.getEmail())
                        .room(p.getUserId() != null ? oneToOneRoom(callerUserId, p.getUserId()) : null)
                        .build())
                .toList();
    }

    // ─────────────────────────── Helpers ───────────────────────────

    /**
     * Room 1-1 {@code teacher_<lo>_<hi>} — id nhỏ trước.
     *
     * <p>Tên "teacher_" là di sản từ thời chỉ có GV ↔ phụ huynh. Đổi tên bây giờ sẽ
     * làm mọi thread cũ không tìm lại được, nên nó ở lại như một cái tên riêng.</p>
     */
    private static String oneToOneRoom(Integer a, Integer b) {
        int lo = Math.min(a, b);
        int hi = Math.max(a, b);
        return "teacher_" + lo + "_" + hi;
    }

    /** Lễ tân hoặc chủ trường. Ai khác nhìn hàng đợi là nhìn hội thoại riêng của phụ huynh. */
    private void requireFrontDeskAccess(CallerContext ctx) {
        boolean allowed = ctx.isOwner() || ctx.role() == ChatMembershipService.FRONT_DESK_ROLE;
        if (!allowed) {
            throw new ForbiddenException("Only reception staff and the school owner can read the school desk.");
        }
    }

    private static String fmt(LocalDateTime t) {
        return t != null ? t.toString() : null;
    }
}
