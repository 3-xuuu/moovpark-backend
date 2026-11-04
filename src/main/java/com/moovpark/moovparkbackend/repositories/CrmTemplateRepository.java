package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface CrmTemplateRepository extends JpaRepository<CrmTemplate, Integer>, JpaSpecificationExecutor<CrmTemplate> {

    boolean existsByGroupKeyAndLocale(String groupKey, String locale);

    /**
     * Thống kê cho CẢ TRANG mẫu trong MỘT câu SQL. Chỉ trả mẫu có dữ liệu; service điền 0 cho mẫu chưa dùng.
     * Dùng {@code IN (:ids)} để Spring bind danh sách id, không gọi từng mẫu.
     */
    @Query(value = """
            WITH campaign_usage AS (
                SELECT template_id,
                       COUNT(*) AS uses,
                       COUNT(*) FILTER (WHERE status IN ('QUEUED', 'SENDING')) AS active,
                       MAX(COALESCE(queued_at, created_at)) AS last_at
                FROM crm_campaigns
                WHERE template_id IN (:ids)
                GROUP BY template_id
            ), message_usage AS (
                SELECT template_id,
                       COUNT(*) FILTER (WHERE campaign_id IS NOT NULL) AS campaign_messages,
                       COUNT(*) FILTER (WHERE campaign_id IS NULL) AS one_to_one_uses,
                       MAX(COALESCE(sent_at, created_at)) AS last_at
                FROM crm_messages
                WHERE template_id IN (:ids)
                GROUP BY template_id
            ), touched AS (
                SELECT template_id AS id FROM campaign_usage
                UNION
                SELECT template_id AS id FROM message_usage
            )
            SELECT touched.id AS "templateId",
                   COALESCE(campaign_usage.uses, 0) AS "campaignUses",
                   COALESCE(campaign_usage.active, 0) AS "activeCampaigns",
                   campaign_usage.last_at AS "lastCampaignAt",
                   COALESCE(message_usage.campaign_messages, 0) AS "campaignMessages",
                   COALESCE(message_usage.one_to_one_uses, 0) AS "oneToOneUses",
                   message_usage.last_at AS "lastMessageAt"
            FROM touched
            LEFT JOIN campaign_usage ON campaign_usage.template_id = touched.id
            LEFT JOIN message_usage ON message_usage.template_id = touched.id
            """, nativeQuery = true)
    List<Usage> usageOfIds(@Param("ids") Collection<Integer> ids);

    interface Usage {
        Integer getTemplateId();
        long getCampaignUses();
        long getActiveCampaigns();
        LocalDateTime getLastCampaignAt();
        long getCampaignMessages();
        long getOneToOneUses();
        LocalDateTime getLastMessageAt();
    }
}
