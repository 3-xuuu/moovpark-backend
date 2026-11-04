package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface CrmTemplateRepository extends JpaRepository<CrmTemplate, Integer>, JpaSpecificationExecutor<CrmTemplate> {

    boolean existsByGroupKeyAndLocale(String groupKey, String locale);

    /**
     * Thống kê dùng mẫu trong MỘT câu SQL: không N+1 theo từng chiến dịch/thư. Đếm chiến dịch khác nhau (kể cả nháp),
     * thư chiến dịch, thư 1:1 và chiến dịch đang chạy; mốc cuối lấy từ cả chiến dịch lẫn thư.
     */
    @Query(value = """
            WITH campaign_usage AS (
                SELECT COUNT(*) AS uses,
                       COUNT(*) FILTER (WHERE status IN ('QUEUED', 'SENDING')) AS active,
                       MAX(COALESCE(queued_at, created_at)) AS last_at
                FROM crm_campaigns
                WHERE template_id = :id
            ), message_usage AS (
                SELECT COUNT(*) FILTER (WHERE campaign_id IS NOT NULL) AS campaign_messages,
                       COUNT(*) FILTER (WHERE campaign_id IS NULL) AS one_to_one_uses,
                       MAX(COALESCE(sent_at, created_at)) AS last_at
                FROM crm_messages
                WHERE template_id = :id
            )
            SELECT campaign_usage.uses AS "campaignUses",
                   campaign_usage.active AS "activeCampaigns",
                   campaign_usage.last_at AS "lastCampaignAt",
                   message_usage.campaign_messages AS "campaignMessages",
                   message_usage.one_to_one_uses AS "oneToOneUses",
                   message_usage.last_at AS "lastMessageAt"
            FROM campaign_usage, message_usage
            """, nativeQuery = true)
    Usage usageOf(@Param("id") Integer id);

    interface Usage {
        long getCampaignUses();
        long getActiveCampaigns();
        LocalDateTime getLastCampaignAt();
        long getCampaignMessages();
        long getOneToOneUses();
        LocalDateTime getLastMessageAt();
    }
}
