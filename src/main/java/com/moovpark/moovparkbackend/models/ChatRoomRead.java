package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * ChatRoomRead — mốc đã-đọc của 1 user trong 1 room nhóm.
 * <p>Dùng cho unread badge group chat: unread = tin trong room có
 * {@code sentAt > lastReadAt} và sender khác user. 1-1 vẫn dùng
 * {@link Message#getIsRead()} (không qua bảng này).</p>
 */
@Entity
@Table(name = "chat_room_reads",
        uniqueConstraints = @UniqueConstraint(name = "uq_chat_room_reads", columnNames = {"user_id", "room_name"}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ChatRoomRead extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(name = "room_name", nullable = false, length = 64)
    private String roomName;

    @Column(name = "last_read_at", nullable = false)
    private LocalDateTime lastReadAt;
}
