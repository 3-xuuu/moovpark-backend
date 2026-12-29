package com.moovpark.moovparkbackend.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.security.JwtService;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.ChatMembershipService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Quyền SUBSCRIBE/SEND trên WebSocket: ai không được liệt kê thì bị từ chối. */
class ChatChannelInterceptorTest {

    private static final int ME = 16;

    private final JwtService jwt = mock(JwtService.class);
    private final UserRepository users = mock(UserRepository.class);
    private final StaffRepository staff = mock(StaffRepository.class);
    private final ChatMembershipService membership = mock(ChatMembershipService.class);
    private final CallerContextService callers = mock(CallerContextService.class);
    private final ChatChannelInterceptor guard = new ChatChannelInterceptor(
            jwt, users, staff, membership, callers, new ObjectMapper());
    private final User me = mock(User.class);
    private final CallerContext ctx = mock(CallerContext.class);

    @BeforeEach
    void setUp() {
        when(me.getId()).thenReturn(ME);
        when(me.isEnabled()).thenReturn(true);
        when(jwt.isAccessToken("good")).thenReturn(true);
        when(jwt.extractUsername("good")).thenReturn("me");
        when(jwt.isTokenValid("good", me)).thenReturn(true);
        when(users.findByUsername("me")).thenReturn(Optional.of(me));
        when(users.findById(ME)).thenReturn(Optional.of(me));
        when(staff.findByUserId(ME)).thenReturn(Optional.empty());
        when(callers.resolve(me)).thenReturn(ctx);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/topic/chat/teacher_6_16", "/topic/chat/unread-16", "/topic/notifications/user/16",
            "/topic/notifications/3/parent", "/topic/chat/class_1", "/topic/**"})
    void anonymousHearsNothing(String destination) {
        assertThatThrownBy(() -> subscribe(session(null), destination)).isInstanceOf(MessagingException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/topic/**", "/topic/*/*", "/topic/chat/*", "/topic/chat/teacher_6_1?", "/topic/chat/{room}",
            "/topic/notifications/**", "/topic", "/topic/other", "/app/chat/send",
            "/topic/chat/teacher_6_7", "/topic/chat/teacher_16", "/topic/chat/whatever",
            "/topic/chat/unread-7", "/topic/notifications/user/7", "/topic/notifications/3/admin"})
    void signedInUserIsRefusedEverythingNotHisOwn(String destination) {
        assertThatThrownBy(() -> subscribe(session("good"), destination)).isInstanceOf(MessagingException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/topic/chat/teacher_6_16", "/topic/chat/teacher_16_40", "/topic/chat/unread-16",
            "/topic/notifications/user/16"})
    void ownTopicsAreAllowed(String destination) {
        assertThatCode(() -> subscribe(session("good"), destination)).doesNotThrowAnyException();
    }

    @Test
    void groupRoomFollowsMembership() {
        when(membership.isGroupRoom("class_1")).thenReturn(true);
        when(membership.isGroupRoom("class_2")).thenReturn(true);
        when(membership.isRoomMember(ME, "class_1")).thenReturn(true);
        Map<String, Object> s = session("good");
        assertThatCode(() -> subscribe(s, "/topic/chat/class_1")).doesNotThrowAnyException();
        assertThatThrownBy(() -> subscribe(s, "/topic/chat/class_2")).isInstanceOf(MessagingException.class);
    }

    @Test
    void parentHearsOnlyTheParentChannelOfAChildsCenter() {
        when(ctx.isParent()).thenReturn(true);
        when(callers.tenantsOfChildren(ctx)).thenReturn(List.of(3));
        Map<String, Object> s = session("good");
        assertThatCode(() -> subscribe(s, "/topic/notifications/3/parent")).doesNotThrowAnyException();
        assertThatThrownBy(() -> subscribe(s, "/topic/notifications/4/parent")).isInstanceOf(MessagingException.class);
        assertThatThrownBy(() -> subscribe(s, "/topic/notifications/3/staff")).isInstanceOf(MessagingException.class);
    }

    @Test
    void teacherHearsOwnCenterButNotTheStaffChannel() {
        when(ctx.isTeacher()).thenReturn(true);
        when(ctx.rootId()).thenReturn(3);
        Map<String, Object> s = session("good");
        assertThatCode(() -> subscribe(s, "/topic/notifications/3/teacher")).doesNotThrowAnyException();
        // Kiêm phụ huynh: REST trả root của trường dạy, app gia đình subscribe kênh parent ở đó.
        assertThatCode(() -> subscribe(s, "/topic/notifications/3/parent")).doesNotThrowAnyException();
        assertThatThrownBy(() -> subscribe(s, "/topic/notifications/3/staff")).isInstanceOf(MessagingException.class);
        assertThatThrownBy(() -> subscribe(s, "/topic/notifications/4/teacher")).isInstanceOf(MessagingException.class);
    }

    @Test
    void schoolStaffHearOwnCenterOnly() {
        when(ctx.rootId()).thenReturn(3);
        Map<String, Object> s = session("good");
        assertThatCode(() -> subscribe(s, "/topic/notifications/3/staff")).doesNotThrowAnyException();
        assertThatThrownBy(() -> subscribe(s, "/topic/notifications/4/staff")).isInstanceOf(MessagingException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/topic/notifications/user/7", "/topic/chat/teacher_6_16", "/topic/**", "/app/other"})
    void clientsCannotPublishAnywhereButTheChatEndpoint(String destination) {
        String body = "{\"senderId\":16,\"roomName\":\"teacher_6_16\"}";
        for (StompCommand command : new StompCommand[]{StompCommand.SEND, StompCommand.MESSAGE}) {
            assertThatThrownBy(() -> send(session("good"), command, destination, body))
                    .isInstanceOf(MessagingException.class);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"senderId\":6,\"roomName\":\"teacher_6_16\"}",
            "{\"roomName\":\"teacher_6_16\"}",
            "{\"senderId\":16,\"roomName\":\"teacher_6_7\"}",
            "{\"senderId\":16}",
            "not json"})
    void chatSendRejectsForgedSenderOrForeignRoom(String body) {
        assertThatThrownBy(() -> send(session("good"), StompCommand.SEND, "/app/chat/send", body))
                .isInstanceOf(MessagingException.class);
    }

    @Test
    void chatSendInOwnRoomPasses() {
        assertThatCode(() -> send(session("good"), StompCommand.SEND, "/app/chat/send",
                "{\"senderId\":16,\"roomName\":\"teacher_6_16\"}")).doesNotThrowAnyException();
    }

    @Test
    void refreshRevokedOrDisabledTokensCountAsAnonymous() {
        when(jwt.isAccessToken("refresh")).thenReturn(false);
        assertThatThrownBy(() -> subscribe(session("refresh"), "/topic/chat/unread-16"))
                .isInstanceOf(MessagingException.class);

        when(jwt.isRevoked("good", me)).thenReturn(true);
        assertThatThrownBy(() -> subscribe(session("good"), "/topic/chat/unread-16"))
                .isInstanceOf(MessagingException.class);

        when(jwt.isRevoked("good", me)).thenReturn(false);
        when(me.isEnabled()).thenReturn(false);
        assertThatThrownBy(() -> subscribe(session("good"), "/topic/chat/unread-16"))
                .isInstanceOf(MessagingException.class);
    }

    /** Session đã CONNECT với token cho trước ({@code null} = không gửi Authorization). */
    private Map<String, Object> session(String token) {
        Map<String, Object> attributes = new HashMap<>();
        StompHeaderAccessor a = StompHeaderAccessor.create(StompCommand.CONNECT);
        if (token != null) a.setNativeHeader("Authorization", "Bearer " + token);
        run(a, attributes, new byte[0]);
        return attributes;
    }

    private void subscribe(Map<String, Object> attributes, String destination) {
        StompHeaderAccessor a = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        a.setDestination(destination);
        run(a, attributes, new byte[0]);
    }

    private void send(Map<String, Object> attributes, StompCommand command, String destination, String body) {
        StompHeaderAccessor a = StompHeaderAccessor.create(command);
        a.setDestination(destination);
        run(a, attributes, body.getBytes(StandardCharsets.UTF_8));
    }

    private void run(StompHeaderAccessor accessor, Map<String, Object> attributes, byte[] payload) {
        accessor.setSessionAttributes(attributes);
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(payload, accessor.getMessageHeaders());
        guard.preSend(message, mock(MessageChannel.class));
    }
}
