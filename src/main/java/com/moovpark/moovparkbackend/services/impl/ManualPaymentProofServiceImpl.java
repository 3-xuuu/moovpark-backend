package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.utils.AuditChangeContext;
import com.moovpark.moovparkbackend.dto.response.ManualPaymentProofResponses.PaymentBankOption;
import com.moovpark.moovparkbackend.dto.response.ManualPaymentProofResponses.ProofPage;
import com.moovpark.moovparkbackend.dto.response.ManualPaymentProofResponses.ProofSummary;
import com.moovpark.moovparkbackend.dto.response.PaymentSenderResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.BankAccount;
import com.moovpark.moovparkbackend.models.ManualPaymentProof;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.MoovPassTopUpRequest;
import com.moovpark.moovparkbackend.models.Notification;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PaymentSenderInfo;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.enums.ManualPaymentProofStatus;
import com.moovpark.moovparkbackend.models.enums.MoovPassTopUpRequestStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.ManualPaymentProofRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassTopUpRequestRepository;
import com.moovpark.moovparkbackend.repositories.PointTopupRepository;
import com.moovpark.moovparkbackend.repositories.PointProgramRepository;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import com.moovpark.moovparkbackend.models.PointProgram;
import com.moovpark.moovparkbackend.models.PointTopup;
import com.moovpark.moovparkbackend.models.enums.PointTopupStatus;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.repositories.NotificationRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.services.BankAccountService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.ManualPaymentProofService;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import com.moovpark.moovparkbackend.services.payment.ManualPaymentApplyDispatcher;
import com.moovpark.moovparkbackend.services.payment.TuitionReferenceCode;
import com.moovpark.moovparkbackend.services.payment.VietQrService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Chuyển khoản tay + upload ảnh khi trung tâm CHƯA connect cổng thanh toán —
 * xem javadoc {@code ManualPaymentApplier} cho lý do tách hẳn khỏi
 * {@code TuitionPaymentIntent}/{@code TuitionPaymentGatewayResolver}.
 *
 * <p><b>WHY service riêng đọc trực tiếp {@code TuitionChargeRepository} +
 * {@code MoovPassTopUpRequestRepository} thay vì 1 abstraction "nguồn" chung?</b>
 * Khác với việc ÁP tiền (đã có {@link ManualPaymentApplier} tổng quát hoá tốt),
 * việc XÁC ĐỊNH "nguồn này còn hợp lệ để nộp ảnh không, số tiền bao nhiêu, thuộc
 * center nào" cần đọc field RIÊNG của từng loại (charge.status vs request.status
 * là 2 enum khác nhau, không gộp về 1 interface mà không mất type-safety). Đây là
 * đánh đổi chấp nhận được — mirror chính xác cách
 * {@code RegistrationServiceImpl.resolvePaymentBankPartnerId} cũng đọc trực tiếp
 * theo từng nguồn cụ thể chứ không trừu tượng hoá quá sớm.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ManualPaymentProofServiceImpl implements ManualPaymentProofService {

    private final ManualPaymentProofRepository proofRepository;
    private final TuitionChargeRepository tuitionChargeRepository;
    private final MoovPassTopUpRequestRepository topUpRequestRepository;
    /** Ví điểm W2: lần nạp điểm trả bằng chuyển khoản + ảnh (chỉ phụ huynh — proof gắn parentId). */
    private final PointTopupRepository pointTopupRepository;
    private final PointWalletRepository pointWalletRepository;
    private final PointProgramRepository pointProgramRepository;
    private final MoovPassKeyRepository keyRepository;
    private final PartnerRepository partnerRepository;
    private final ParentRepository parentRepository;
    /** Đợt B: enrich hàng chờ (tên HV / tên staff duyệt) — batch theo trang, không N+1. */
    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final BankAccountService bankAccountService;
    private final FileService fileService;
    private final NotificationRepository notificationRepository;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;
    private final ManualPaymentApplyDispatcher applyDispatcher;
    /** Đợt D: VietQR động cho luồng chuyển khoản tay (trước chỉ guest order có). */
    private final VietQrService vietQrService;

    /** Kết quả tra cứu 1 nguồn — gói lại để các method dùng chung không phải switch lặp lại. */
    private record SourceInfo(Integer partnerId, Integer parentId, BigDecimal amount,
                               String currencyCode, String label, boolean eligible, String ineligibleReason) {}

    // ──────────────────────────────────────────────────────────────────────────
    // DANH SÁCH STK
    // ──────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<PaymentBankOption> listBankAccounts(TuitionPaymentSourceType sourceType, Integer sourceRefId,
                                                     Integer parentId) {
        SourceInfo info = resolveSource(sourceType, sourceRefId, parentId);
        // Đợt D: mã đối chiếu theo KHOẢN + VietQR động khoá sẵn tiền/nội dung — PH quét là
        // xong, không gõ tay số tiền/nội dung (nguồn sai lệch lớn nhất khi đối chiếu sao kê).
        String content = TuitionReferenceCode.supports(sourceType)
                ? TuitionReferenceCode.forSource(sourceType, sourceRefId) : null;
        boolean vnd = "VND".equalsIgnoreCase(info.currencyCode());
        return bankAccountService.listActiveForPayment(info.partnerId()).stream()
                .map(d -> {
                    String dynamic = vnd && content != null
                            ? vietQrService.buildQuickLinkUrl(d.bankBin(), d.bankAccountNumber(), info.amount(), content)
                            : null;
                    return new PaymentBankOption(d.index(), d.id(), d.bankAccountNumber(), d.bankName(),
                            d.accountHolder(), dynamic != null ? dynamic : d.qrCodeUrl(), d.active(), d.bankBin(),
                            content, dynamic != null);
                })
                .toList();
    }

    // ──────────────────────────────────────────────────────────────────────────
    // PHỤ HUYNH: NỘP ẢNH
    // ──────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public ProofSummary submit(TuitionPaymentSourceType sourceType, Integer sourceRefId, Integer parentId,
                               Integer bankAccountIndex, String note, PaymentSenderInfo sender,
                               MultipartFile proofImage) {
        if (proofImage == null || proofImage.isEmpty()) {
            throw new BusinessException("Please attach the transfer screenshot.");
        }
        com.moovpark.moovparkbackend.utils.UploadContentGuard.assertProofSize(proofImage);
        // Tên chủ TK gửi là thứ staff thấy trên sao kê — không có thì hàng chờ chỉ còn
        // "1 ảnh + 1 số tiền", đối chiếu bằng mắt lại từ đầu.
        if (sender == null || !sender.hasSenderName()) {
            throw new BusinessException("Please enter the name of the account holder who made the transfer.");
        }
        SourceInfo info = resolveSource(sourceType, sourceRefId, parentId);
        if (!info.eligible()) {
            throw new BusinessException(info.ineligibleReason());
        }
        // Trung tâm đã công bố STK thì PH phải nói rõ chuyển vào cái nào — staff mở
        // đúng sao kê. Không có STK nào → vẫn cho nộp (đường liên hệ trực tiếp).
        if (bankAccountIndex == null && !bankAccountService.listActiveForPayment(info.partnerId()).isEmpty()) {
            throw new BusinessException("Please select the bank account you transferred to.");
        }
        // Mirror partial unique index DB — trả lỗi rõ ràng trước khi đụng constraint.
        if (proofRepository.existsBySourceTypeAndSourceRefIdAndStatus(
                sourceType, sourceRefId, ManualPaymentProofStatus.PENDING)) {
            throw new BusinessException(
                    "This payment already has a transfer screenshot pending review — please wait for the center to confirm.");
        }

        // Chủ STK quyết định AI DUYỆT — resolve trước khi snapshot để cả hai đọc cùng
        // một danh sách (zone tự thu → zone; zone chưa khai STK → root).
        Integer bankOwnerId = bankAccountService.resolvePaymentBankOwnerId(info.partnerId());
        BankAccount snapshot = snapshotBankAccount(info.partnerId(), bankAccountIndex);
        String proofUrl = fileService.saveFile(proofImage, "partner/ManualPaymentProof");

        ManualPaymentProof proof = proofRepository.save(ManualPaymentProof.builder()
                .sourceType(sourceType)
                .sourceRefId(sourceRefId)
                .partnerId(info.partnerId())
                .bankOwnerPartnerId(bankOwnerId)
                .parentId(parentId)
                .amount(info.amount())
                .currencyCode(info.currencyCode())
                .bankAccountSnapshot(snapshot)
                .proofUrl(proofUrl)
                .note(note != null && !note.isBlank() ? note.trim() : null)
                .sender(sender)
                .status(ManualPaymentProofStatus.PENDING)
                .submittedAt(LocalDateTime.now())
                .build());

        notifyStaffAboutProof(bankOwnerId, info.label());

        log.info("Manual payment proof submitted: id={}, sourceType={}, sourceRefId={}, amount={} {}",
                proof.getId(), sourceType, sourceRefId, info.amount(), info.currencyCode());
        return toSummary(proof, enrich(List.of(proof)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProofSummary> listForParent(Integer parentId) {
        var proofs = proofRepository.findByParentIdOrderBySubmittedAtDesc(parentId);
        var e = enrich(proofs);
        return proofs.stream().map(p -> toSummary(p, e)).toList();
    }

    // ──────────────────────────────────────────────────────────────────────────
    // STAFF: DUYỆT / TỪ CHỐI
    // ──────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<ProofSummary> listPendingForPartner(Integer partnerId) {
        // TC-C-10: branch ACCOUNTANT/RECEPTION review proofs created by their own branch,
        // even when the receiving bank account belongs to the root tenant.
        List<Integer> sourceOwners = new ArrayList<>();
        sourceOwners.add(partnerId);
        sourceOwners.addAll(partnerRepository.findIdsByParentId(partnerId));
        var proofs = proofRepository.findByPartnerIdInAndStatusOrderBySubmittedAtAsc(
                sourceOwners, ManualPaymentProofStatus.PENDING);
        var e = enrich(proofs);
        return proofs.stream().map(p -> toSummary(p, e)).toList();
    }

    /**
     * Đợt B — xem interface. Lọc + phân trang in-memory sau khi enrich: số proof của 1
     * cây nhỏ (mỗi khoản tối đa 1 PENDING, lịch sử vài trăm/tháng) và tiêu chí tìm nằm ở
     * bảng khác (tên HV/PH) — mirror PartnerInvoiceController. Đổi sang query khi cần.
     */
    @Override
    @Transactional(readOnly = true)
    public ProofPage listForStaff(Integer partnerId, ManualPaymentProofStatus status, String q, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        // TC-C-10: scope by the branch that created the charge. This lets branch
        // ACCOUNTANT/RECEPTION see proofs paid into the root's bank account; the root
        // still sees every child branch.
        List<Integer> sources = new ArrayList<>();
        sources.add(partnerId);
        sources.addAll(partnerRepository.findIdsByParentId(partnerId));

        List<ManualPaymentProof> proofs = status == null
                ? proofRepository.findByPartnerIdInOrderBySubmittedAtDesc(sources)
                : proofRepository.findByPartnerIdInAndStatusOrderBySubmittedAtDesc(sources, status);
        long pendingCount = proofRepository.countByPartnerIdInAndStatus(sources, ManualPaymentProofStatus.PENDING);

        Enrichment e = enrich(proofs);
        List<ProofSummary> all = proofs.stream().map(p -> toSummary(p, e)).toList();

        String needle = q == null ? "" : q.trim().toLowerCase();
        List<ProofSummary> filtered = needle.isEmpty() ? all
                : all.stream().filter(sm -> matches(sm, needle)).toList();

        long total = filtered.size();
        int totalPages = (int) Math.ceil((double) total / safeSize);
        List<ProofSummary> items = filtered.stream().skip((long) safePage * safeSize).limit(safeSize).toList();
        return new ProofPage(items, safePage, safeSize, total, totalPages, pendingCount);
    }

    /** Tìm không phân biệt hoa thường; số tiền so theo chuỗi số thuần (gõ 1500000 khớp 1.500.000). */
    private static boolean matches(ProofSummary sm, String needle) {
        String amount = sm.amount() != null ? sm.amount().stripTrailingZeros().toPlainString() : null;
        String sender = sm.sender() != null ? sm.sender().senderName() : null;
        String ref = sm.sender() != null ? sm.sender().transferRef() : null;
        for (String v : new String[]{sm.parentName(), sm.studentName(), sm.className(), sm.branchName(),
                sm.sourceLabel(), sender, ref, sm.bankAccountNumber(), amount}) {
            if (v != null && v.toLowerCase().contains(needle)) return true;
        }
        return false;
    }

    @Override
    @Transactional
    public ProofSummary confirm(Integer proofId, Integer partnerId, Integer staffUserId) {
        ManualPaymentProof proof = findOwnedProofForStaff(proofId, partnerId);
        if (proof.getStatus() != ManualPaymentProofStatus.PENDING) {
            throw new BusinessException("This transfer screenshot has already been processed.");
        }

        // reviewedBy/At set TRƯỚC khi apply: applier chép sang Invoice.confirmedBy +
        // sender (đợt A). apply=false → throw bên dưới → rollback cả 2 field, không rò.
        proof.setReviewedAt(LocalDateTime.now());
        proof.setReviewedBy(staffUserId);

        boolean applied = applyDispatcher.apply(proof);
        if (!applied) {
            // Đã PAID/CANCELLED qua đường khác trong lúc ảnh còn chờ duyệt (race hiếm —
            // vd trung tâm vừa connect gateway, phụ huynh trả online trước khi staff kịp
            // xem ảnh). KHÔNG được tự ý đánh dấu CONFIRMED khi side-effect không chạy —
            // proof sẽ trơ ở PENDING mãi, staff phải tự nhận ra và reject với lý do rõ.
            throw new BusinessException(
                    "This payment is no longer awaiting payment — it may have been settled another way. "
                            + "Please reject this screenshot with an appropriate reason.");
        }

        AuditChangeContext.record("manualPayment.status", proof.getStatus(), ManualPaymentProofStatus.CONFIRMED);
        proof.setStatus(ManualPaymentProofStatus.CONFIRMED);
        proofRepository.save(proof);

        notifyParentAboutDecision(proof, ParentNotificationI18n.Key.TRANSFER_CONFIRMED_TITLE,
                (lang) -> ParentNotificationI18n.t(
                        lang, ParentNotificationI18n.Key.TRANSFER_CONFIRMED_BODY));

        log.info("Manual payment proof confirmed: id={}, sourceType={}, sourceRefId={}",
                proofId, proof.getSourceType(), proof.getSourceRefId());
        return toSummary(proof, enrich(List.of(proof)));
    }

    @Override
    @Transactional
    public ProofSummary reject(Integer proofId, Integer partnerId, Integer staffUserId, String rawReason) {
        // Phụ huynh đọc đúng chữ này để nộp lại: lý do trống thì họ không biết sửa gì.
        if (rawReason == null || rawReason.isBlank()) {
            throw new BusinessException("Please enter a reason for rejecting this transfer screenshot.");
        }
        final String reason = rawReason.trim();
        ManualPaymentProof proof = findOwnedProofForStaff(proofId, partnerId);
        if (proof.getStatus() != ManualPaymentProofStatus.PENDING) {
            throw new BusinessException("This transfer screenshot has already been processed.");
        }

        AuditChangeContext.record("manualPayment.status", proof.getStatus(), ManualPaymentProofStatus.REJECTED);
        proof.setStatus(ManualPaymentProofStatus.REJECTED);
        proof.setRejectReason(reason);
        proof.setReviewedAt(LocalDateTime.now());
        proof.setReviewedBy(staffUserId);
        proofRepository.save(proof);

        // Lý do từ chối là chữ staff tự gõ — không dịch được, giữ nguyên.
        notifyParentAboutDecision(proof, ParentNotificationI18n.Key.TRANSFER_REJECTED_TITLE,
                (lang) -> reason);

        log.info("Manual payment proof rejected: id={}, reason={}", proofId, reason);
        return toSummary(proof, enrich(List.of(proof)));
    }

    // ──────────────────────────────────────────────────────────────────────────
    // HELPERS — resolve nguồn
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Đọc trạng thái/số tiền/center TRỰC TIẾP từ nguồn — KHÔNG có bảng trung gian nào
     * để tin, vì đây chính là chỗ chống phụ huynh tự gửi số tiền tuỳ ý.
     */
    private SourceInfo resolveSource(TuitionPaymentSourceType sourceType, Integer sourceRefId, Integer parentId) {
        return switch (sourceType) {
            case TUITION_CHARGE -> resolveTuitionCharge(sourceRefId, parentId);
            case MOOVPASS_TOPUP -> resolveTopUpRequest(sourceRefId, parentId);
            case POINT_TOPUP -> resolvePointTopup(sourceRefId, parentId);
            default -> throw new BusinessException(
                    "Source " + sourceType + " does not support manual bank transfers yet.");
        };
    }

    private SourceInfo resolveTuitionCharge(Integer chargeId, Integer parentId) {
        TuitionCharge charge = tuitionChargeRepository.findById(chargeId)
                .orElseThrow(() -> new ResourceNotFoundException("Tuition charge not found: #" + chargeId));
        if (!Objects.equals(charge.getParentId(), parentId)) {
            throw new ForbiddenException("Parents may only pay for their own tuition charges.");
        }
        boolean eligible = charge.getStatus() == TuitionChargeStatus.DUE;
        String label = "Học phí" + (charge.getClassNameSnapshot() != null
                ? " — " + charge.getClassNameSnapshot() : "");
        return new SourceInfo(charge.getPartnerId(), parentId, charge.getTotalAmount(), charge.getCurrencyCode(),
                label, eligible, eligible ? null : "This payment is no longer awaiting payment.");
    }

    private SourceInfo resolveTopUpRequest(Integer requestId, Integer parentId) {
        MoovPassTopUpRequest request = topUpRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Top-up request not found: #" + requestId));
        if (!Objects.equals(request.getParentId(), parentId)) {
            throw new ForbiddenException("Parents may only pay for their own top-up requests.");
        }
        // Chỉ nộp ảnh được SAU KHI staff đã duyệt số buổi + giá — trước đó chưa có số
        // tiền nào được chốt để đối chiếu, mirror đúng điều kiện createPaymentIntent
        // (đường cổng) đã áp.
        boolean eligible = request.getStatus() == MoovPassTopUpRequestStatus.APPROVED;
        MoovPassKey key = keyRepository.findById(request.getMoovPassKeyId()).orElse(null);
        String label = "Nạp " + request.getApprovedSessions() + " buổi"
                + (key != null ? " — thẻ #" + key.getKeyCode() : "");
        return new SourceInfo(request.getPartnerId(), parentId, request.getTotalAmount(), request.getCurrencyCode(),
                label, eligible, eligible ? null : "This request has not been approved or has already been completed.");
    }

    /**
     * Ví điểm W2: lần nạp PENDING của ví PHỤ HUYNH này. Nguồn = root (tiền nạp luôn về tổ hợp, §3.3
     * luật 2), nên STK và người duyệt đều của tổ hợp. Giáo viên chưa đi được đường này: proof gắn
     * {@code parentId} — giáo viên nạp bằng cổng hoặc tại quầy.
     */
    private SourceInfo resolvePointTopup(Integer topupId, Integer parentId) {
        PointTopup topup = pointTopupRepository.findById(topupId)
                .orElseThrow(() -> new ResourceNotFoundException("Top-up not found: #" + topupId));
        boolean own = pointWalletRepository.findById(topup.getWalletId())
                .filter(w -> w.getOwnerType() == PointWalletOwnerType.PARENT && Objects.equals(w.getOwnerId(), parentId))
                .isPresent();
        if (!own) {
            throw new ForbiddenException("Parents may only pay for their own points top-ups.");
        }
        boolean pending = topup.getStatus() == PointTopupStatus.PENDING;
        // W5b: tổ hợp tắt kênh chuyển khoản — không nhận ảnh mới (ảnh đã gửi trước đó vẫn duyệt được).
        boolean transferOpen = pointProgramRepository.findByRootPartnerId(topup.getRootPartnerId())
                .map(PointProgram::isTopupTransferEnabled).orElse(true);
        boolean eligible = pending && transferOpen;
        return new SourceInfo(topup.getRootPartnerId(), parentId, topup.getAmount(), topup.getCurrencyCode(),
                pointTopupLabel(topup), eligible,
                !pending ? "This top-up has already been paid or cancelled."
                        : !transferOpen ? "Bank transfer is turned off for points top-ups." : null);
    }

    private static String pointTopupLabel(PointTopup t) {
        return "Nạp " + (t.getPaidPoints() + t.getBonusPoints()) + " điểm";
    }

    /**
     * GOTCHA: {@code BankAccountDetail.index} là VỊ TRÍ TRONG MẢNG GỐC trên Partner,
     * KHÔNG phải vị trí trong list đã lọc active. Center có STK[0] tắt + STK[1] bật thì
     * listActiveForPayment trả về đúng 1 phần tử mang {@code index=1} — tra bằng
     * {@code banks.get(1)} sẽ IndexOutOfBounds, còn {@code banks.get(0)} thì đúng phần
     * tử nhưng chỉ do may. Phải match theo field index, không theo vị trí list.
     */
    private BankAccount snapshotBankAccount(Integer partnerId, Integer bankAccountIndex) {
        if (bankAccountIndex == null) return null;
        var banks = bankAccountService.listActiveForPayment(partnerId);
        var d = banks.stream()
                .filter(b -> b.index() == bankAccountIndex)
                .findFirst()
                .orElseThrow(() -> new BusinessException("Invalid bank account number."));
        return new BankAccount(d.bankAccountNumber(), d.bankName(), d.accountHolder(), d.qrCodeUrl(),
                d.active(), d.bankBin(), d.id());
    }

    /**
     * Chỉ CHỦ TÀI KHOẢN nhận tiền (hoặc root của chính chủ tài khoản đó) được duyệt.
     *
     * <p><b>WHY không phải partner của nguồn?</b> Zone chưa khai STK riêng thì phụ huynh
     * chuyển tiền vào STK của ROOT. Cho staff zone bấm "đã nhận tiền" là để họ xác nhận
     * một khoản vào tài khoản mà họ không có sao kê để đối chiếu — duyệt nhầm thì charge
     * thành PAID (hoặc buổi được cộng) trong khi trung tâm chưa nhận đồng nào. Zone tự
     * thu bằng STK riêng thì bankOwnerPartnerId chính là zone, zone vẫn tự duyệt bình
     * thường.</p>
     *
     * <p>Root vẫn duyệt được proof của zone con (nhánh {@code parentId}) — root là bên
     * chịu trách nhiệm cuối, mirror bank-account pending approval.</p>
     */
    private ManualPaymentProof findOwnedProofForStaff(Integer proofId, Integer partnerId) {
        ManualPaymentProof proof = proofRepository.findByIdForUpdate(proofId)
                .orElseThrow(() -> new ResourceNotFoundException("Manual payment proof not found: #" + proofId));
        // Dòng cũ (trước V20260907_04) không có bankOwnerPartnerId → rơi về partnerId.
        Integer bankOwnerId = proof.getBankOwnerPartnerId() != null
                ? proof.getBankOwnerPartnerId() : proof.getPartnerId();
        boolean bankOwner = bankOwnerId != null && (
                bankOwnerId.equals(partnerId)
                || partnerRepository.findById(bankOwnerId)
                        .map(p -> partnerId.equals(p.getParentId())).orElse(false));
        // TC-C-10: the branch that created the charge also reviews it. A branch accountant
        // can reconcile the transfer in their own statement, and FinanceSettingsService
        // still gates who is allowed to confirm payments.
        boolean sourceOwner = proof.getPartnerId() != null && (
                proof.getPartnerId().equals(partnerId)
                || partnerRepository.findById(proof.getPartnerId())
                        .map(p -> partnerId.equals(p.getParentId())).orElse(false));
        if (!bankOwner && !sourceOwner) {
            throw new ForbiddenException("Only the branch that created the charge or the owner of the receiving bank account may review this payment proof.");
        }
        return proof;
    }

    /** Báo cho CHỦ STK (người xem được sao kê), không phải partner của nguồn. */
    private void notifyStaffAboutProof(Integer bankOwnerPartnerId, String label) {
        notificationRepository.save(Notification.builder()
                .partnerId(bankOwnerPartnerId)
                .title("Ảnh chuyển khoản mới")
                .message("%s — chờ xác nhận đã nhận tiền".formatted(label))
                .type("manual_payment_proof")
                .url("/admin/manual-payments")
                .createdAt(LocalDateTime.now())
                .build());
    }

    private void notifyParentAboutDecision(ManualPaymentProof proof,
                                           ParentNotificationI18n.Key titleKey,
                                           java.util.function.Function<String, String> bodyFor) {
        try {
            if (proof.getParentId() == null) return;
            var parent = parentRepository.findById(proof.getParentId()).orElse(null);
            if (parent == null || parent.getUserId() == null) return;

            Integer rootTenantId = partnerRepository.findById(proof.getPartnerId())
                    .map(Partner::resolveTenantRootId)
                    .orElse(null);
            if (rootTenantId == null) return;

            // Xem WHY o ban MoovPassTopUpServiceImpl: lang chi biet duoc sau rootTenantId.
            String lang = tenantLanguageService.uiLangFor(rootTenantId);
            notificationService.notifyParentUser(rootTenantId, parent.getUserId(),
                    ParentNotificationI18n.t(lang, titleKey), bodyFor.apply(lang), null);
        } catch (Exception ex) {
            log.warn("Không gửi được thông báo manual-payment cho proof {}: {}", proof.getId(), ex.getMessage());
        }
    }

    /**
     * Dữ liệu phụ trợ batch-load cho 1 danh sách proof (đợt B): nguồn (charge/request/
     * key), tên PH/HV/chi nhánh/staff duyệt. Trước đó labelFor tra nguồn từng dòng (N+1)
     * và không có tên nào.
     */
    private record Enrichment(Map<Integer, TuitionCharge> charges,
                              Map<Integer, MoovPassTopUpRequest> requests,
                              Map<Integer, PointTopup> pointTopups,
                              Map<Integer, MoovPassKey> keys,
                              Map<Integer, String> parentNames,
                              Map<Integer, String> studentNames,
                              Map<Integer, String> partnerNames,
                              Map<Integer, String> userNames) {}

    private Enrichment enrich(List<ManualPaymentProof> proofs) {
        if (proofs.isEmpty()) {
            return new Enrichment(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
        }
        var chargeIds = ids(proofs, p -> p.getSourceType() == TuitionPaymentSourceType.TUITION_CHARGE
                ? p.getSourceRefId() : null);
        var requestIds = ids(proofs, p -> p.getSourceType() == TuitionPaymentSourceType.MOOVPASS_TOPUP
                ? p.getSourceRefId() : null);
        Map<Integer, TuitionCharge> charges = byId(tuitionChargeRepository.findAllById(chargeIds), TuitionCharge::getId);
        Map<Integer, MoovPassTopUpRequest> requests = byId(topUpRequestRepository.findAllById(requestIds),
                MoovPassTopUpRequest::getId);
        Map<Integer, PointTopup> pointTopups = byId(pointTopupRepository.findAllById(ids(proofs,
                p -> p.getSourceType() == TuitionPaymentSourceType.POINT_TOPUP ? p.getSourceRefId() : null)),
                PointTopup::getId);
        var keyIds = requests.values().stream().map(MoovPassTopUpRequest::getMoovPassKeyId)
                .filter(Objects::nonNull).distinct().toList();
        Map<Integer, MoovPassKey> keys = byId(keyRepository.findAllById(keyIds), MoovPassKey::getId);

        var studentIds = charges.values().stream().map(TuitionCharge::getStudentId)
                .filter(Objects::nonNull).distinct().toList();
        Map<Integer, String> studentNames = new java.util.HashMap<>();
        studentRepository.findAllById(studentIds).forEach(st -> studentNames.put(st.getId(), nz(st.getFullName())));
        Map<Integer, String> parentNames = new java.util.HashMap<>();
        parentRepository.findAllById(ids(proofs, ManualPaymentProof::getParentId))
                .forEach(pa -> parentNames.put(pa.getId(), nz(pa.getFullName())));
        Map<Integer, String> partnerNames = new java.util.HashMap<>();
        partnerRepository.findAllById(ids(proofs, ManualPaymentProof::getPartnerId))
                .forEach(pt -> partnerNames.put(pt.getId(), nz(pt.getName())));
        Map<Integer, String> userNames = new java.util.HashMap<>();
        userRepository.findAllById(ids(proofs, ManualPaymentProof::getReviewedBy)).forEach(u -> userNames.put(u.getId(),
                u.getFullName() != null && !u.getFullName().isBlank() ? u.getFullName() : u.getUsername()));
        return new Enrichment(charges, requests, pointTopups, keys, parentNames, studentNames, partnerNames, userNames);
    }

    private static String nz(String v) { return v == null ? "" : v; }

    private static List<Integer> ids(List<ManualPaymentProof> proofs,
                                     java.util.function.Function<ManualPaymentProof, Integer> fn) {
        return proofs.stream().map(fn).filter(Objects::nonNull).distinct().toList();
    }

    private static <T> Map<Integer, T> byId(Iterable<T> items, java.util.function.Function<T, Integer> idFn) {
        Map<Integer, T> m = new java.util.HashMap<>();
        for (T t : items) m.put(idFn.apply(t), t);
        return m;
    }

    private ProofSummary toSummary(ManualPaymentProof p, Enrichment e) {
        String label = p.getSourceType() != null ? p.getSourceType().name() : null;
        String studentName = null;
        String className = null;
        if (p.getSourceType() == TuitionPaymentSourceType.TUITION_CHARGE) {
            TuitionCharge c = e.charges().get(p.getSourceRefId());
            if (c != null) {
                className = c.getClassNameSnapshot();
                studentName = e.studentNames().get(c.getStudentId());
                label = "Học phí" + (className != null ? " — " + className : "");
            }
        } else if (p.getSourceType() == TuitionPaymentSourceType.MOOVPASS_TOPUP) {
            MoovPassTopUpRequest r = e.requests().get(p.getSourceRefId());
            if (r != null) {
                MoovPassKey key = e.keys().get(r.getMoovPassKeyId());
                label = "Nạp " + r.getApprovedSessions() + " buổi" + (key != null ? " — thẻ #" + key.getKeyCode() : "");
                if (key != null) {
                    if (key.getStudent() != null) studentName = key.getStudent().getFullName();
                    if (key.getClassEntity() != null) className = key.getClassEntity().getClassName();
                }
            }
        } else if (p.getSourceType() == TuitionPaymentSourceType.POINT_TOPUP) {
            PointTopup t = e.pointTopups().get(p.getSourceRefId());
            if (t != null) label = pointTopupLabel(t);
        }
        return new ProofSummary(
                p.getId(),
                p.getSourceType() != null ? p.getSourceType().name() : null,
                p.getSourceRefId(),
                label,
                p.getAmount(),
                p.getCurrencyCode(),
                p.getProofUrl(),
                p.getNote(),
                p.getStatus() != null ? p.getStatus().name() : null,
                p.getRejectReason(),
                p.getBankAccountSnapshot() != null ? p.getBankAccountSnapshot().bankName() : null,
                p.getBankAccountSnapshot() != null ? p.getBankAccountSnapshot().bankAccountNumber() : null,
                p.getSubmittedAt(),
                p.getReviewedAt(),
                PaymentSenderResponse.from(p.getSender()),
                p.getParentId() != null ? e.parentNames().get(p.getParentId()) : null,
                studentName,
                className,
                p.getPartnerId(),
                p.getPartnerId() != null ? e.partnerNames().get(p.getPartnerId()) : null,
                p.getReviewedBy() != null ? e.userNames().get(p.getReviewedBy()) : null);
    }
}
