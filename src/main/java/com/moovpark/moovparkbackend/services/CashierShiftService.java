package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CashierShift;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.repositories.CashierShiftRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** TC-E-12: open/close a cashier drawer and reconcile counted cash against cash invoices. */
@Service
@RequiredArgsConstructor
public class CashierShiftService {

    private final CashierShiftRepository shifts;
    private final InvoiceRepository invoices;
    private final PartnerRepository partners;

    public record ShiftView(Long id, Integer partnerId, String status, String currencyCode,
                            BigDecimal openingFloat, BigDecimal expectedCash, BigDecimal countedCash,
                            BigDecimal difference, String differenceReason, LocalDateTime openedAt,
                            LocalDateTime closedAt) {}

    @Transactional
    public ShiftView open(Integer partnerId, Integer userId, BigDecimal openingFloat) {
        if (openingFloat == null || openingFloat.signum() < 0) {
            throw new BusinessException("CASHIER_FLOAT_INVALID", "Opening float must be zero or positive.");
        }
        shifts.findFirstByPartnerIdAndOpenedByUserIdAndStatusOrderByOpenedAtDesc(partnerId, userId, "OPEN")
                .ifPresent(s -> { throw new BusinessException("CASHIER_SHIFT_ALREADY_OPEN", "Close the current shift first."); });
        CashierShift shift = new CashierShift();
        shift.setPartnerId(partnerId);
        shift.setOpenedByUserId(userId);
        shift.setOpeningFloat(openingFloat);
        shift.setOpenedAt(LocalDateTime.now());
        shift.setCurrencyCode(partners.findById(partnerId)
                .map(p -> CurrencyResolver.fromCountry(p.getCountry())).orElse("VND"));
        return view(shifts.save(shift), expected(shift));
    }

    @Transactional(readOnly = true)
    public ShiftView current(Integer partnerId, Integer userId) {
        return shifts.findFirstByPartnerIdAndOpenedByUserIdAndStatusOrderByOpenedAtDesc(partnerId, userId, "OPEN")
                .map(s -> view(s, expected(s))).orElse(null);
    }

    @Transactional
    public ShiftView close(Long id, Integer partnerId, Integer userId, BigDecimal countedCash, String reason) {
        CashierShift shift = shifts.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cashier shift not found."));
        if (!shift.getPartnerId().equals(partnerId)) throw new ForbiddenException("Shift is outside your branch.");
        if (!"OPEN".equals(shift.getStatus())) throw new BusinessException("CASHIER_SHIFT_CLOSED", "This shift is already closed.");
        if (countedCash == null || countedCash.signum() < 0) {
            throw new BusinessException("CASHIER_COUNT_INVALID", "Counted cash must be zero or positive.");
        }
        BigDecimal expected = expected(shift);
        BigDecimal difference = countedCash.subtract(expected);
        String trimmed = reason == null ? "" : reason.trim();
        if (difference.signum() != 0 && trimmed.isEmpty()) {
            throw new BusinessException("CASHIER_DIFFERENCE_REASON_REQUIRED",
                    "A reason is required when counted cash differs from expected cash.");
        }
        shift.setClosedByUserId(userId);
        shift.setClosedAt(LocalDateTime.now());
        shift.setExpectedCash(expected);
        shift.setCountedCash(countedCash);
        shift.setDifference(difference);
        shift.setDifferenceReason(trimmed.isEmpty() ? null : trimmed);
        shift.setStatus("CLOSED");
        return view(shifts.save(shift), expected);
    }

    @Transactional(readOnly = true)
    public List<ShiftView> history(Integer partnerId) {
        return shifts.findByPartnerIdOrderByOpenedAtDesc(partnerId).stream()
                .map(s -> view(s, s.getExpectedCash() != null ? s.getExpectedCash() : expected(s)))
                .toList();
    }

    /** Opening float + confirmed CASH invoices collected by this cashier during the shift. */
    private BigDecimal expected(CashierShift shift) {
        LocalDateTime end = shift.getClosedAt() == null ? LocalDateTime.now() : shift.getClosedAt();
        // TC-E-12: by cashier, not by the shift's node: an invoice carries the order's branch, while the cash
        // is in the drawer of whoever took it. A branch in another currency is not added into this total.
        List<Invoice> cash = invoices.findByCashier(shift.getOpenedByUserId(), InvoiceStatus.CONFIRMED,
                InvoicePaymentMethod.CASH, shift.getOpenedAt(), end).stream()
                .filter(i -> shift.getPartnerId().equals(i.getPartnerId()) || i.getCurrencyCode() == null
                        || i.getCurrencyCode().equalsIgnoreCase(shift.getCurrencyCode()))
                .toList();
        return shift.getOpeningFloat().add(cash.stream()
                .map(i -> i.getAmount() == null ? BigDecimal.ZERO : i.getAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private static ShiftView view(CashierShift s, BigDecimal expected) {
        return new ShiftView(s.getId(), s.getPartnerId(), s.getStatus(), s.getCurrencyCode(),
                s.getOpeningFloat(), expected, s.getCountedCash(), s.getDifference(), s.getDifferenceReason(),
                s.getOpenedAt(), s.getClosedAt());
    }
}
