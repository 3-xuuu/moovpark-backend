package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.PayrollRequests.AddItemRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.GeneratePeriodRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.SetCompensationRequest;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.CompensationView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.ItemView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.PeriodDetail;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.PeriodSummary;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.Payslip;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.StaffRow;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PayrollItem;
import com.moovpark.moovparkbackend.models.PayrollPeriod;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.StaffCompensation;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PayrollItemType;
import com.moovpark.moovparkbackend.models.enums.PayrollPeriodStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PayrollItemRepository;
import com.moovpark.moovparkbackend.repositories.PayrollPeriodRepository;
import com.moovpark.moovparkbackend.repositories.StaffCompensationRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.PayrollService;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Payroll P1 — xem WHY thiết kế "sổ cái, không phải bảng tính" ở
 * V20260811_03__create_payroll.sql và {@link PayrollService}.
 */
@Service
@RequiredArgsConstructor
public class PayrollServiceImpl implements PayrollService {

    private final StaffCompensationRepository compensationRepository;
    private final PayrollPeriodRepository periodRepository;
    private final PayrollItemRepository itemRepository;
    private final StaffRepository staffRepository;
    private final PartnerRepository partnerRepository;
    private final CallerContextService callerContextService;
    private final PdfRenderSupport pdfRenderSupport;

    // ─────────────────────────── Hợp đồng lương ───────────────────────────

    @Override
    @Transactional
    public CompensationView setCompensation(User caller, SetCompensationRequest request) {
        CallerContext ctx = requireManager(caller);
        Staff staff = staffRepository.findByIdAndRootScopeWithUser(request.staffId(), ctx.rootId())
                .orElseThrow(() -> new ResourceNotFoundException("Staff not found: " + request.staffId()));

        LocalDate from = parseDateOrToday(request.effectiveFrom());
        // Đóng hợp đồng đang mở (nếu có) tại đúng ngày hợp đồng mới bắt đầu —
        // KHÔNG update baseAmount của dòng cũ, chỉ set effectiveTo.
        compensationRepository.findByStaffIdAndEffectiveToIsNull(staff.getId())
                .ifPresent(open -> {
                    open.setEffectiveTo(from);
                    compensationRepository.save(open);
                });

        String currency = CurrencyResolver.fromCountry(resolvePartnerCountry(ctx.rootId()));
        StaffCompensation created = compensationRepository.save(StaffCompensation.builder()
                .partnerId(ctx.rootId())
                .staffId(staff.getId())
                .effectiveFrom(from)
                .baseAmount(request.baseAmount())
                .currency(currency)
                .note(request.note())
                .createdBy(caller.getId())
                .build());

        return toCompensationView(created, staff.getFullName());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompensationView> compensationHistory(User caller, Integer staffId) {
        CallerContext ctx = requireManager(caller);
        Staff staff = staffRepository.findByIdAndRootScopeWithUser(staffId, ctx.rootId())
                .orElseThrow(() -> new ResourceNotFoundException("Staff not found: " + staffId));
        return compensationRepository.findByStaffIdOrderByEffectiveFromDesc(staffId).stream()
                .map(c -> toCompensationView(c, staff.getFullName()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompensationView> currentCompensations(User caller) {
        CallerContext ctx = requireManager(caller);
        Map<Integer, Staff> staffById = staffRepository.findWithUserByPartnerId(ctx.rootId()).stream()
                .collect(LinkedHashMap::new, (m, s) -> m.put(s.getId(), s), Map::putAll);
        return compensationRepository.findByPartnerIdOrderByEffectiveFromDesc(ctx.rootId()).stream()
                .filter(c -> c.getEffectiveTo() == null)
                .map(c -> toCompensationView(c, staffById.containsKey(c.getStaffId())
                        ? staffById.get(c.getStaffId()).getFullName() : null))
                .toList();
    }

    // ─────────────────────────── Kỳ lương ───────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<PeriodSummary> listPeriods(User caller) {
        CallerContext ctx = requireManager(caller);
        return periodRepository.findByPartnerIdOrderByPeriodDesc(ctx.rootId()).stream()
                .map(PayrollServiceImpl::toPeriodSummary)
                .toList();
    }

    @Override
    @Transactional
    public PeriodDetail generatePeriod(User caller, GeneratePeriodRequest request) {
        CallerContext ctx = requireManager(caller);
        LocalDate period = parsePeriod(request.period());

        PayrollPeriod payrollPeriod = periodRepository.findByPartnerIdAndPeriod(ctx.rootId(), period)
                .orElseGet(() -> periodRepository.save(PayrollPeriod.builder()
                        .partnerId(ctx.rootId())
                        .period(period)
                        .currency(CurrencyResolver.fromCountry(resolvePartnerCountry(ctx.rootId())))
                        .status(PayrollPeriodStatus.DRAFT)
                        .build()));

        if (payrollPeriod.getStatus() != PayrollPeriodStatus.DRAFT) {
            throw new BusinessException("Kỳ lương đã khoá, không thể sinh lại dòng BASE.");
        }

        // asOf = ngày cuối tháng của kỳ — hợp đồng hiệu lực tại mốc đó mới được tính.
        LocalDate asOf = YearMonth.from(period).atEndOfMonth();
        List<Staff> activeStaff = staffRepository.findWithUserByPartnerId(ctx.rootId()).stream()
                .filter(Staff::isActive)
                .toList();

        for (Staff staff : activeStaff) {
            // Idempotent: chỉ tạo BASE khi kỳ này chưa có (ux_payroll_item_base chặn ở DB,
            // check ở đây để tránh insert-rồi-catch không cần thiết).
            boolean hasBase = itemRepository
                    .findByPeriodIdAndStaffIdAndItemType(payrollPeriod.getId(), staff.getId(), PayrollItemType.BASE)
                    .isPresent();
            if (hasBase) continue;

            compensationRepository.findEffectiveAt(staff.getId(), asOf).ifPresent(comp ->
                    itemRepository.save(PayrollItem.builder()
                            .periodId(payrollPeriod.getId())
                            .partnerId(ctx.rootId())
                            .staffId(staff.getId())
                            .itemType(PayrollItemType.BASE)
                            .label("Lương cứng")
                            .amount(comp.getBaseAmount())
                            .currency(comp.getCurrency())
                            .baseAmount(comp.getBaseAmount())
                            .createdBy(caller.getId())
                            .build()));
        }

        recomputeTotals(payrollPeriod);
        return buildPeriodDetail(payrollPeriod);
    }

    @Override
    @Transactional(readOnly = true)
    public PeriodDetail periodDetail(User caller, Integer periodId) {
        requireManager(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        return buildPeriodDetail(period);
    }

    @Override
    @Transactional
    public ItemView addItem(User caller, Integer periodId, AddItemRequest request) {
        requireManager(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        if (period.getStatus() != PayrollPeriodStatus.DRAFT && request.itemType() != PayrollItemType.ADJUSTMENT) {
            throw new BusinessException("Kỳ lương đã khoá — chỉ thêm được dòng ADJUSTMENT.");
        }
        if (request.itemType() == PayrollItemType.BASE) {
            throw new BusinessException("Dòng BASE sinh tự động khi tạo kỳ, không thêm tay được.");
        }
        Staff staff = staffRepository.findByIdAndRootScopeWithUser(request.staffId(), period.getPartnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Staff not found: " + request.staffId()));

        PayrollItem saved = itemRepository.save(PayrollItem.builder()
                .periodId(period.getId())
                .partnerId(period.getPartnerId())
                .staffId(staff.getId())
                .itemType(request.itemType())
                .label(request.label())
                .amount(request.amount())
                .currency(period.getCurrency())
                .note(request.note())
                .createdBy(caller.getId())
                .build());

        recomputeTotals(period);
        return toItemView(saved, staff.getFullName());
    }

    @Override
    @Transactional
    public void removeItem(User caller, Integer periodId, Integer itemId) {
        requireManager(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        if (period.getStatus() != PayrollPeriodStatus.DRAFT) {
            throw new BusinessException("Kỳ lương đã khoá — không xoá được dòng đã ghi, chỉ thêm ADJUSTMENT đối ứng.");
        }
        PayrollItem item = itemRepository.findById(itemId)
                .filter(i -> i.getPeriodId().equals(period.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Payroll item not found: " + itemId));
        if (item.getItemType() == PayrollItemType.BASE) {
            throw new BusinessException("Không xoá dòng BASE — sửa hợp đồng lương thay vì xoá.");
        }
        itemRepository.delete(item);
        recomputeTotals(period);
    }

    @Override
    @Transactional
    public PeriodDetail lockPeriod(User caller, Integer periodId) {
        requireManager(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        if (period.getStatus() != PayrollPeriodStatus.DRAFT) {
            throw new BusinessException("Kỳ lương không ở trạng thái DRAFT.");
        }
        recomputeTotals(period);
        period.setStatus(PayrollPeriodStatus.LOCKED);
        period.setLockedAt(java.time.LocalDateTime.now());
        period.setLockedBy(caller.getId());
        periodRepository.save(period);
        return buildPeriodDetail(period);
    }

    @Override
    @Transactional
    public PeriodDetail approvePeriod(User caller, Integer periodId) {
        requireRootOwner(caller); // duyệt chi = quyết định chủ trường, không giao ACCOUNTANT
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        if (period.getStatus() != PayrollPeriodStatus.LOCKED) {
            throw new BusinessException("Chỉ duyệt được kỳ đã khoá (LOCKED).");
        }
        period.setStatus(PayrollPeriodStatus.APPROVED);
        period.setApprovedAt(java.time.LocalDateTime.now());
        period.setApprovedBy(caller.getId());
        periodRepository.save(period);
        return buildPeriodDetail(period);
    }

    @Override
    @Transactional
    public PeriodDetail markPaid(User caller, Integer periodId) {
        requireRootOwner(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        if (period.getStatus() != PayrollPeriodStatus.APPROVED) {
            throw new BusinessException("Chỉ chi được kỳ đã duyệt (APPROVED).");
        }
        period.setStatus(PayrollPeriodStatus.PAID);
        period.setPaidAt(java.time.LocalDateTime.now());
        period.setPaidBy(caller.getId());
        periodRepository.save(period);
        return buildPeriodDetail(period);
    }

    // ─────────────────────────── Payslip ───────────────────────────

    @Override
    @Transactional(readOnly = true)
    public Payslip myPayslip(User caller, Integer periodId) {
        Staff self = staffRepository.findByUserId(caller.getId())
                .orElseThrow(() -> new ForbiddenException("Chỉ nhân sự có tài khoản mới xem được phiếu lương của mình."));
        PayrollPeriod period = periodRepository.findById(periodId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found: " + periodId));
        return buildPayslip(period, self);
    }

    @Override
    @Transactional(readOnly = true)
    public Payslip staffPayslip(User caller, Integer periodId, Integer staffId) {
        requireManager(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        Staff staff = staffRepository.findByIdAndRootScopeWithUser(staffId, period.getPartnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Staff not found: " + staffId));
        return buildPayslip(period, staff);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] payslipPdf(User caller, Integer periodId, Integer staffId) {
        Payslip slip = staffId != null ? staffPayslip(caller, periodId, staffId) : myPayslip(caller, periodId);
        String html = renderPayslipHtml(slip);
        return pdfRenderSupport.toPdf(html, "payslip", periodId);
    }

    // ─────────────────────────── Internal ───────────────────────────

    /** Chủ trường (root owner) hoặc ACCOUNTANT ở root — được thao tác bảng lương thường ngày. */
    private CallerContext requireManager(User caller) {
        CallerContext ctx = callerContextService.resolve(caller);
        boolean allowed = ctx.isRootOwner() || (ctx.isRootNode() && ctx.role() == StaffRole.ACCOUNTANT);
        if (!allowed) {
            throw new ForbiddenException("Chỉ chủ trường hoặc kế toán mới quản lý bảng lương.");
        }
        return ctx;
    }

    /** Duyệt chi/chi tiền: chỉ chủ trường — tách khỏi thao tác thường ngày của ACCOUNTANT. */
    private CallerContext requireRootOwner(User caller) {
        CallerContext ctx = callerContextService.resolve(caller);
        if (!ctx.isRootOwner()) {
            throw new ForbiddenException("Chỉ chủ trường mới duyệt/chi bảng lương.");
        }
        return ctx;
    }

    private PayrollPeriod findOwnedPeriod(User caller, Integer periodId) {
        CallerContext ctx = callerContextService.resolve(caller);
        PayrollPeriod period = periodRepository.findById(periodId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found: " + periodId));
        if (!period.getPartnerId().equals(ctx.rootId())) {
            throw new ForbiddenException("Kỳ lương không thuộc tenant của bạn.");
        }
        return period;
    }

    private void recomputeTotals(PayrollPeriod period) {
        List<PayrollItem> items = itemRepository.findByPeriodIdOrderByStaffIdAscItemTypeAsc(period.getId());
        BigDecimal gross = BigDecimal.ZERO;
        BigDecimal deduction = BigDecimal.ZERO;
        for (PayrollItem item : items) {
            if (item.getItemType() == PayrollItemType.DEDUCTION) {
                deduction = deduction.add(item.getAmount().abs());
            } else {
                gross = gross.add(item.getAmount());
            }
        }
        period.setTotalGross(gross);
        period.setTotalDeduction(deduction);
        period.setTotalNet(gross.subtract(deduction));
        period.setStaffCount((int) items.stream().map(PayrollItem::getStaffId).distinct().count());
        periodRepository.save(period);
    }

    private PeriodDetail buildPeriodDetail(PayrollPeriod period) {
        List<PayrollItem> items = itemRepository.findByPeriodIdOrderByStaffIdAscItemTypeAsc(period.getId());
        Map<Integer, Staff> staffById = staffRepository.findWithUserByPartnerId(period.getPartnerId()).stream()
                .collect(LinkedHashMap::new, (m, s) -> m.put(s.getId(), s), Map::putAll);

        Map<Integer, RowAccumulator> accumulators = new LinkedHashMap<>();
        for (PayrollItem item : items) {
            RowAccumulator acc = accumulators.computeIfAbsent(item.getStaffId(), id -> new RowAccumulator(
                    id, staffById.containsKey(id) ? staffById.get(id).getFullName() : "(đã xoá)",
                    staffById.containsKey(id) ? staffById.get(id).getPosition() : null));
            acc.add(item.getItemType(), item.getAmount());
        }

        List<StaffRow> rows = accumulators.values().stream()
                .map(RowAccumulator::build)
                .sorted(Comparator.comparing(StaffRow::staffName, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        return new PeriodDetail(toPeriodSummary(period), rows);
    }

    private Payslip buildPayslip(PayrollPeriod period, Staff staff) {
        List<PayrollItem> items = itemRepository.findByPeriodIdAndStaffIdOrderByItemTypeAsc(period.getId(), staff.getId());
        List<ItemView> views = items.stream().map(i -> toItemView(i, staff.getFullName())).toList();
        BigDecimal net = items.stream()
                .map(i -> i.getItemType() == PayrollItemType.DEDUCTION ? i.getAmount().abs().negate() : i.getAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Payslip(staff.getFullName(), staff.getPosition(), period.getPeriod(), period.getCurrency(), views, net);
    }

    private String renderPayslipHtml(Payslip slip) {
        StringBuilder rows = new StringBuilder();
        for (ItemView item : slip.items()) {
            rows.append("<tr><td>").append(escape(item.label() != null ? item.label() : item.itemType().name()))
                    .append("</td><td style=\"text-align:right\">").append(item.amount()).append("</td></tr>");
        }
        return "<html><head><meta charset=\"UTF-8\"/></head><body>"
                + "<h2>Phiếu lương " + escape(slip.staffName()) + " — " + slip.period() + "</h2>"
                + "<p>" + escape(slip.position() != null ? slip.position() : "") + "</p>"
                + "<table style=\"width:100%;border-collapse:collapse\">" + rows
                + "<tr><td><b>Thực nhận</b></td><td style=\"text-align:right\"><b>" + slip.net() + " " + slip.currency() + "</b></td></tr>"
                + "</table></body></html>";
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private String resolvePartnerCountry(Integer rootPartnerId) {
        return partnerRepository.findById(rootPartnerId).map(Partner::getCountry).orElse(null);
    }

    private static CompensationView toCompensationView(StaffCompensation c, String staffName) {
        return new CompensationView(c.getId(), c.getStaffId(), staffName, c.getEffectiveFrom(), c.getEffectiveTo(),
                c.getBaseAmount(), c.getCurrency(), c.getNote());
    }

    private static ItemView toItemView(PayrollItem item, String staffName) {
        return new ItemView(item.getId(), item.getStaffId(), staffName, item.getItemType(), item.getLabel(),
                item.getAmount(), item.getNote());
    }

    private static PeriodSummary toPeriodSummary(PayrollPeriod p) {
        return new PeriodSummary(p.getId(), p.getPeriod(), p.getStatus(), p.getCurrency(),
                p.getTotalGross(), p.getTotalDeduction(), p.getTotalNet(), p.getStaffCount());
    }

    private static LocalDate parsePeriod(String period) {
        try {
            return YearMonth.parse(period).atDay(1);
        } catch (DateTimeParseException e) {
            throw new BusinessException("period phải theo định dạng yyyy-MM: " + period);
        }
    }

    private static LocalDate parseDateOrToday(String date) {
        if (date == null || date.isBlank()) return LocalDate.now();
        try {
            return LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new BusinessException("effectiveFrom phải theo định dạng yyyy-MM-dd: " + date);
        }
    }

    /** Gộp các PayrollItem của một staff thành 1 StaffRow — dựng dần vì record không mutable. */
    private static final class RowAccumulator {
        private final Integer staffId;
        private final String staffName;
        private final String position;
        private BigDecimal base = BigDecimal.ZERO;
        private BigDecimal allowance = BigDecimal.ZERO;
        private BigDecimal commission = BigDecimal.ZERO;
        private BigDecimal bonus = BigDecimal.ZERO;
        private BigDecimal deduction = BigDecimal.ZERO;
        private BigDecimal adjustment = BigDecimal.ZERO;

        RowAccumulator(Integer staffId, String staffName, String position) {
            this.staffId = staffId;
            this.staffName = staffName;
            this.position = position;
        }

        void add(PayrollItemType type, BigDecimal amount) {
            switch (type) {
                case BASE -> base = base.add(amount);
                case ALLOWANCE -> allowance = allowance.add(amount);
                case COMMISSION -> commission = commission.add(amount);
                case BONUS -> bonus = bonus.add(amount);
                case DEDUCTION -> deduction = deduction.add(amount.abs());
                case ADJUSTMENT -> adjustment = adjustment.add(amount);
            }
        }

        StaffRow build() {
            BigDecimal net = base.add(allowance).add(commission).add(bonus).add(adjustment).subtract(deduction);
            return new StaffRow(staffId, staffName, position, base, allowance, commission, bonus, deduction, adjustment, net);
        }
    }
}
