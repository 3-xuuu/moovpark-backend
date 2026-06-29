package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ChatRoomRead;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ChatRoomReadRepository extends JpaRepository<ChatRoomRead, Integer> {

    Optional<ChatRoomRead> findByUserIdAndRoomName(Integer userId, String roomName);
}
