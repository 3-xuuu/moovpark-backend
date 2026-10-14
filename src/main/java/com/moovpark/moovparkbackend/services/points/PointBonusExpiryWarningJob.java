package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.models.PointBonusLot;
import com.moovpark.moovparkbackend.models.PointProgram;
import com.moovpark.moovparkbackend.models.PointWallet;
import com.moovpark.moovparkbackend.repositories.PointBonusLotRepository;
import com.moovpark.moovparkbackend.repositories.PointProgramRepository;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Báo chủ ví trước khi điểm thưởng hết hạn (docs/WALLET_POINTS_PLAN.md §4.3, §7.9).
 *
 * <p>Mỗi lô chỉ báo một lần ({@code expiry_warned_at}, V27). Lô được phát với hạn ngắn hơn
 * {@code app.points.bonus-warning-days} được báo ở lần chạy kế tiếp. Mỗi ví một transaction, như
 * {@link PointBonusExpiryJob}: một ví lỗi không chặn ví khác.</p>
 *
 * <p>WHY đánh dấu dù push hỏng: app vẫn hiện "sắp hết hạn" từ {@code /api/app/points/bonus-lots};
 * báo lại mỗi ngày vì push lỗi thì phiền hơn là sót một push.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PointBonusExpiryWarningJob {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final long JOB_LOCK_KEY = 0x504F494E54574152L; // "POINTWAR"

    private final PointBonusLotRepository lotRepository;
    private final PointWalletRepository walletRepository;
    private final PointProgramRepository programRepository;
    private final PointOwnerResolver ownerResolver;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;
    private final PlatformTransactionManager transactionManager;
    private final JdbcTemplate jdbcTemplate;

    @Value("${app.points.bonus-warning-days:7}")
    private int warningDays;

    /** Ngày ghi trong push theo giờ tổ hợp — {@code expires_at} lưu theo giờ máy chủ (UTC trên prod). */
    @Value("${app.points.zone:Asia/Ho_Chi_Minh}")
    private String zone;

    @Scheduled(cron = "${app.points.bonus-warning-cron:0 0 9 * * *}", zone = "${app.points.zone:Asia/Ho_Chi_Minh}")
    public void run() {
        jdbcTemplate.execute((ConnectionCallback<Void>) connection -> {
            boolean locked;
            try (var statement = connection.prepareStatement("SELECT pg_try_advisory_lock(?)")) {
                statement.setLong(1, JOB_LOCK_KEY);
                try (var result = statement.executeQuery()) {
                    result.next();
                    locked = result.getBoolean(1);
                }
            }
            if (!locked) {
                log.info("Bonus expiry warning job skipped: another node holds the scheduler lock");
                return null;
            }
            try {
                runLocked();
            } finally {
                try (var statement = connection.prepareStatement("SELECT pg_advisory_unlock(?)")) {
                    statement.setLong(1, JOB_LOCK_KEY);
                    statement.execute();
                }
            }
            return null;
        });
    }

    private void runLocked() {
        LocalDateTime now = LocalDateTime.now();
        Map<Integer, List<PointBonusLot>> byWallet = new LinkedHashMap<>();
        for (PointBonusLot lot : lotRepository.findLotsToWarn(now, now.plusDays(warningDays))) {
            byWallet.computeIfAbsent(lot.getWalletId(), k -> new java.util.ArrayList<>()).add(lot);
        }
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        int warned = 0;
        for (Map.Entry<Integer, List<PointBonusLot>> entry : byWallet.entrySet()) {
            try {
                tx.executeWithoutResult(status -> warnWallet(entry.getKey(), entry.getValue(), now));
                warned++;
            } catch (Exception ex) {
                log.error("Bonus expiry warning failed for wallet {}: {}", entry.getKey(), ex.getMessage());
            }
        }
        if (warned > 0) log.info("Bonus expiry warning job: {} wallet(s) warned", warned);
    }

    private void warnWallet(Integer walletId, List<PointBonusLot> lots, LocalDateTime now) {
        int points = lots.stream().mapToInt(PointBonusLot::getRemainingPoints).sum();
        LocalDateTime firstExpiry = lots.get(0).getExpiresAt();
        lots.forEach(lot -> lot.setExpiryWarnedAt(now));
        lotRepository.saveAll(lots);
        PointWallet wallet = walletRepository.findById(walletId).orElse(null);
        if (wallet != null) notifyOwner(wallet, points, firstExpiry);
    }

    private void notifyOwner(PointWallet wallet, int points, LocalDateTime expiresAt) {
        try {
            Integer userId = ownerResolver.userIdOf(wallet.getOwnerType(), wallet.getOwnerId());
            if (userId == null) return;
            Integer rootId = wallet.getRootPartnerId();
            String unit = programRepository.findByRootPartnerId(rootId).map(PointProgram::getUnitName).orElse("");
            String lang = tenantLanguageService.uiLangFor(rootId);
            String title = ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.POINTS_BONUS_EXPIRING_TITLE);
            String body = ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.POINTS_BONUS_EXPIRING_BODY,
                    points, unit, expiresAt.atZone(ZoneId.systemDefault()).withZoneSameInstant(ZoneId.of(zone)).format(DATE));
            switch (wallet.getOwnerType()) {
                case PARENT -> notificationService.notifyParentUser(rootId, userId, title, body, null);
                case TEACHER -> notificationService.notifyTeacherUser(rootId, userId, title, body, null);
            }
        } catch (Exception ex) {
            log.warn("Could not send the bonus expiry warning for wallet {}: {}", wallet.getId(), ex.getMessage());
        }
    }
}
