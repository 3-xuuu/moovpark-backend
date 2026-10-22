package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.SessionLedgerEntry;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.enums.LedgerEntryType;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.SessionLedgerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Sổ buổi học — nguồn duy nhất của số buổi còn lại (docs/VONG_DOI_HOC_VIEN_PLAN.md L2, §3.5, §3.7 luật 1–2).
 *
 * <p>Trước đây số buổi chỉ giảm khi quét cổng ({@code MoovPassServiceImpl}); trung tâm để giáo viên điểm danh thì số
 * buổi không bao giờ giảm. Giờ MỌI nguồn điểm danh đi qua {@link #applyAttendance}: quét cổng, giáo viên, lễ tân đều
 * cùng một hàm, và mỗi (học viên, buổi) tiêu tối đa một buổi dù bị gọi bao nhiêu lần.</p>
 *
 * <p>{@code moov_pass_keys.remaining_sessions} là BẢN SAO của tổng bút toán theo thẻ, cập nhật cùng transaction — nhờ đó
 * app và cổng đọc nhanh, còn sổ mới là sự thật. {@link #findKeysOutOfBalance()} đối chiếu hai bên.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SessionLedgerService {

    private final SessionLedgerRepository ledgerRepository;
    private final MoovPassKeyRepository keyRepository;
    private final AcademicPolicyService academicPolicies;
    private final ClassRepository classRepository;
    private final PartnerRepository partnerRepository;
    private final EnrollmentNotifier notifier;
    private final EnrollmentTerms enrollmentTerms;
    private final SessionPurchasePricing purchasePricing;
    private final com.moovpark.moovparkbackend.repositories.StudentClassRepository enrollmentRepository;

    /**
     * Vắng không phép có tính một buổi không. Plan Q3 đề xuất mặc định "có tính", nhưng đó là đổi hành vi với phụ huynh
     * đang quen "vắng thì không mất buổi" — mặc định tắt; trung tâm bật qua {@code academic_policies.attendance.absenceConsumesSession}
     * (gói quốc gia / ghi đè theo chi nhánh, khoá). Giá trị này chỉ là fallback khi chưa có policy.
     */
    @Value("${app.attendance.absence-consumes-session:false}")
    private boolean absenceConsumesSession;

    /** Q2: số buổi tối đa được học nợ khi đã dùng hết buổi đã đóng; vượt thì chặn điểm danh và quét cổng. Chính sách {@code attendance.maxDebtSessions} ghi đè. */
    @Value("${app.attendance.max-debt-sessions:2}")
    private int defaultMaxDebtSessions;

    /**
     * Ghi bút toán mua / nạp buổi cho một thẻ mà caller đã tự cộng vào {@code remaining_sessions} (thẻ mới phát hành
     * hoặc {@code MoovPassKey.addSessions}). Chỉ ghi, không đổi thẻ — để bất biến "bản sao = tổng bút toán" giữ nguyên.
     * Thẻ không theo buổi, hoặc chưa gắn học viên + lớp, không thuộc sổ.
     */
    @Transactional
    public void recordPurchase(MoovPassKey key, int sessions, String refType, Integer refId, Integer actorUserId) {
        if (!tracks(key, sessions)) return;
        var price = purchasePricing.atPurchase(key, refType, refId);
        recordPurchase(key, sessions, refType, refId, actorUserId, price.amount(), price.currency());
    }

    /** C2: amount is the ACTUAL amount paid for this lot, after discount; zero is an explicit gift. */
    @Transactional
    public void recordPurchase(MoovPassKey key, int sessions, String refType, Integer refId, Integer actorUserId,
                               java.math.BigDecimal amount, String currency) {
        if (!tracks(key, sessions)) return;
        if (amount != null && (amount.signum() < 0 || amount.signum() > 0 && (currency == null || currency.isBlank()))) {
            throw new BusinessException("SESSION_LOT_PRICE_INVALID", "A paid session lot needs a non-negative amount and currency.");
        }
        ledgerRepository.save(SessionLedgerEntry.builder()
                .studentId(key.getStudentId()).classId(key.getClassId()).moovPassKeyId(key.getId())
                .entryType(LedgerEntryType.PURCHASE).quantity(sessions)
                .refType(refType).refId(refId).actorUserId(actorUserId)
                .lotAmount(amount).lotCurrency(currency).unitPrice(unitPrice(amount, sessions)).build());
    }

    private boolean tracks(MoovPassKey key, int sessions) {
        return key != null && key.getId() != null && sessions > 0 && key.getPassType() == 3
                && key.getStudentId() != null && key.getClassId() != null;
    }

    private java.math.BigDecimal unitPrice(java.math.BigDecimal amount, int sessions) {
        return amount == null ? null : amount.divide(java.math.BigDecimal.valueOf(sessions), 8, java.math.RoundingMode.HALF_UP);
    }

    @Transactional(readOnly = true)
    public SessionLotAccounting.Valuation lotValue(Integer studentId, Integer classId, java.util.Collection<Integer> keyIds) {
        return SessionLotAccounting.value(lotRows(studentId,classId),keyIds);
    }

    /** A return to an earlier class starts a new acquisition cycle even when the same card is reused. */
    @Transactional(readOnly=true)
    public java.util.List<SessionLedgerEntry> lotRows(Integer studentId,Integer classId) {
        var rows=ledgerRepository.findByStudentIdAndClassIdOrderByCreatedAtAscIdAsc(studentId,classId);
        Integer transferId=enrollmentRepository.findByStudentIdAndClassId(studentId,classId)
                .map(e -> e.getEnrollmentTransferId()).orElse(null);
        if (transferId==null) return rows;
        Integer first=rows.stream().filter(e -> e.getEntryType()==LedgerEntryType.TRANSFER_IN && transferId.equals(e.getRefId())
                        && ("TRANSFER_PRICED".equals(e.getRefType()) || "TRANSFER_GIFT".equals(e.getRefType())))
                .map(SessionLedgerEntry::getId).min(Integer::compareTo).orElse(null);
        return first==null ? java.util.List.of() : rows.stream().filter(e -> e.getId()>=first).toList();
    }

    /** Snapshot each FIFO portion on the destination, including its original purchase, even across multiple transfers. */
    private void recordTransfer(MoovPassKey from, MoovPassKey to, int quantity, String reason,
                                String refType, Integer outgoingRef, Integer incomingRef, Integer actorUserId) {
        var entries = lotRows(from.getStudentId(),from.getClassId());
        java.util.List<SessionLotAccounting.Slice> slices;
        try {
            slices = SessionLotAccounting.transferLots(entries, from.getId(), quantity);
        } catch (IllegalStateException ex) {
            throw new BusinessException("SESSION_LEDGER_MISMATCH", "Reconcile the card balance with its session ledger before transferring.");
        }
        ledgerRepository.save(SessionLedgerEntry.builder()
                .studentId(from.getStudentId()).classId(from.getClassId()).moovPassKeyId(from.getId())
                .entryType(LedgerEntryType.TRANSFER_OUT).quantity(-quantity)
                .refType(refType).refId(outgoingRef).reason(reason).actorUserId(actorUserId).build());
        for (var slice : slices) {
            ledgerRepository.save(SessionLedgerEntry.builder()
                    .studentId(to.getStudentId()).classId(to.getClassId()).moovPassKeyId(to.getId())
                    .entryType(LedgerEntryType.TRANSFER_IN).quantity(slice.quantity())
                    .lotAmount(slice.amount()).unitPrice(unitPrice(slice.amount(), slice.quantity()))
                    .lotCurrency(slice.currency()).sourceLotId(slice.sourceLotId()).paidLot(slice.paid())
                    .refType(refType).refId(incomingRef).reason(reason).actorUserId(actorUserId).build());
        }
    }

    /** Replace transferred lots by the settled destination price while keeping all gift units free. Caller locks cards. */
    @Transactional
    public void transferPriced(java.util.List<MoovPassKey> keys, Integer destinationClassId, Integer transferId,
                               java.math.BigDecimal destinationValue, String currency, String reason, Integer actorUserId) {
        record CardLots(MoovPassKey key, java.util.List<SessionLotAccounting.Slice> slices) {}
        var cards=new java.util.ArrayList<CardLots>();
        int paid=0;
        for (var key:keys) {
            if (key.getRemainingSessions()<0) throw new BusinessException("SESSION_DEBT_TRANSFER", "Settle owed sessions before transferring.");
            if (key.getRemainingSessions()==0) continue;
            var rows=lotRows(key.getStudentId(),key.getClassId());
            var slices=SessionLotAccounting.transferLots(rows,key.getId(),key.getRemainingSessions());
            paid+=slices.stream().filter(SessionLotAccounting.Slice::paid).mapToInt(SessionLotAccounting.Slice::quantity).sum();
            cards.add(new CardLots(key,slices));
        }
        java.math.BigDecimal allocated=java.math.BigDecimal.ZERO;
        int allocatedSessions=0;
        for (var card:cards) {
            var key=card.key();
            ledgerRepository.save(SessionLedgerEntry.builder().studentId(key.getStudentId()).classId(key.getClassId()).moovPassKeyId(key.getId())
                    .entryType(LedgerEntryType.TRANSFER_OUT).quantity(-key.getRemainingSessions())
                    .refType("PRICED_TRANSFER").refId(transferId).reason(reason).actorUserId(actorUserId).build());
            for (var slice:card.slices()) {
                java.math.BigDecimal amount=java.math.BigDecimal.ZERO;
                if (slice.paid()) {
                    allocatedSessions+=slice.quantity();
                    java.math.BigDecimal cumulative=allocatedSessions==paid ? destinationValue
                            : destinationValue.multiply(java.math.BigDecimal.valueOf(allocatedSessions))
                                .divide(java.math.BigDecimal.valueOf(paid),2,java.math.RoundingMode.HALF_UP);
                    amount=cumulative.subtract(allocated);
                    allocated=cumulative;
                }
                ledgerRepository.save(SessionLedgerEntry.builder().studentId(key.getStudentId()).classId(destinationClassId).moovPassKeyId(key.getId())
                        .entryType(LedgerEntryType.TRANSFER_IN).quantity(slice.quantity()).lotAmount(amount).unitPrice(unitPrice(amount,slice.quantity()))
                        .lotCurrency(currency).paidLot(slice.paid()).refType(slice.paid()?"TRANSFER_PRICED":"TRANSFER_GIFT").refId(transferId)
                        .reason(reason).actorUserId(actorUserId).build());
            }
        }
        if (allocated.compareTo(destinationValue)!=0) throw new BusinessException("TRANSFER_VALUE_MISMATCH", "Session value changed; refresh the transfer quote.");
        for (var key:keys) {
            if (key.getRemainingSessions()==0) key.revoke("TRANSFERRED");
            else key.setClassId(destinationClassId);
            keyRepository.save(key);
        }
    }

    /**
     * Áp một kết quả điểm danh vào sổ — hàm DUY NHẤT trừ / hoàn buổi theo điểm danh. Idempotent theo (học viên, buổi):
     * có mặt hai lần (giáo viên rồi cổng) chỉ tiêu một buổi; sửa từ có mặt thành vắng thì hoàn lại buổi bằng bút toán đảo.
     *
     * @return số buổi thay đổi: −1 (vừa tiêu), +1 (vừa hoàn), 0 (không đổi)
     */
    @Transactional
    public int applyAttendance(Integer studentId, Integer classId, Integer scheduleId, AttendanceStatus status,
                               Integer attendanceId, Integer actorUserId, String reason) {
        if (studentId == null || classId == null || scheduleId == null) return 0;

        int desired = consumes(status, classId, studentId) ? -1 : 0;
        long current = ledgerRepository.consumedForSchedule(studentId, scheduleId);
        int delta = (int) (desired - current);
        if (delta == 0) return 0;

        // A3-01: học viên đã được cấp buổi (có mua/nhận chuyển) chỉ được nợ tối đa N buổi; học viên chưa từng có thẻ
        // (trung tâm không dùng thẻ cho lớp này) giữ cách cũ: không giới hạn.
        long balanceBefore = ledgerRepository.balanceOfEnrollment(studentId, classId);
        boolean tracked = delta < 0 && ledgerRepository.existsByStudentIdAndClassIdAndEntryTypeIn(
                studentId, classId, List.of(LedgerEntryType.PURCHASE, LedgerEntryType.TRANSFER_IN));
        if (tracked && balanceBefore + delta < -maxDebtSessions(classId)) {
            throw new BusinessException("SESSION_DEBT_LIMIT",
                    "The student has used all paid sessions and reached the debt limit; top up before attending.");
        }

        // Thẻ theo buổi còn hiệu lực mới nhất của (học viên, lớp). Học viên chỉ có một thẻ sống tại một thời điểm
        // (đăng ký lại sau khi nghỉ khoá thẻ cũ), nên hoàn buổi cũng rơi đúng thẻ đã bị trừ trong thực tế.
        List<MoovPassKey> keys = keyRepository.findLiveSessionKeysForUpdate(studentId, classId);
        MoovPassKey key = keys.isEmpty() ? null : keys.get(0);
        LedgerEntryType type = delta < 0
                ? (status == AttendanceStatus.ABSENT ? LedgerEntryType.ABSENCE_CHARGED : LedgerEntryType.CONSUME)
                : LedgerEntryType.CONSUME_REVERSAL;

        ledgerRepository.save(SessionLedgerEntry.builder()
                .studentId(studentId)
                .classId(classId)
                .moovPassKeyId(key == null ? null : key.getId())
                .entryType(type)
                .quantity(delta)
                .classScheduleId(scheduleId)
                .attendanceId(attendanceId)
                .refType("ATTENDANCE")
                .refId(attendanceId)
                .reason(reason)
                .actorUserId(actorUserId)
                .build());

        if (key != null) {
            key.setRemainingSessions(key.getRemainingSessions() + delta);
            keyRepository.save(key);
        }
        if (tracked && balanceBefore + delta < 0) {
            notifyDebt(studentId, classId, (int) -(balanceBefore + delta));
        }
        return delta;
    }

    /** Số buổi tối đa được nợ ở một lớp (Q2): chính sách trung tâm → chi nhánh → khoá, mặc định 2. */
    @Transactional(readOnly = true)
    public int maxDebtSessions(Integer classId) {
        ClassEntity clazz = classId == null ? null : classRepository.findById(classId).orElse(null);
        if (clazz == null) return Math.max(0, defaultMaxDebtSessions);
        Integer rootId = partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
        if (rootId == null) return Math.max(0, defaultMaxDebtSessions);
        Integer branchId = rootId.equals(clazz.getPartnerId()) ? null : clazz.getPartnerId();
        return Math.max(0, academicPolicies.intValue(rootId, branchId, clazz.getCourseId(), "attendance",
                "maxDebtSessions", defaultMaxDebtSessions));
    }

    /** Mỗi buổi học nợ báo phụ huynh và lễ tân của chi nhánh (Q2). Thông báo hỏng không làm hỏng điểm danh. */
    private void notifyDebt(Integer studentId, Integer classId, int debt) {
        ClassEntity clazz = classRepository.findById(classId).orElse(null);
        if (clazz == null) return;
        Integer rootId = partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
        if (rootId == null) return;
        notifier.toParentOf(studentId, rootId, ParentNotificationI18n.Key.SESSION_DEBT_TITLE,
                ParentNotificationI18n.Key.SESSION_DEBT_BODY, debt, clazz.getClassName(), maxDebtSessions(classId));
        notifier.toStaffAbout(studentId, clazz.getPartnerId(), rootId, "session_debt",
                ParentNotificationI18n.Key.SESSION_DEBT_STAFF_TITLE, ParentNotificationI18n.Key.SESSION_DEBT_STAFF_BODY,
                clazz.getClassName(), debt);
    }

    /**
     * Điểm danh nào tiêu một buổi, theo chính sách của lớp (trung tâm → chi nhánh → khoá). Nghỉ có phép (đã duyệt hoặc
     * đang xin) không tiêu — sinh quyền học bù ở {@code MakeupService}.
     */
    @Transactional(readOnly = true)
    public boolean consumes(AttendanceStatus status, Integer classId) {
        return consumes(status, classId, null);
    }

    /** Như {@link #consumes(AttendanceStatus, Integer)}, nhưng "vắng có trừ buổi không" theo điều khoản lúc đăng ký của học viên (C3). */
    @Transactional(readOnly = true)
    public boolean consumes(AttendanceStatus status, Integer classId, Integer studentId) {
        if (status == null) return false;
        return switch (status) {
            case PRESENT, LATE -> true;
            case ABSENT -> absenceConsumes(classId, studentId);
            case LEAVE_REQUESTED, LEAVE_APPROVED -> false;
        };
    }

    private boolean absenceConsumes(Integer classId, Integer studentId) {
        ClassEntity clazz = classId == null ? null : classRepository.findById(classId).orElse(null);
        if (clazz == null) return absenceConsumesSession;
        Integer rootId = partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
        if (rootId == null) return absenceConsumesSession;
        Integer branchId = rootId.equals(clazz.getPartnerId()) ? null : clazz.getPartnerId();
        return enrollmentTerms.of(studentId, classId, rootId, branchId, clazz.getCourseId())
                .boolValue("attendance", "absenceConsumesSession", absenceConsumesSession);
    }

    /** Số buổi học viên đã tiêu ở một lớp (điểm danh có mặt / đi muộn / vắng bị tính, đã trừ phần hoàn). */
    @Transactional(readOnly = true)
    public long consumedSessions(Integer studentId, Integer classId) {
        return ledgerRepository.consumedForEnrollment(studentId, classId);
    }

    /**
     * Mất toàn bộ buổi còn lại của (học viên, lớp) khi rút lớp: mỗi thẻ ghi một bút toán FORFEIT và về 0. Gồm cả thẻ đang
     * bị khoá vì bảo lưu. Buổi quy đổi thành tín dụng cũng đi đường này — tiền đã trả lại thì buổi không còn.
     *
     * @return tổng số buổi đã mất
     */
    @Transactional
    public int forfeitRemaining(Integer studentId, Integer classId, String reason, Integer actorUserId, Integer exitId) {
        java.util.Map<Integer, MoovPassKey> keys = new java.util.LinkedHashMap<>();
        keyRepository.findLiveSessionKeysForUpdate(studentId, classId).forEach(k -> keys.put(k.getId(), k));
        keyRepository.findByStudentId(studentId).stream()
                .filter(k -> k.getPassType() == 3 && classId.equals(k.getClassId()) && k.isRevoked()
                        && MoovPassKey.REVOKE_REASON_FROZEN.equals(k.getRevokedReason()))
                .forEach(k -> keys.putIfAbsent(k.getId(), k));
        int forfeited = 0;
        for (MoovPassKey key : keys.values()) {
            int remaining = key.getRemainingSessions();
            if (remaining <= 0) continue;
            ledgerRepository.save(SessionLedgerEntry.builder()
                    .studentId(studentId).classId(classId).moovPassKeyId(key.getId())
                    .entryType(LedgerEntryType.FORFEIT).quantity(-remaining)
                    .refType("ENROLLMENT_EXIT").refId(exitId).reason(reason).actorUserId(actorUserId).build());
            key.setRemainingSessions(0);
            keyRepository.save(key);
            forfeited += remaining;
        }
        return forfeited;
    }

    /**
     * Chuyển {@code quantity} buổi còn lại từ thẻ của lớp cũ sang thẻ của lớp mới (buổi dư cuối khoá, L4/L5): TRANSFER_OUT trên
     * thẻ cũ + TRANSFER_IN trên thẻ mới, cả hai đổi {@code remaining_sessions} cùng transaction nên bất biến "bản sao = tổng sổ"
     * giữ nguyên ở từng thẻ.
     */
    @Transactional
    public void carryOver(MoovPassKey from, MoovPassKey to, int quantity, String reason, Integer refId) {
        if (quantity <= 0) return;
        recordTransfer(from, to, quantity, reason, "RENEWAL_CARRY", refId, refId, null);
        from.setRemainingSessions(from.getRemainingSessions() - quantity);
        to.setRemainingSessions(to.getRemainingSessions() + quantity);
        to.setTotalSessions(to.getTotalSessions() + quantity);
        keyRepository.save(from);
        keyRepository.save(to);
    }

    /** Số dư của học viên ở một lớp, mọi thẻ cộng lại. */
    @Transactional(readOnly = true)
    public long balanceOfEnrollment(Integer studentId, Integer classId) {
        return ledgerRepository.balanceOfEnrollment(studentId, classId);
    }

    /**
     * Thẻ có số buổi ghi trên thẻ lệch tổng bút toán. Rỗng = khớp. Mỗi phần tử: [keyId, remaining_sessions, tổng sổ].
     * Lệch nghĩa là có chỗ sửa {@code remaining_sessions} mà không qua sổ — phải tìm ra chỗ đó.
     */
    @Transactional(readOnly = true)
    public List<Object[]> findKeysOutOfBalance() {
        return ledgerRepository.findKeysOutOfBalance();
    }
}
