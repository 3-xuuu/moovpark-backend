package com.moovpark.moovparkbackend.config;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.security.JwtService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Chạy qua socket thật: broker, khớp mẫu destination và interceptor như ở production. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ChatSocketSecurityIT {

    @LocalServerPort int port;
    @Autowired UserRepository users;
    @Autowired JwtService jwtService;
    @Autowired SimpMessagingTemplate broker;
    @Autowired JdbcTemplate jdbc;

    private final List<User> created = new ArrayList<>();
    private final List<Client> clients = new ArrayList<>();
    private User victim;
    private User other;
    private User stranger;

    @BeforeEach
    void seed() {
        victim = user();
        other = user();
        stranger = user();
    }

    private String directRoom() {
        return "/topic/chat/teacher_" + victim.getId() + "_" + other.getId();
    }

    @AfterEach
    void cleanUp() {
        clients.forEach(c -> c.socket.abort());
        users.deleteAll(created);
    }

    @Test
    void anonymousAndStrangersHearNothingAndCannotInject() throws Exception {
        String own = "/topic/notifications/user/" + victim.getId();
        Client owner = connect(victim);
        owner.subscribe(own);

        List<Client> intruders = new ArrayList<>();
        for (String destination : List.of("/topic/**", "/topic/notifications/**",
                directRoom(), "/topic/chat/unread-" + victim.getId())) {
            for (User who : new User[]{null, stranger}) {
                Client c = connect(who);
                c.subscribe(destination);
                intruders.add(c);
            }
        }
        Client injector = connect(null);
        injector.send(own, "{\"title\":\"forged\"}");
        Thread.sleep(500);

        broker.convertAndSend(own, Map.of("title", "private"));
        broker.convertAndSend(directRoom(), Map.of("messageText", "secret"));

        assertThat(owner.frames.poll(5, TimeUnit.SECONDS)).contains("private").doesNotContain("forged");
        assertThat(owner.frames.poll(500, TimeUnit.MILLISECONDS)).isNull();
        for (Client c : intruders) {
            assertThat(c.frames).allSatisfy(f -> assertThat(f).startsWith("ERROR"));
        }
    }

    @Test
    void participantStillReceivesHisDirectRoom() throws Exception {
        Client a = connect(victim);
        a.subscribe(directRoom());
        Thread.sleep(500);

        broker.convertAndSend(directRoom(), Map.of("messageText", "hello"));

        assertThat(a.frames.poll(5, TimeUnit.SECONDS)).startsWith("MESSAGE").contains("hello");
    }

    /** Chạy trên thread của socket (không có Hibernate session), nên phải thử với hồ sơ thật trong DB. */
    @Test
    void tenantChannelsFollowRealProfiles() throws Exception {
        int root = center(null);
        int otherRoot = center(null);
        User owner = user();
        User teacher = user();
        User parent = user();
        User staff = user();
        jdbc.update("UPDATE partners SET user_id = ? WHERE id = ?", owner.getId(), root);
        jdbc.update("INSERT INTO teachers (user_id, full_name, root_tenant_id, is_active, show_on_web) "
                + "VALUES (?, 'ws', ?, true, false)", teacher.getId(), root);
        Integer parentId = jdbc.queryForObject(
                "INSERT INTO parents (partner_id, user_id, full_name) VALUES (?, ?, 'ws') RETURNING id",
                Integer.class, root, parent.getId());
        jdbc.update("INSERT INTO students (parent_id, root_tenant_id) VALUES (?, ?)", parentId, root);
        jdbc.update("INSERT INTO staffs (user_id, partner_id, full_name, role, is_active) "
                + "VALUES (?, ?, 'ws', 'RECEPTION', true)", staff.getId(), root);
        try {
            assertHears(owner, root, "staff", true);
            assertHears(staff, root, "staff", true);
            assertHears(teacher, root, "teacher", true);
            assertHears(parent, root, "parent", true);
            assertHears(owner, otherRoot, "staff", false);
            assertHears(teacher, otherRoot, "teacher", false);
            assertHears(parent, otherRoot, "parent", false);
            assertHears(parent, root, "teacher", false);
            assertHears(stranger, root, "parent", false);
        } finally {
            jdbc.update("DELETE FROM students WHERE parent_id = ?", parentId);
            jdbc.update("DELETE FROM parents WHERE id = ?", parentId);
            jdbc.update("DELETE FROM teachers WHERE user_id = ?", teacher.getId());
            jdbc.update("DELETE FROM staffs WHERE user_id = ?", staff.getId());
            jdbc.update("DELETE FROM partners WHERE id IN (?, ?)", root, otherRoot);
        }
    }

    private void assertHears(User who, int root, String audience, boolean expected) throws Exception {
        String topic = "/topic/notifications/" + root + "/" + audience;
        Client c = connect(who);
        c.subscribe(topic);
        Thread.sleep(300);
        broker.convertAndSend(topic, Map.of("title", "news"));
        String frame = c.frames.poll(5, TimeUnit.SECONDS);
        assertThat(frame).as("%s %s", who.getFullName(), topic).startsWith(expected ? "MESSAGE" : "ERROR");
    }

    private int center(Integer parentId) {
        return jdbc.queryForObject("INSERT INTO partners (name, partner_type, parent_id, is_verified, operated_by) "
                + "VALUES ('ws', 'CENTER', ?, false, 'ROOT') RETURNING id", Integer.class, parentId);
    }

    private User user() {
        String name = "ws-" + UUID.randomUUID().toString().substring(0, 8) + "@test.local";
        User u = users.save(User.builder().username(name).email(name).password("{noop}x").fullName("ws")
                .isActive(true).roles(Set.of(UserRole.PARENT)).build());
        created.add(u);
        return u;
    }

    private Client connect(User user) throws Exception {
        Client client = new Client();
        client.socket = HttpClient.newHttpClient().newWebSocketBuilder()
                .buildAsync(URI.create("ws://localhost:" + port + "/ws/chat/websocket"), client)
                .get(10, TimeUnit.SECONDS);
        String auth = user == null ? "" : "Authorization:Bearer " + jwtService.generateAccessToken(user) + "\n";
        client.frame("CONNECT\naccept-version:1.2\nheart-beat:0,0\n" + auth + "\n");
        assertThat(client.frames.poll(5, TimeUnit.SECONDS)).startsWith("CONNECTED");
        clients.add(client);
        return client;
    }

    private static final class Client implements WebSocket.Listener {
        final LinkedBlockingQueue<String> frames = new LinkedBlockingQueue<>();
        private final StringBuilder buffer = new StringBuilder();
        WebSocket socket;

        void frame(String text) throws Exception {
            socket.sendText(text + "\0", true).get(5, TimeUnit.SECONDS);
        }

        void subscribe(String destination) throws Exception {
            frame("SUBSCRIBE\nid:s1\ndestination:" + destination + "\n\n");
        }

        void send(String destination, String body) throws Exception {
            frame("SEND\ndestination:" + destination + "\ncontent-type:application/json\n\n" + body);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            buffer.append(data);
            if (last) {
                frames.add(buffer.toString());
                buffer.setLength(0);
            }
            webSocket.request(1);
            return null;
        }
    }
}
