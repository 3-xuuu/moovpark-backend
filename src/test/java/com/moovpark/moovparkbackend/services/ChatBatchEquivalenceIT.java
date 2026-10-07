package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassMeeting;
import com.moovpark.moovparkbackend.models.Message;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.ChatRoomReadRepository;
import com.moovpark.moovparkbackend.repositories.ClassMeetingRepository;
import com.moovpark.moovparkbackend.repositories.MessageRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Các bản batch của chat (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.1, §8) phải cho ĐÚNG kết quả
 * như cách tính từng phần tử cũ. Mỗi test chạy cả hai cách trên cùng dữ liệu rồi so sánh.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ChatBatchEquivalenceIT {

    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    @Autowired UserRepository userRepository;
    @Autowired MessageRepository messageRepository;
    @Autowired ChatRoomReadRepository chatRoomReadRepository;
    @Autowired ClassMeetingRepository meetingRepository;
    @Autowired ChatRoomStatsService roomStats;
    @Autowired ChatUserNameResolver nameResolver;
    @Autowired ChatMembershipService membership;
    @Autowired ClassMeetingService meetingService;

    private int root;
    private int branchSelf;
    private int branchThird;
    private final Map<String, Integer> u = new HashMap<>();
    private final List<String> groupRooms = new ArrayList<>();
    private final LocalDateTime t0 = LocalDateTime.of(2026, 10, 1, 8, 0);

    @BeforeEach
    void seed() {
        // Bỏ kiểm FK cho phần lịch họp (class_id/teacher_id) — chỉ trong transaction của test.
        jdbc.execute("SET LOCAL session_replication_role = replica");
        root = partner("COMPLEX", null, "ROOT");
        branchSelf = partner("PARTNER", root, "ROOT");
        branchThird = partner("PARTNER", root, "THIRD_PARTY");

        for (String k : List.of("viewer", "teacher", "teacherNoName", "parent", "parent2", "plainUser",
                "noNameUser", "staffDesk", "staffAcademic", "ownerSelf", "ownerRoot", "stranger")) {
            u.put(k, user(k, k.equals("noNameUser") ? null : "User " + k));
        }
        jdbc.update("INSERT INTO teachers (user_id, full_name, root_tenant_id, is_active, show_on_web) VALUES (?, 'Teacher One', ?, true, false)", u.get("teacher"), root);
        jdbc.update("INSERT INTO teachers (user_id, full_name, root_tenant_id, is_active, show_on_web) VALUES (?, NULL, ?, true, false)", u.get("teacherNoName"), root);
        // teacherNoName cũng có hồ sơ phụ huynh: tên rơi xuống Parent như Optional.map(...).or(...).
        int pNoName = parent(u.get("teacherNoName"), "Parent Of NoName");
        int p1 = parent(u.get("parent"), "Parent One");
        int p2 = parent(u.get("parent2"), "Parent Two");
        student(p1, branchSelf);
        student(p1, null);
        student(p2, branchThird);
        student(pNoName, null);
        jdbc.update("INSERT INTO staffs (partner_id, user_id, role, is_active) VALUES (?, ?, 'RECEPTION', true)", root, u.get("staffDesk"));
        jdbc.update("INSERT INTO staffs (partner_id, user_id, role, is_active) VALUES (?, ?, 'ACADEMIC', true)", branchSelf, u.get("staffAcademic"));
        jdbc.update("UPDATE partners SET user_id = ? WHERE id = ?", u.get("ownerSelf"), branchSelf);
        jdbc.update("UPDATE partners SET user_id = ? WHERE id = ?", u.get("ownerRoot"), root);

        // Room nhóm: 3 room có tin, 1 room trống.
        for (int i = 1; i <= 4; i++) groupRooms.add("class_" + (900000 + i));
        int minute = 0;
        for (String room : groupRooms.subList(0, 3)) {
            for (String sender : List.of("teacher", "viewer", "parent", "teacher")) {
                msg(u.get(sender), null, room, t0.plusMinutes(++minute), false);
            }
        }
        msg(null, null, groupRooms.get(0), t0.plusMinutes(++minute), false); // sender NULL: không tính unread
        chatRoomReadRepository.save(com.moovpark.moovparkbackend.models.ChatRoomRead.builder()
                .userId(u.get("viewer")).roomName(groupRooms.get(0)).lastReadAt(t0.plusMinutes(2)).build());
        chatRoomReadRepository.save(com.moovpark.moovparkbackend.models.ChatRoomRead.builder()
                .userId(u.get("viewer")).roomName(groupRooms.get(1)).lastReadAt(t0.plusMinutes(100)).build());

        // 1-1 của viewer với nhiều người, có tin đã đọc và chưa đọc.
        for (String other : List.of("teacher", "parent", "plainUser", "staffDesk", "ownerSelf", "noNameUser")) {
            msg(u.get(other), u.get("viewer"), null, t0.plusMinutes(++minute), false);
            msg(u.get("viewer"), u.get(other), null, t0.plusMinutes(++minute), true);
            msg(u.get(other), u.get("viewer"), null, t0.plusMinutes(++minute), other.length() % 2 == 0);
        }

        // Hàng đợi lễ tân: phụ huynh có con ở chi nhánh tự vận hành, ở chi nhánh đối tác, và giáo viên.
        for (String asker : List.of("parent", "parent2", "teacher", "teacherNoName", "staffDesk")) {
            msg(u.get(asker), null, ChatMembershipService.deskRoom(root, u.get(asker)), t0.plusMinutes(++minute), false);
        }
        em.flush();
        em.clear();
    }

    @Test
    @DisplayName("Tin cuối + chưa đọc theo room: batch = từng room")
    void roomStats_matchPerRoomQueries() {
        Map<String, Message> last = roomStats.lastMessages(groupRooms);
        Map<String, Long> unread = roomStats.unreadByRoom(u.get("viewer"), groupRooms);
        for (String room : groupRooms) {
            Integer oldLast = messageRepository.findFirstByRoomNameOrderBySentAtDesc(room).map(Message::getId).orElse(null);
            assertThat(last.containsKey(room) ? last.get(room).getId() : null).as(room).isEqualTo(oldLast);
            long oldUnread = chatRoomReadRepository.findByUserIdAndRoomName(u.get("viewer"), room)
                    .map(r -> messageRepository.countByRoomNameAndSenderIdNotAndSentAtAfter(room, u.get("viewer"), r.getLastReadAt()))
                    .orElseGet(() -> messageRepository.countByRoomNameAndSenderIdNot(room, u.get("viewer")));
            assertThat(unread.getOrDefault(room, 0L)).as(room).isEqualTo(oldUnread);
        }
    }

    @Test
    @DisplayName("Phân trang lịch sử: ghép các trang (cursor sentAt,id) = toàn bộ lịch sử cũ, kể cả tin trùng giờ")
    void historyPages_concatenateToFullHistory() {
        String room = groupRooms.get(2);
        LocalDateTime tie = t0.plusDays(3);
        msg(u.get("teacher"), null, room, tie, false);
        msg(u.get("parent"), null, room, tie, false);
        msg(u.get("viewer"), null, room, tie, false);
        em.flush();
        em.clear();

        List<Integer> expected = messageRepository.findByRoomNameOrderBySentAtAsc(room).stream().map(Message::getId).toList();
        List<Integer> collected = new ArrayList<>();
        var page = org.springframework.data.domain.PageRequest.of(0, 2);
        List<Message> batch = messageRepository.findByRoomNameOrderBySentAtDescIdDesc(room, page);
        while (!batch.isEmpty()) {
            batch.forEach(m -> collected.add(0, m.getId()));
            Message oldest = batch.get(batch.size() - 1);
            batch = messageRepository.pageRoomHistory(room, oldest.getSentAt(), oldest.getId(), page);
        }
        // Thứ tự trong cùng sent_at của bản cũ không định nghĩa → so theo tập + thứ tự thời gian.
        assertThat(collected).containsExactlyInAnyOrderElementsOf(expected);
        assertThat(collected).doesNotHaveDuplicates();

        Integer a = u.get("viewer"), b = u.get("teacher");
        List<Integer> thread = messageRepository.findThreadBetween(a, b).stream().map(Message::getId).toList();
        List<Integer> threadPaged = new ArrayList<>();
        List<Message> tb = messageRepository.pageThreadLatest(a, b, page);
        while (!tb.isEmpty()) {
            tb.forEach(m -> threadPaged.add(0, m.getId()));
            Message oldest = tb.get(tb.size() - 1);
            tb = messageRepository.pageThreadBetween(a, b, oldest.getSentAt(), oldest.getId(), page);
        }
        assertThat(threadPaged).isEqualTo(thread);
    }

    @Test
    @DisplayName("Hội thoại 1-1: tin mới nhất mỗi đối phương + chưa đọc theo người gửi = cách cũ")
    void directConversations_matchOldAlgorithm() {
        Integer viewer = u.get("viewer");
        Map<Integer, Integer> oldLatest = messageRepository.findConversationByUserId(viewer).stream()
                .filter(m -> m.getSenderId() != null && m.getReceiverId() != null)
                .collect(Collectors.toMap(
                        m -> m.getSenderId().equals(viewer) ? m.getReceiverId() : m.getSenderId(),
                        m -> m,
                        (a, b) -> b.getSentAt().isAfter(a.getSentAt()) ? b : a))
                .entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().getId()));
        Map<Integer, Integer> newLatest = new HashMap<>();
        for (Message m : messageRepository.findAllById(messageRepository.findLatestDirectIdPerCounterpart(viewer))) {
            newLatest.put(m.getSenderId().equals(viewer) ? m.getReceiverId() : m.getSenderId(), m.getId());
        }
        assertThat(newLatest).isEqualTo(oldLatest);

        Map<Integer, Long> unread = roomStats.unreadDirectBySender(viewer);
        for (Integer other : oldLatest.keySet()) {
            assertThat(unread.getOrDefault(other, 0L)).as("from %s", other)
                    .isEqualTo(messageRepository.countByReceiverIdAndSenderIdAndIsReadFalse(viewer, other));
        }
    }

    @Test
    @DisplayName("Tên hiển thị: resolveAll = resolve từng người (kể cả tên null, null id, id lạ)")
    void resolveAll_matchesResolve() {
        List<Integer> ids = new ArrayList<>(u.values());
        ids.add(null);
        ids.add(987654321);
        Map<Integer, String> all = nameResolver.resolveAll(ids);
        for (Integer id : ids) {
            String expected = nameResolver.resolve(id);
            String actual = id == null ? nameResolver.resolve(null) : all.get(id);
            assertThat(actual).as("user %s", id).isEqualTo(expected);
        }
        assertThat(all.get(u.get("teacherNoName"))).isEqualTo("Parent Of NoName");
    }

    @Test
    @DisplayName("Đối phương hội thoại: peers() = chuỗi tra Parent/Teacher/Staff/Partner cũ")
    void peers_matchPerUserLookups() {
        var peers = nameResolver.peers(u.values());
        for (Integer id : u.values()) {
            var staffId = nameResolver.staffIdIfStaff(id);
            boolean parentOrTeacher = peers.parents().containsKey(id) || peers.teachers().containsKey(id);
            if (!parentOrTeacher) {
                assertThat(java.util.Optional.ofNullable(peers.staffIds().get(id))).as("staff %s", id).isEqualTo(staffId);
                assertThat(peers.isSchoolSide(id)).as("school side %s", id).isEqualTo(nameResolver.isSchoolSide(id, staffId));
            }
        }
        assertThat(peers.parents()).containsKeys(u.get("parent"), u.get("parent2"));
        assertThat(peers.teachers()).containsKeys(u.get("teacher"));
    }

    @Test
    @DisplayName("Hàng đợi lễ tân: visibleDeskRooms = lọc từng room bằng isRoomMember")
    void visibleDeskRooms_matchesPerRoomMembership() {
        List<String> open = membership.openDeskRooms(root);
        assertThat(open).hasSize(5);
        for (String viewerKey : u.keySet()) {
            Integer viewer = u.get(viewerKey);
            List<String> expected = open.stream().filter(room -> membership.isRoomMember(viewer, room)).toList();
            assertThat(membership.visibleDeskRooms(viewer, root)).as(viewerKey).isEqualTo(expected);
        }
    }

    @Test
    @DisplayName("Lịch họp: summaries / summariesByIds = toSummary từng lịch")
    void meetingSummaries_matchToSummary() {
        List<ClassMeeting> meetings = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            meetings.add(meetingRepository.save(ClassMeeting.builder()
                    .classId(900001).partnerId(root).teacherId(i == 2 ? 987654 : teacherId())
                    .title("M" + i).meetingAt(t0.plusDays(i)).build()));
        }
        meetingService.rsvp(meetings.get(0).getId(), u.get("viewer"));
        meetingService.rsvp(meetings.get(0).getId(), u.get("parent"));
        meetingService.rsvp(meetings.get(1).getId(), u.get("parent"));
        em.flush();
        em.clear();

        for (Integer viewer : Arrays.asList(u.get("viewer"), u.get("parent"), null)) {
            var batch = meetingService.summaries(meetings, viewer);
            var byId = meetingService.summariesByIds(meetings.stream().map(ClassMeeting::getId).toList(), viewer);
            for (int i = 0; i < meetings.size(); i++) {
                var expected = meetingService.toSummary(meetings.get(i), viewer);
                assertThat(batch.get(i)).isEqualTo(expected);
                assertThat(byId.get(meetings.get(i).getId())).isEqualTo(expected);
            }
        }
    }

    private Integer teacherId() {
        return jdbc.queryForObject("SELECT id FROM teachers WHERE user_id = ?", Integer.class, u.get("teacher"));
    }

    private int partner(String type, Integer parentId, String operatedBy) {
        return jdbc.queryForObject(
                "INSERT INTO partners (name, partner_type, parent_id, is_verified, operated_by) VALUES (?, ?, ?, false, ?) RETURNING id",
                Integer.class, "EQ " + type + " " + operatedBy, type, parentId, operatedBy);
    }

    private int user(String key, String fullName) {
        User user = User.builder().username("eq-" + key + "@example.test").password("x")
                .email("eq-" + key + "@example.test").fullName(fullName).roles(Set.of(UserRole.RECEPTION)).build();
        return userRepository.save(user).getId();
    }

    private int parent(Integer userId, String fullName) {
        return jdbc.queryForObject("INSERT INTO parents (partner_id, user_id, full_name) VALUES (?, ?, ?) RETURNING id",
                Integer.class, root, userId, fullName);
    }

    private void student(int parentId, Integer branchId) {
        jdbc.update("INSERT INTO students (parent_id, root_tenant_id, branch_id) VALUES (?, ?, ?)", parentId, root, branchId);
    }

    private void msg(Integer sender, Integer receiver, String room, LocalDateTime at, boolean read) {
        messageRepository.save(Message.builder().senderId(sender).receiverId(receiver).roomName(room)
                .messageText("x").sentAt(at).isRead(read).partnerId(root).build());
    }
}
