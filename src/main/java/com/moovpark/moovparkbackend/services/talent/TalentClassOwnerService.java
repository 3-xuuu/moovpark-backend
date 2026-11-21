package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.OwnerView;
import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.TakerView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.TalentClass;
import com.moovpark.moovparkbackend.models.TalentClassTake;
import com.moovpark.moovparkbackend.models.enums.TalentClassStatus;
import com.moovpark.moovparkbackend.models.enums.TalentClassTakeStatus;
import com.moovpark.moovparkbackend.repositories.TalentClassRepository;
import com.moovpark.moovparkbackend.repositories.TalentClassTakeRepository;
import com.moovpark.moovparkbackend.utils.TalentTutoringCodes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Phía phụ huynh của lớp, vào bằng token trong link email ({@code /classes/respond/<token>}, không cần tài khoản):
 * xem ai nhận lớp, chọn một người ("Chọn người này"), loại một người ("Không phù hợp"), đóng lớp, xoá lớp và dữ liệu.
 *
 * <p>Chọn một người thì lớp thành FILLED (ngừng nhận), các lượt chờ còn lại thành NOT_SELECTED, và liên hệ phụ huynh được
 * gửi cho đúng người đó (thư + màn "lớp đã nhận" của họ). Trước khi chọn, không ai thấy liên hệ.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentClassOwnerService {

    private final TalentClassTokenService tokens;
    private final TalentClassRepository classes;
    private final TalentClassTakeRepository takes;
    private final TalentClassService classService;
    private final TalentClassTakerDirectory takerDirectory;
    private final ApplicationEventPublisher events;

    @Transactional(readOnly = true)
    public OwnerView view(String token) {
        Integer id = tokens.resolveClassId(token);
        return toView(classes.findById(id).orElseThrow(TalentClassTokenService::invalid));
    }

    @Transactional
    public OwnerView choose(String token, Integer takeId) {
        TalentClass c = lock(token);
        if (c.getStatus() != TalentClassStatus.PUBLISHED) {
            throw new BusinessException("TALENT_CLASS_NOT_OPEN", "This class is no longer open.");
        }
        TalentClassTake chosen = takeOf(c, takeId);
        if (chosen.getStatus() != TalentClassTakeStatus.PENDING) {
            throw new BusinessException("TALENT_CLASS_TAKE_NOT_PENDING", "This person can no longer be chosen.");
        }
        chosen.setStatus(TalentClassTakeStatus.CHOSEN);
        takes.save(chosen);
        c.setStatus(TalentClassStatus.FILLED);
        c.setChosenTakeId(chosen.getId());
        classes.save(c);
        classService.releaseAndNotify(c.getId(), TalentClassEvents.ReleaseReason.FILLED);
        events.publishEvent(new TalentClassEvents.Chosen(chosen.getId()));
        log.info("TalentClass chosen: class={}, take={}", c.getId(), chosen.getId());
        return toView(c);
    }

    @Transactional
    public OwnerView decline(String token, Integer takeId) {
        TalentClass c = lock(token);
        TalentClassTake take = takeOf(c, takeId);
        if (take.getStatus() != TalentClassTakeStatus.PENDING) {
            throw new BusinessException("TALENT_CLASS_TAKE_NOT_PENDING", "This person can no longer be declined.");
        }
        take.setStatus(TalentClassTakeStatus.DECLINED);
        takes.save(take);
        return toView(c);
    }

    /**
     * Phụ huynh sửa lớp đang mở. Nội dung đã sửa chạy lại bộ lọc rủi ro: có cờ thì lớp đang hiện công khai về PENDING_REVIEW
     * để admin xem lại; sạch thì giữ nguyên trạng thái (sửa không bao giờ tự đăng một lớp đang chờ duyệt). Người đã nhận lớp
     * không bị báo về thay đổi, họ thấy nội dung mới khi mở lại lớp.
     */
    @Transactional
    public OwnerView update(String token, com.moovpark.moovparkbackend.dto.request.TalentClassRequests.Update request) {
        TalentClass c = lock(token);
        if (!TalentClassService.OPEN_STATUSES.contains(c.getStatus())) {
            throw new BusinessException("TALENT_CLASS_NOT_OPEN", "This class is no longer open.");
        }
        var flags = classService.applyUpdate(c, request);
        if (!flags.isEmpty() && c.getStatus() == TalentClassStatus.PUBLISHED) c.setStatus(TalentClassStatus.PENDING_REVIEW);
        classes.save(c);
        log.info("TalentClass updated by owner: id={}, status={}, flags={}", c.getId(), c.getStatus(), flags.size());
        return toView(c);
    }

    /** Đóng lớp (đã tìm được người ngoài hệ thống, hay không cần nữa). Gọi lại trên lớp đã đóng là no-op. */
    @Transactional
    public OwnerView close(String token) {
        TalentClass c = lock(token);
        if (c.getStatus() == TalentClassStatus.CLOSED) return toView(c);
        if (!TalentClassService.OPEN_STATUSES.contains(c.getStatus())) {
            throw new BusinessException("TALENT_CLASS_NOT_OPEN", "This class is no longer open.");
        }
        c.setStatus(TalentClassStatus.CLOSED);
        classes.save(c);
        classService.releaseAndNotify(c.getId(), TalentClassEvents.ReleaseReason.CLOSED);
        return toView(c);
    }

    /**
     * "Xoá lớp và dữ liệu": xoá hẳn lớp, lượt nhận và token (FK cascade). Tin nháp của tổ chức đã tạo giữ lại nhưng không chứa
     * dữ liệu phụ huynh. Người đã được chọn đã nhận liên hệ rồi, hệ thống không thu hồi được.
     */
    @Transactional
    public void erase(String token) {
        TalentClass c = lock(token);
        classes.delete(c);
        log.info("TalentClass erased by parent: id={}", c.getId());
    }

    private TalentClass lock(String token) {
        Integer id = tokens.resolveClassId(token);
        return classes.findForUpdate(id).orElseThrow(TalentClassTokenService::invalid);
    }

    private TalentClassTake takeOf(TalentClass c, Integer takeId) {
        return takes.findByIdAndClassId(takeId, c.getId()).orElseThrow(() -> new ResourceNotFoundException("Taker not found."));
    }

    private OwnerView toView(TalentClass c) {
        List<TakerView> takers = takes.findByClassIdOrderByCreatedAtAsc(c.getId()).stream().map(this::toTaker).toList();
        return new OwnerView(c.getId(), c.getSlug(), c.getStatus(), c.getSubject(),
                TalentTutoringCodes.split(c.getGradeLevels()), TalentTutoringCodes.split(c.getScheduleSlots()), c.isOnline(),
                c.getProvince(), c.getDistrict(), c.getFeeAmount(), c.getFeeUnit(), c.getFeeCurrency(), c.getNote(),
                c.getExpiresAt(), c.getMaxTakes(), c.getRejectionReason(), takers);
    }

    private TakerView toTaker(TalentClassTake t) {
        var info = takerDirectory.describe(t);
        return new TakerView(t.getId(), t.getTakerType(), info.displayName(), info.verified(), t.getStatus(), t.getCreatedAt());
    }
}
