package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.MoovPassTopUpRequest;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PayrollItem;
import com.moovpark.moovparkbackend.models.PayrollPeriod;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.MoovPassTopUpRequestStatus;
import com.moovpark.moovparkbackend.models.enums.PayrollItemType;
import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassTopUpRequestRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PayrollItemRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Hoa hồng tư vấn tái tục cho giáo viên — sinh dòng {@code COMMISSION} trong kỳ lương.
 *
 * <h2>Vì sao chạy lúc TẠO KỲ LƯƠNG, không phải lúc phụ huynh trả tiền</h2>
 *
 * <p>Cách hiển nhiên là bắn hoa hồng ngay khi tiền vào. Nhưng dòng lương phải nằm
 * trong một kỳ lương, mà kỳ do quản lý tạo tay theo tháng. Bắn theo sự kiện thì gặp
 * hai ngã cụt: kỳ của tháng đó CHƯA tồn tại (phải tự tạo kỳ như một tác dụng phụ của
 * việc phụ huynh bấm thanh toán — quá nặng tay), hoặc kỳ đã KHOÁ/ĐÃ CHI (dòng mới rơi
 * vào khoảng không, im lặng mất hoa hồng của giáo viên).</p>
 *
 * <p>Tính lúc {@code generatePeriod} thì cả hai biến mất: luôn có sẵn kỳ DRAFT để ghi
 * vào, và quản lý bấm tạo lại bao nhiêu lần cũng được — thao tác vốn đã idempotent,
 * còn ở đây được bảo vệ bởi khoá nguồn (một sự kiện chỉ đẻ đúng một dòng, mãi mãi).
 * Khoản trả muộn của tháng trước sẽ được nhặt ở lần generate kế tiếp.</p>
 *
 * <h2>Định nghĩa "tái tục"</h2>
 *
 * <ul>
 *   <li><b>Học phí lớp:</b> chỉ tính khi học sinh ĐÃ TỪNG đóng tiền trước đó trong
 *       cùng cây tenant. Lần đầu là tuyển sinh, không phải tái tục.
 *       Mọi khoản học phí đều ra một hoá đơn gắn đơn đăng ký, dù thu bằng phiếu thu, link
 *       thanh toán cũ hay nhân viên xác nhận tay. Hoá đơn đã đi qua phiếu thu tính theo
 *       phiếu thu (khoá {@link #SOURCE_TUITION}); hoá đơn còn lại tính theo chính hoá đơn
 *       (khoá {@link #SOURCE_REGISTRATION_INVOICE}). Hai tập này không giao nhau nên
 *       không bao giờ trả hai lần cho một khoản thu.</li>
 *   <li><b>Nạp buổi MoovPass:</b> tự thân đã là tái tục — thẻ phải tồn tại rồi mới
 *       nạp thêm được.</li>
 * </ul>
 *
 * <p>Người hưởng là giáo viên của LỚP CŨ (lớp học sinh đang theo học lúc tái tục),
 * không phải lớp mới đăng ký: công thuyết phục phụ huynh học tiếp thuộc về người đang
 * dạy đứa trẻ.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RenewalCommissionService {

    /** Khoá nguồn — cùng namespace với {@code ux_payroll_item_source}. */
    public static final String SOURCE_TUITION = "RENEWAL_TUITION";
    /** Học phí không đi qua phiếu thu (xác nhận tay, link thanh toán cũ): khoá là id hoá đơn. */
    public static final String SOURCE_REGISTRATION_INVOICE = "RENEWAL_REGISTRATION";
    public static final String SOURCE_MOOVPASS_TOPUP = "RENEWAL_MOOVPASS_TOPUP";

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final PartnerRepository partnerRepository;
    private final TuitionChargeRepository tuitionChargeRepository;
    private final InvoiceRepository invoiceRepository;
    private final MoovPassTopUpRequestRepository topUpRequestRepository;
    private final MoovPassKeyRepository moovPassKeyRepository;
    private final ClassRepository classRepository;
    private final TeacherRepository teacherRepository;
    private final PayrollItemRepository payrollItemRepository;

    /**
     * Ghi hoa hồng tái tục cho mọi khoản đã thu trong tháng của kỳ này.
     *
     * @param coveredNodeIds node mà kỳ lương này trả (P4.10, docs/ROLE_FUNCTION_MAP.md §11.13):
     *                       kỳ của root = root + chi nhánh CHƯA tự chạy lương; kỳ của chi nhánh
     *                       = đúng chi nhánh đó. Tính trên cả cây thì khoản thu của chi nhánh tự
     *                       chạy lương sẽ được trả hai lần — ở kỳ root và ở kỳ chi nhánh.
     * @return số dòng vừa ghi thêm (0 khi trung tâm tắt hoa hồng hoặc đã ghi đủ)
     */
    @Transactional
    public int accrueFor(PayrollPeriod period, List<Integer> coveredNodeIds) {
        Partner node = partnerRepository.findById(period.getPartnerId()).orElse(null);
        if (node == null) return 0;
        // Tỷ lệ là chính sách CẢ CHUỖI, luôn đặt ở root — kể cả khi kỳ lương là của chi nhánh
        //   (cột của chi nhánh luôn 0, đọc nó là tắt hoa hồng cho mọi chi nhánh).
        Partner root = node.getParentId() == null
                ? node
                : partnerRepository.findById(node.getParentId()).orElse(null);
        if (root == null) return 0;

        BigDecimal percent = root.getRenewalCommissionPercent();
        if (percent == null || percent.signum() <= 0) return 0; // trung tâm chưa bật

        List<Integer> partnerIds = coveredNodeIds;
        LocalDateTime from = period.getPeriod().withDayOfMonth(1).atStartOfDay();
        // Nửa khoảng [đầu tháng, đầu tháng sau) diễn đạt bằng cận trên inclusive:
        // JPA Between là inclusive hai đầu, trừ 1 nano để không nuốt sang tháng sau.
        LocalDateTime to = period.getPeriod().withDayOfMonth(1).plusMonths(1).atStartOfDay().minusNanos(1);

        // Lớp → giáo viên và "giáo viên thuộc cây" tra 1 lần cho mỗi id trong lượt này
        // (trước: lặp lại cho mọi khoản thu của cùng lớp / cùng giáo viên).
        Lookups lookups = new Lookups(new HashMap<>(), new HashMap<>());
        int created = 0;
        created += accrueTuition(period, root, partnerIds, percent, from, to, lookups);
        created += accrueRegistrationInvoices(period, root, partnerIds, percent, from, to, lookups);
        created += accrueTopUps(period, root, partnerIds, percent, from, to, lookups);
        if (created > 0) {
            log.info("Renewal commission: ghi {} dòng cho kỳ {} của tenant {}",
                    created, period.getPeriod(), root.getId());
        }
        return created;
    }

    /** Bộ nhớ tạm trong 1 lượt accrueFor: classId → teacherId (null = không có), teacherId → thuộc cây root. */
    private record Lookups(Map<Integer, Optional<Integer>> teacherByClass, Map<Integer, Boolean> teacherInTree) {}

    private int accrueTuition(PayrollPeriod period, Partner root, List<Integer> partnerIds,
                              BigDecimal percent, LocalDateTime from, LocalDateTime to, Lookups lookups) {
        int created = 0;
        for (TuitionCharge charge : tuitionChargeRepository
                .findByPartnerIdInAndStatusAndPaidAtBetween(partnerIds, TuitionChargeStatus.PAID, from, to)) {

            // Lần đóng tiền TRƯỚC ĐÓ vừa xác nhận đây là tái tục, vừa chỉ ra lớp cũ.
            TuitionCharge previous = tuitionChargeRepository
                    .findFirstByStudentIdAndPartnerIdInAndStatusAndPaidAtBeforeOrderByPaidAtDesc(
                            charge.getStudentId(), partnerIds, TuitionChargeStatus.PAID, charge.getPaidAt())
                    .orElse(null);
            if (previous == null) continue; // lần đầu đóng tiền = tuyển sinh mới

            Integer teacherId = teacherOfClass(previous.getClassId(), lookups);
            if (teacherId == null) continue;

            if (writeCommission(period, root, teacherId, percent,
                    charge.getTotalAmount(), charge.getCurrencyCode(),
                    SOURCE_TUITION, charge.getId(), lookups)) {
                created++;
            }
        }
        return created;
    }

    /**
     * Học phí đã thu mà không đi qua phiếu thu: nhân viên xác nhận tay đơn không có phiếu thu, hoặc phụ huynh trả
     * bằng link thanh toán gắn thẳng đơn. Trước đây hai đường này không bao giờ sinh hoa hồng. Hoá đơn đã được
     * một phiếu thu tham chiếu thì bỏ qua — {@link #accrueTuition} đã trả.
     */
    private int accrueRegistrationInvoices(PayrollPeriod period, Partner root, List<Integer> partnerIds,
                                           BigDecimal percent, LocalDateTime from, LocalDateTime to, Lookups lookups) {
        List<Invoice> invoices = invoiceRepository
                .findConfirmedRegistrationInvoicesInRange(partnerIds, InvoiceStatus.CONFIRMED, from, to);
        if (invoices.isEmpty()) return 0;

        Set<Integer> settledByCharge = tuitionChargeRepository
                .findByInvoiceIdIn(invoices.stream().map(Invoice::getId).toList()).stream()
                .map(TuitionCharge::getInvoiceId)
                .collect(Collectors.toSet());
        String currency = root.getCountry() == null || root.getCountry().isBlank()
                ? "VND" : CurrencyResolver.fromCountry(root.getCountry());

        int created = 0;
        for (Invoice invoice : invoices) {
            if (settledByCharge.contains(invoice.getId())) continue;
            if (invoice.getRegistrationRequest() == null) continue;

            List<Invoice> previous = invoiceRepository.findPreviousConfirmedRegistrationInvoices(
                    invoice.getRegistrationRequest().getStudentId(), partnerIds, InvoiceStatus.CONFIRMED,
                    invoice.getConfirmedAt(), PageRequest.of(0, 1));
            if (previous.isEmpty()) continue; // lần đầu đóng tiền = tuyển sinh mới

            Integer teacherId = teacherOfClass(previous.get(0).getRegistrationRequest().getClassId(), lookups);
            if (teacherId == null) continue;

            if (writeCommission(period, root, teacherId, percent, invoice.getAmount(), currency,
                    SOURCE_REGISTRATION_INVOICE, invoice.getId(), lookups)) {
                created++;
            }
        }
        return created;
    }

    private int accrueTopUps(PayrollPeriod period, Partner root, List<Integer> partnerIds,
                             BigDecimal percent, LocalDateTime from, LocalDateTime to, Lookups lookups) {
        int created = 0;
        List<MoovPassTopUpRequest> topUps = topUpRequestRepository
                .findByPartnerIdInAndStatusAndPaidAtBetween(partnerIds, MoovPassTopUpRequestStatus.PAID, from, to);
        // Vé của mọi lượt nạp: 1 câu → findById trong vòng lặp trúng cache cấp 1.
        List<Integer> keyIds = topUps.stream().map(MoovPassTopUpRequest::getMoovPassKeyId)
                .filter(java.util.Objects::nonNull).distinct().toList();
        if (!keyIds.isEmpty()) moovPassKeyRepository.findAllById(keyIds);
        for (MoovPassTopUpRequest topUp : topUps) {

            MoovPassKey key = moovPassKeyRepository.findById(topUp.getMoovPassKeyId()).orElse(null);
            if (key == null) continue;

            Integer teacherId = teacherOfClass(key.getClassId(), lookups);
            if (teacherId == null) continue;

            if (writeCommission(period, root, teacherId, percent,
                    topUp.getTotalAmount(), topUp.getCurrencyCode(),
                    SOURCE_MOOVPASS_TOPUP, topUp.getId(), lookups)) {
                created++;
            }
        }
        return created;
    }

    /**
     * @return true nếu vừa ghi thêm một dòng; false khi bỏ qua (đã ghi, thiếu dữ kiện,
     *         lệch đồng tiền, hoặc số tiền làm tròn về 0)
     */
    private boolean writeCommission(PayrollPeriod period, Partner root, Integer teacherId,
                                    BigDecimal percent, BigDecimal base, String currencyCode,
                                    String sourceType, Integer sourceRefId, Lookups lookups) {
        if (base == null || base.signum() <= 0) return false;

        // Giáo viên phải thuộc đúng cây tenant đang trả lương — chặn dữ liệu bẩn (lớp
        // trỏ tới giáo viên đã chuyển trung tâm) biến thành tiền của tenant khác.
        boolean inTree = lookups.teacherInTree().computeIfAbsent(teacherId,
                id -> teacherRepository.findByIdAndRootTenantId(id, root.getId()).isPresent());
        if (!inTree) return false;

        // Lệch đồng tiền thì BỎ QUA, không quy đổi: payroll đang có sẵn lỗ hổng cộng lẫn
        // hai loại tiền khi partner đổi country (xem PayrollServiceImpl.recomputeTotals).
        // Tự ý quy đổi ở đây là làm lỗ hổng đó rộng thêm bằng một tỉ giá bịa ra.
        if (currencyCode != null && !currencyCode.equalsIgnoreCase(period.getCurrency())) {
            log.warn("Bỏ qua hoa hồng tái tục {}#{}: đồng tiền {} khác đồng tiền kỳ lương {}",
                    sourceType, sourceRefId, currencyCode, period.getCurrency());
            return false;
        }

        if (payrollItemRepository.existsByItemTypeAndSourceTypeAndSourceRefId(
                PayrollItemType.COMMISSION, sourceType, sourceRefId.longValue())) {
            return false; // đã trả cho sự kiện này rồi
        }

        BigDecimal amount = base.multiply(percent)
                .divide(HUNDRED, scaleOf(period.getCurrency()), RoundingMode.HALF_UP);
        if (amount.signum() <= 0) return false;

        payrollItemRepository.save(PayrollItem.builder()
                .periodId(period.getId())
                .partnerId(period.getPartnerId())
                .staffId(teacherId)
                .subjectType(PayrollSubjectType.TEACHER)
                .itemType(PayrollItemType.COMMISSION)
                // Không gán label: phiếu lương tự dịch nhãn "Hoa hồng" theo ngôn ngữ
                // người xem (PayrollI18n). Gán tay ở đây là đóng băng thành một thứ tiếng.
                .amount(amount)
                .currency(period.getCurrency())
                .sourceType(sourceType)
                .sourceRefId(sourceRefId.longValue())
                .rulePercent(percent)
                .baseAmount(base)
                .build());
        return true;
    }

    /** Giáo viên đứng lớp; null khi lớp không còn hoặc chưa phân công. */
    private Integer teacherOfClass(Integer classId, Lookups lookups) {
        if (classId == null) return null;
        return lookups.teacherByClass().computeIfAbsent(classId,
                id -> classRepository.findById(id).map(c -> c.getTeacherId())).orElse(null);
    }

    /** VND không có phần lẻ; đồng tiền 2 chữ số thập phân giữ nguyên phần lẻ. */
    private static int scaleOf(String currencyCode) {
        return CurrencyResolver.minorUnitsPerMajor(currencyCode) == 1 ? 0 : 2;
    }
}
