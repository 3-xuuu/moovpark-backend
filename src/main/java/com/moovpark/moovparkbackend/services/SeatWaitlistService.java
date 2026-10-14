package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Danh sách chờ khi lớp đầy (docs/VONG_DOI_HOC_VIEN_PLAN.md L1, §4.2).
 *
 * <p>Chính đơn {@code WAITLISTED} là mục chờ, xếp theo ngày tạo. Có chỗ trống → mời người đầu hàng, giữ chỗ cho họ tới
 * hạn nhận. Chỗ trống = sĩ số − (học viên đang học + đơn đã duyệt chờ tiền + lời mời còn hạn): lời mời tính vào sĩ số
 * để hai người không cùng được mời vào một chỗ.</p>
 *
 * <p>Mọi method khoá dòng lớp trước khi đếm — cùng cách {@code RegistrationServiceImpl.approve} — để duyệt đơn và mời người
 * chờ không cùng thấy "còn 1 chỗ".</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SeatWaitlistService {

    private final RegistrationRequestRepository registrationRepository;
    private final com.moovpark.moovparkbackend.repositories.RenewalOfferRepository renewalOfferRepository;
    private final ClassRepository classRepository;
    private final StudentClassRepository studentClassRepository;
    private final ParentRepository parentRepository;
    private final PartnerRepository partnerRepository;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;

    /** Người được mời có bao lâu để nhận chỗ (giờ). Chính sách học vụ theo trung tâm thay thế ở H3. */
    @Value("${app.registration.waitlist-offer-hours:48}")
    private int offerHours;

    /** Số chỗ đang bị chiếm của lớp: đang học + đã duyệt chờ tiền + lời mời còn hạn. */
    @Transactional(readOnly = true)
    public long seatsTaken(Integer classId) {
        return studentClassRepository.countActiveByClassId(classId)
                + registrationRepository.countByClassIdAndStatus(classId, RegistrationStatus.PAID)
                + registrationRepository.countLiveOffersByClassId(classId, LocalDateTime.now())
                // Chỗ đang giữ ưu tiên cho học viên cũ được đề nghị tái tục (L5, V65).
                + renewalOfferRepository.countLiveByToClassId(classId, LocalDateTime.now());
    }

    /** Lớp đã đủ sĩ số chưa (không giới hạn sĩ số → không bao giờ đầy). */
    @Transactional(readOnly = true)
    public boolean isFull(ClassEntity clazz) {
        Integer capacity = clazz.getCapacity();
        return capacity != null && capacity > 0 && seatsTaken(clazz.getId()) >= capacity;
    }

    /**
     * Mời người đầu hàng chờ vào các chỗ trống của lớp. Idempotent: gọi thừa không mời thừa.
     *
     * @return số lời mời đã gửi
     */
    @Transactional
    public int offerFreeSeats(Integer classId) {
        ClassEntity clazz = classRepository.findByIdForUpdate(classId).orElse(null);
        if (clazz == null || clazz.getClosedAt() != null) return 0;
        Integer capacity = clazz.getCapacity();
        if (capacity == null || capacity <= 0) {
            // Lớp không giới hạn sĩ số mà vẫn còn người chờ (đổi cấu hình) → mời hết.
            return offer(registrationRepository.findQueuedByClassId(classId), Integer.MAX_VALUE, clazz);
        }
        long free = capacity - seatsTaken(classId);
        if (free <= 0) return 0;
        return offer(registrationRepository.findQueuedByClassId(classId), (int) Math.min(free, Integer.MAX_VALUE), clazz);
    }

    private int offer(List<RegistrationRequest> queue, int seats, ClassEntity clazz) {
        int offered = 0;
        for (RegistrationRequest request : queue) {
            if (offered >= seats) break;
            request.offerSeat(LocalDateTime.now().plusHours(offerHours));
            registrationRepository.save(request);
            notifyParent(request, clazz, ParentNotificationI18n.Key.REG_SEAT_OFFERED_TITLE,
                    ParentNotificationI18n.Key.REG_SEAT_OFFERED_BODY, offerHours);
            offered++;
        }
        if (offered > 0) log.info("Waitlist: offered {} seat(s) in class {}", offered, clazz.getId());
        return offered;
    }

    /**
     * Một lời mời quá hạn mà chưa nhận → đơn EXPIRED, mời người kế. Mỗi đơn một transaction (gọi từ job).
     *
     * @return true nếu đã xử lý
     */
    @Transactional
    public boolean lapseOffer(Integer requestId) {
        RegistrationRequest request = registrationRepository.findByIdForUpdate(requestId).orElse(null);
        if (request == null || !request.isWaitlisted() || request.getWaitlistOfferExpiresAt() == null
                || !request.getWaitlistOfferExpiresAt().isBefore(LocalDateTime.now())) {
            return false;
        }
        request.lapseOffer();
        registrationRepository.save(request);
        ClassEntity clazz = classRepository.findById(request.getClassId()).orElse(null);
        if (clazz != null) {
            notifyParent(request, clazz, ParentNotificationI18n.Key.REG_OFFER_LAPSED_TITLE,
                    ParentNotificationI18n.Key.REG_OFFER_LAPSED_BODY);
        }
        offerFreeSeats(request.getClassId());
        return true;
    }

    /** Báo phụ huynh một đơn mới vào hàng chờ (lớp đầy lúc đăng ký). */
    public void notifyWaitlisted(RegistrationRequest request, ClassEntity clazz) {
        notifyParent(request, clazz, ParentNotificationI18n.Key.REG_WAITLISTED_TITLE,
                ParentNotificationI18n.Key.REG_WAITLISTED_BODY);
    }

    /** Im lặng bỏ qua khi thiếu dữ kiện: không để việc gửi thông báo làm hỏng nghiệp vụ. */
    private void notifyParent(RegistrationRequest request, ClassEntity clazz,
                              ParentNotificationI18n.Key titleKey, ParentNotificationI18n.Key bodyKey, Object... bodyArgs) {
        try {
            if (request.getParentId() == null) return;
            var parent = parentRepository.findById(request.getParentId()).orElse(null);
            if (parent == null || parent.getUserId() == null) return;
            Integer rootTenantId = partnerRepository.findById(clazz.getPartnerId())
                    .map(Partner::resolveTenantRootId).orElse(null);
            if (rootTenantId == null) return;

            Object[] args = new Object[bodyArgs.length + 1];
            args[0] = clazz.getClassName() == null ? "" : clazz.getClassName();
            System.arraycopy(bodyArgs, 0, args, 1, bodyArgs.length);
            String lang = tenantLanguageService.uiLangFor(rootTenantId);
            notificationService.notifyParentUser(rootTenantId, parent.getUserId(),
                    ParentNotificationI18n.t(lang, titleKey), ParentNotificationI18n.t(lang, bodyKey, args), null);
        } catch (Exception ex) {
            log.warn("Không gửi được thông báo hàng chờ của đơn {}: {}", request.getId(), ex.getMessage());
        }
    }
}
