package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.repositories.MakeupRightRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.RenewalOfferRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.TrialBookingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Nguồn duy nhất đếm chỗ của lớp (A1-06 / C1 / H1).
 *
 * <p>WHY: bốn nơi (đăng ký, duyệt đơn, học thử, học bù) từng tự đếm theo ba công thức. Lớp 12 chỗ, 10 bé đang học: sale đặt
 * 2 học thử vào buổi 7 (học thử thấy còn 2 chỗ), lễ tân đặt tiếp 2 học bù vào chính buổi đó (học bù không đếm học thử) → 14 bé
 * trong phòng; ngược lại học bù lấp vào chỗ đang giữ cho đơn chờ tiền. Hai khái niệm, mỗi khái niệm một công thức:</p>
 * <ul>
 *   <li><b>Chỗ cố định của lớp</b> ({@link #permanentSeatsTaken}): đang học + đơn đã duyệt chờ tiền + lời mời hàng chờ còn hạn
 *       + đề nghị tái tục còn hạn. Dùng cho đăng ký, duyệt, hàng chờ.</li>
 *   <li><b>Chỗ theo buổi</b> ({@link #sessionSeatsTaken}): chỗ cố định + học bù đã đặt vào buổi + học thử đã đặt vào buổi (nếu
 *       trung tâm cho học thử tính sĩ số). Dùng cho học thử và học bù.</li>
 * </ul>
 * Bảo lưu (FROZEN) nhả chỗ như rút lớp ({@code is_withdrawn = status <> 'ACTIVE'}), nên không được đếm ở đây.
 *
 * <p>Service này chỉ tính. Caller khoá dòng lớp ({@code findByIdForUpdate}) trước khi đếm để hai luồng không cùng thấy "còn 1 chỗ".</p>
 */
@Service
@RequiredArgsConstructor
public class ClassOccupancyService {

    private final StudentClassRepository studentClassRepository;
    private final RegistrationRequestRepository registrationRepository;
    private final RenewalOfferRepository renewalOfferRepository;
    private final TrialBookingRepository trialBookingRepository;
    private final MakeupRightRepository makeupRightRepository;

    /** Chỗ cố định đang bị chiếm của lớp. */
    @Transactional(readOnly = true)
    public long permanentSeatsTaken(Integer classId) {
        LocalDateTime now = LocalDateTime.now();
        return studentClassRepository.countActiveByClassId(classId)
                + registrationRepository.countByClassIdAndStatus(classId, RegistrationStatus.PAID)
                + registrationRepository.countLiveOffersByClassId(classId, now)
                // Chỗ giữ ưu tiên cho học viên cũ được đề nghị tái tục (L5, V65).
                + renewalOfferRepository.countLiveByToClassId(classId, now);
    }

    /** Số người sẽ có mặt ở một buổi: chỗ cố định + học bù đã đặt + học thử đã đặt (nếu tính). */
    @Transactional(readOnly = true)
    public long sessionSeatsTaken(ClassSchedule schedule, boolean trialCountsCapacity) {
        return permanentSeatsTaken(schedule.getClassId())
                + makeupRightRepository.countBookedForSchedule(schedule.getId())
                + (trialCountsCapacity ? trialBookingRepository.countHeldBySchedule(schedule.getId()) : 0);
    }

    /** Chỗ còn lại của buổi; null = lớp không giới hạn sĩ số. Có thể âm khi đã vượt. */
    @Transactional(readOnly = true)
    public Integer sessionSeatsLeft(ClassSchedule schedule, ClassEntity clazz, boolean trialCountsCapacity) {
        if (clazz.getCapacity() == null || clazz.getCapacity() <= 0) return null;
        return (int) (clazz.getCapacity() - sessionSeatsTaken(schedule, trialCountsCapacity));
    }
}
