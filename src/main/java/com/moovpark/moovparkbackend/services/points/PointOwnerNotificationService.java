package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.models.PointWallet;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Sends one translated points notice to the parent or teacher who owns a wallet. */
@Service
@RequiredArgsConstructor
@Slf4j
public class PointOwnerNotificationService {

    private final PointOwnerResolver ownerResolver;
    private final TenantLanguageService tenantLanguageService;
    private final NotificationService notificationService;

    public void notify(PointWallet wallet, ParentNotificationI18n.Key titleKey,
                       ParentNotificationI18n.Key bodyKey, Object... bodyArgs) {
        try {
            Integer userId = ownerResolver.userIdOf(wallet.getOwnerType(), wallet.getOwnerId());
            if (userId == null) return;
            Integer rootId = wallet.getRootPartnerId();
            String lang = tenantLanguageService.uiLangFor(rootId);
            String title = ParentNotificationI18n.t(lang, titleKey);
            String body = ParentNotificationI18n.t(lang, bodyKey, bodyArgs);
            switch (wallet.getOwnerType()) {
                case PARENT -> notificationService.notifyParentUser(rootId, userId, title, body, null);
                case TEACHER -> notificationService.notifyTeacherUser(rootId, userId, title, body, null);
            }
        } catch (Exception ex) {
            log.warn("Could not notify points wallet owner {}: {}", wallet.getId(), ex.getMessage());
        }
    }
}
