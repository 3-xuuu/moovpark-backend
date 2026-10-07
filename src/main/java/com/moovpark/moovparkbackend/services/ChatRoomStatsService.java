package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Message;
import com.moovpark.moovparkbackend.repositories.MessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tin cuối + số chưa đọc cho NHIỀU room / hội thoại cùng lúc.
 *
 * <p>WHY: danh sách nhóm, badge chưa đọc, hộp thư hỗ trợ, kênh phòng ban, hàng đợi lễ tân
 * trước đây mỗi room gọi 2–3 câu riêng (tin cuối + đọc mốc + đếm) → N+1 theo số room, lại bị
 * nhân lên vì mỗi tin nhóm làm app của mọi thành viên gọi lại badge
 * (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.1). Ở đây mỗi loại số liệu là 1 câu cho cả danh sách,
 * cùng luật đếm với các derived query cũ trong {@link MessageRepository}.</p>
 */
@Service
@RequiredArgsConstructor
public class ChatRoomStatsService {

    private final MessageRepository messageRepository;

    /** Tin mới nhất của mỗi room; room chưa có tin không có trong map. */
    public Map<String, Message> lastMessages(Collection<String> rooms) {
        Set<String> distinct = distinct(rooms);
        Map<String, Message> out = new HashMap<>();
        if (distinct.isEmpty()) return out;
        List<Integer> ids = messageRepository.findLatestIdPerRoom(distinct);
        if (ids.isEmpty()) return out;
        for (Message m : messageRepository.findAllById(ids)) out.put(m.getRoomName(), m);
        return out;
    }

    /** Số tin chưa đọc của {@code userId} theo room; room không có tin chưa đọc không có trong map. */
    public Map<String, Long> unreadByRoom(Integer userId, Collection<String> rooms) {
        Set<String> distinct = distinct(rooms);
        Map<String, Long> out = new HashMap<>();
        if (userId == null || distinct.isEmpty()) return out;
        for (Object[] row : messageRepository.countUnreadPerRoom(userId, distinct)) {
            out.put((String) row[0], ((Number) row[1]).longValue());
        }
        return out;
    }

    /** Tin 1-1 chưa đọc gửi cho {@code receiverId}, theo người gửi. */
    public Map<Integer, Long> unreadDirectBySender(Integer receiverId) {
        Map<Integer, Long> out = new HashMap<>();
        if (receiverId == null) return out;
        for (Object[] row : messageRepository.countUnreadDirectBySender(receiverId)) {
            if (row[0] != null) out.put((Integer) row[0], ((Number) row[1]).longValue());
        }
        return out;
    }

    private static Set<String> distinct(Collection<String> rooms) {
        Set<String> out = new LinkedHashSet<>();
        if (rooms != null) for (String r : rooms) if (r != null) out.add(r);
        return out;
    }
}
