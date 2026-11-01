package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Tính {@code phone_hash} cho khách cũ chưa có (V104_15 thêm cột). Một lượt duy nhất theo id tăng dần: khách có SĐT không
 * dùng được (hash null) không bị lấy lại vô tận. Idempotent: lần khởi động sau chỉ chạm khách còn thiếu hash.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.crm.phone-backfill.enabled", havingValue = "true", matchIfMissing = true)
public class CrmPhoneHashBackfill implements ApplicationRunner {

    private static final int PAGE = 200;

    private final JdbcTemplate jdbc;
    private final CrmContactRepository contactRepository;

    @Override
    public void run(ApplicationArguments args) {
        int done = 0;
        int lastId = 0;
        while (true) {
            List<Integer> ids = jdbc.queryForList("SELECT id FROM crm_contacts WHERE phone_hash IS NULL AND phone IS NOT NULL "
                    + "AND erased_at IS NULL AND id > ? ORDER BY id LIMIT ?", Integer.class, lastId, PAGE);
            if (ids.isEmpty()) break;
            for (CrmContact c : contactRepository.findAllById(ids)) {
                String hash = CrmContactService.phoneHash(c.getPhone(), c.getCountry());
                if (hash != null) {
                    jdbc.update("UPDATE crm_contacts SET phone_hash = ? WHERE id = ?", hash, c.getId());
                    done++;
                }
            }
            lastId = ids.get(ids.size() - 1);
        }
        if (done > 0) log.info("CRM phone_hash backfill: {} contact(s)", done);
    }
}
