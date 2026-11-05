package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmUserSettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CrmUserSettingsRepository extends JpaRepository<CrmUserSettings, Integer> {

    java.util.Optional<CrmUserSettings> findByReplyAlias(String replyAlias);

    /** Id những người đang vắng mặt tại {@code now}: một truy vấn nhỏ thay vì đọc cài đặt từng người ứng viên. */
    @org.springframework.data.jpa.repository.Query("""
            SELECT s.userId FROM CrmUserSettings s
            WHERE (s.awayFrom IS NOT NULL OR s.awayUntil IS NOT NULL)
              AND (s.awayFrom IS NULL OR s.awayFrom <= :now) AND (s.awayUntil IS NULL OR s.awayUntil > :now)
            """)
    java.util.List<Integer> awayUserIds(@org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now);
}
