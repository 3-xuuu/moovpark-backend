package com.moovpark.moovparkbackend.services.talentwallet;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.TalentPlacement;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.TalentPlacementRepository;
import com.moovpark.moovparkbackend.services.TenantClock;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * "Hired và giao lớp": gắn gia sư tuyển qua Talent vào một lớp và mở placement — căn cứ tính phí của ví. Chạy trong transaction
 * của {@code hire()} nên lỗi ở đây (lớp sai trung tâm, trùng lịch...) huỷ luôn cả lần hire.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentPlacementService {

    private final ClassRepository classRepository;
    private final ClassScheduleRepository scheduleRepository;
    private final PartnerRepository partnerRepository;
    private final TalentPlacementRepository placementRepository;
    private final TeacherRepository teacherRepository;
    private final TalentWalletService walletService;
    private final TalentWalletPolicy policy;
    private final TalentFeeRateService feeRates;
    private final TenantClock clock;

    /**
     * Lương gia sư mỗi buổi, lưu cùng placement. Phí Talent không tính theo số này (số Point cố định mỗi buổi, chốt 2026-12-25).
     * Lương nhập theo loại tiền lương của trung tâm, đơn vị chính; ví tính bằng đơn vị nhỏ nhất của loại tiền ví. Hai loại tiền khác nhau thì từ chối thay vì tự
     * quy đổi theo tỷ giá.
     */
    @Transactional(readOnly = true)
    public long feeBaseFromPay(Integer rootId, BigDecimal payPerSession) {
        if (payPerSession == null || payPerSession.signum() <= 0) {
            throw new BusinessException("TALENT_PAY_REQUIRED",
                    "Enter the tutor's pay per session: it is needed to create the per-session payroll contract.");
        }
        String walletCurrency = assertFeeCurrencySupported(rootId);
        int minorDigits = "USD".equalsIgnoreCase(walletCurrency) ? 2 : 0;
        return payPerSession.movePointRight(minorDigits).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    /**
     * Hire có phí chỉ chạy được khi lương gia sư cùng loại tiền với ví (VN: VND/VND, ngoài VN dùng USD: USD/USD). Trung tâm ở SG,
     * TH, EU... có ví USD nhưng trả lương bằng tiền địa phương: chưa có tỷ giá lưu sổ nên chặn rõ ràng ngay đầu hire(), trước khi
     * trung tâm phải nạp ví hay nhập lương, thay vì để lỗi ở bước tính phí (TALENT_PLAN B4).
     *
     * @return loại tiền của ví
     */
    @Transactional(readOnly = true)
    public String assertFeeCurrencySupported(Integer rootId) {
        String walletCurrency = walletService.currencyOf(rootId);
        String payCurrency = CurrencyResolver.fromCountry(
                partnerRepository.findById(rootId).map(Partner::getCountry).orElse(null));
        if (!walletCurrency.equalsIgnoreCase(payCurrency)) {
            throw new BusinessException("TALENT_PAY_CURRENCY_MISMATCH",
                    "Hiring a Talent tutor with a fee is not available yet for centers that pay tutors in " + payCurrency
                            + ": the Talent Point Wallet is in " + walletCurrency + " and MoovPark does not convert currencies. "
                            + "Please contact MoovPark support.");
        }
        return walletCurrency;
    }

    /**
     * @param rootId     trung tâm gốc đang tuyển
     * @param sessionFee lương gia sư mỗi buổi (xem {@link #feeBaseFromPay}), đơn vị nhỏ nhất của loại tiền ví
     */
    @Transactional
    public TalentPlacement place(Integer rootId, Teacher teacher, Integer classId, long sessionFee,
                                 Integer jobApplicationId) {
        // Không có ví thì không có nơi tính phí: không mở placement âm thầm rồi quét bù hồi tố khi ví bật lên.
        policy.assertTopUpAllowed();
        if (sessionFee <= 0) {
            throw new BusinessException("TALENT_PAY_REQUIRED", "Enter the tutor's pay per session (greater than 0) for the class.");
        }
        // Không giao lớp: vẫn mở placement để phí đi theo gia sư ở mọi lớp trung tâm tự xếp sau này.
        if (classId == null) {
            LocalDate today = clock.today(rootId);
            return savePlacement(rootId, teacher, null, sessionFee, jobApplicationId, today);
        }
        ClassEntity clazz = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: #" + classId));
        Integer classRoot = partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
        if (!rootId.equals(classRoot)) {
            throw new BusinessException("The class does not belong to the hiring center.");
        }
        if (clazz.isClosed()) {
            throw new BusinessException("TALENT_CLASS_CLOSED", "The class is closed and cannot take a new tutor.");
        }
        if (placementRepository.findByClassIdAndTeacherIdAndEndedAtIsNull(classId, teacher.getId()).isPresent()) {
            throw new BusinessException("This tutor is already placed in the class.");
        }

        LocalDate today = clock.today(clazz.getPartnerId());
        List<ClassSchedule> future = scheduleRepository.findByClassId(classId).stream()
                .filter(s -> s.getStatus() != ScheduleStatus.CANCELLED && s.getDate() != null && !s.getDate().isBefore(today))
                .toList();
        assertNoConflict(teacher.getId(), classId, future, today);

        // Gán chủ nhiệm và các buổi sắp tới cho gia sư; buổi đã qua giữ nguyên người đã dạy.
        clazz.setTeacherId(teacher.getId());
        classRepository.save(clazz);
        for (ClassSchedule s : future) {
            s.setTeacherId(teacher.getId());
            scheduleRepository.save(s);
        }

        return savePlacement(rootId, teacher, classId, sessionFee, jobApplicationId, today);
    }

    private TalentPlacement savePlacement(Integer rootId, Teacher teacher, Integer classId, long sessionFee,
                                          Integer jobApplicationId, LocalDate today) {
        String currency = walletService.getOrCreate(rootId).getCurrencyCode();
        TalentPlacement placement = placementRepository.save(TalentPlacement.builder()
                .rootPartnerId(rootId).teacherId(teacher.getId()).classId(classId).jobApplicationId(jobApplicationId)
                .sessionFee(sessionFee).currencyCode(currency).feePoints(feeRates.rateFor(rootId))
                .validFrom(today)
                // Hết hạn tính phí sau N tháng nếu sếp chốt (fee-months > 0); mặc định không hạn.
                .validTo(policy.feeMonths() > 0 ? today.plusMonths(policy.feeMonths()) : null).build());
        log.info("Talent placement created: placement={}, teacher={}, class={}, fee={} {}, rate={} points",
                placement.getId(), teacher.getId(), classId, sessionFee, currency, placement.getFeePoints());
        return placement;
    }

    /** Một dòng cho màn "gia sư Talent đang giao lớp". */
    public record PlacementRow(Integer id, Integer teacherId, String teacherName, Integer classId, String className,
                               long sessionFee, String currency, int feePoints, LocalDate validFrom, LocalDate validTo,
                               LocalDateTime endedAt) {}

    @Transactional(readOnly = true)
    public List<PlacementRow> list(Integer rootId) {
        return placementRepository.findByRootPartnerIdOrderByIdDesc(rootId).stream().map(p -> new PlacementRow(
                p.getId(), p.getTeacherId(),
                teacherRepository.findById(p.getTeacherId()).map(Teacher::getFullName).orElse(null),
                p.getClassId(),
                p.getClassId() == null ? null : classRepository.findById(p.getClassId()).map(ClassEntity::getClassName).orElse(null),
                p.getSessionFee(), p.getCurrencyCode(), p.getFeePoints(), p.getValidFrom(), p.getValidTo(),
                p.getEndedAt())).toList();
    }

    /**
     * Kết thúc hợp tác: gỡ gia sư khỏi lớp cùng các buổi sắp tới và ghi {@code endedAt}. Phí theo buổi dừng vì không còn buổi dạy mới
     * để tính (quy tắc đã chốt: ngừng thu từ ngày ngừng dạy). Job quét phí không đọc {@code endedAt}; nó chỉ tính buổi đã dạy
     * của gia sư trong {@code [validFrom, validTo]}, nên buổi đã dạy trước ngày kết thúc vẫn bị tính. Thuê lại đúng gia sư trong
     * thời hạn 12 tháng thì giao lớp mới sẽ tính phí tiếp. Gọi lại là no-op.
     */
    @Transactional
    public TalentPlacement end(Integer rootId, Integer placementId) {
        TalentPlacement placement = placementRepository.findById(placementId)
                .filter(p -> rootId.equals(p.getRootPartnerId()))
                .orElseThrow(() -> new ResourceNotFoundException("Placement not found: #" + placementId));
        if (placement.getEndedAt() != null) return placement;

        // Kết thúc hợp tác = gỡ gia sư khỏi lớp đã giao qua Talent. Không có cờ chặn phí riêng: phí dừng vì gia sư không còn buổi
        // nào của lớp này. Phí của lớp khác gia sư còn dạy tại trung tâm (placement khác) vẫn tính trong thời hạn của placement đó.
        ClassEntity clazz = placement.getClassId() == null ? null : classRepository.findById(placement.getClassId()).orElse(null);
        if (clazz != null) {
            // Chỉ gỡ khi gia sư vẫn là chủ nhiệm: lớp đã đổi người khác thì không đụng.
            if (placement.getTeacherId().equals(clazz.getTeacherId())) {
                clazz.setTeacherId(null);
                classRepository.save(clazz);
            }
            // Chỉ buổi CHƯA kết thúc (theo giờ trung tâm) được bỏ gia sư; buổi đã dạy xong, kể cả hôm nay, giữ nguyên để lương
            // và phí còn căn cứ.
            LocalDateTime now = clock.now(clazz.getPartnerId());
            for (ClassSchedule s : scheduleRepository.findByClassId(placement.getClassId())) {
                if (placement.getTeacherId().equals(s.getTeacherId()) && s.getDate() != null
                        && s.getStatus() != ScheduleStatus.CANCELLED && !hasEnded(s, now)) {
                    s.setTeacherId(null);
                    scheduleRepository.save(s);
                }
            }
        }
        placement.setEndedAt(LocalDateTime.now());
        log.info("Talent placement ended: placement={}, teacher={}, class={}", placementId, placement.getTeacherId(),
                placement.getClassId());
        return placementRepository.save(placement);
    }

    /** Buổi đã kết thúc: ngày trước hôm nay, hoặc hôm nay và đã quá giờ kết thúc (cùng cách tính của lương). */
    private static boolean hasEnded(ClassSchedule s, LocalDateTime now) {
        if (s.getDate().isBefore(now.toLocalDate())) return true;
        return s.getDate().isEqual(now.toLocalDate()) && s.getEndTime() != null && !s.getEndTime().isAfter(now.toLocalTime());
    }

    /** Gia sư không được đang dạy lớp khác cùng giờ với bất kỳ buổi sắp tới nào của lớp này. */
    private void assertNoConflict(Integer teacherId, Integer classId, List<ClassSchedule> classSessions, LocalDate from) {
        if (classSessions.isEmpty()) return;
        List<ClassSchedule> busy = scheduleRepository.findByTeacherIdAndDateGreaterThanEqualAndStatus(
                teacherId, from, ScheduleStatus.SCHEDULED);
        for (ClassSchedule target : classSessions) {
            for (ClassSchedule other : busy) {
                if (classId.equals(other.getClassId()) || !target.getDate().equals(other.getDate())) continue;
                if (target.getStartTime() == null || target.getEndTime() == null
                        || other.getStartTime() == null || other.getEndTime() == null) continue;
                if (target.getStartTime().isBefore(other.getEndTime()) && target.getEndTime().isAfter(other.getStartTime())) {
                    throw new BusinessException("TALENT_TEACHER_SCHEDULE_CONFLICT",
                            "The tutor already teaches another class on " + target.getDate() + " "
                                    + target.getStartTime() + "-" + target.getEndTime() + ".");
                }
            }
        }
    }
}
