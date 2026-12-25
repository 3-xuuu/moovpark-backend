package com.moovpark.moovparkbackend.services.talentwallet;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentWallet;
import com.moovpark.moovparkbackend.models.enums.TalentWalletEntryType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentPlacementRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletLedgerRepository;
import com.moovpark.moovparkbackend.repositories.TalentWalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Báo cáo phí Talent cho MoovPark (SYSTEM_ADMIN): mỗi trung tâm nạp bao nhiêu, bị trừ bao nhiêu phí buổi dạy trong tháng, số dư còn lại.
 * Đọc thẳng từ sổ ví (append-only) nên khớp từng đồng với trang ví của trung tâm. Tiền tệ không cộng lẫn: tổng tách theo VND / USD.
 */
@Service
@RequiredArgsConstructor
public class TalentFeeReportService {

    private final TalentWalletRepository walletRepository;
    private final TalentWalletLedgerRepository ledgerRepository;
    private final TalentPlacementRepository placementRepository;
    private final PartnerRepository partnerRepository;
    private final TalentWalletPolicy policy;

    /** Một trung tâm. Số tiền theo đơn vị nhỏ nhất của {@code currency}; phí và trả lại phí đều là số dương. */
    public record CenterRow(Integer rootPartnerId, String centerName, String currency, long balance, boolean lowBalance,
                            long topUps, long fees, long feeReversals, long netFees, long sessionsCharged, long tutorsInFeePeriod) {}

    /** Tổng của một loại tiền. */
    public record CurrencyTotal(String currency, int centers, long balance, long topUps, long fees, long feeReversals,
                                long netFees, long sessionsCharged) {}

    public record Report(String month, List<CurrencyTotal> totals, List<CenterRow> centers) {}

    /** @param month {@code yyyy-MM}; null = tháng hiện tại */
    @Transactional(readOnly = true)
    public Report report(String month) {
        YearMonth ym;
        try {
            ym = month == null || month.isBlank() ? YearMonth.now() : YearMonth.parse(month);
        } catch (DateTimeParseException e) {
            throw new BusinessException("The month must look like 2026-10.");
        }

        // [walletId → (loại dòng → [tổng có dấu, số dòng])]
        Map<Integer, Map<TalentWalletEntryType, long[]>> sums = new HashMap<>();
        for (Object[] row : ledgerRepository.sumByWalletAndType(ym.atDay(1).atStartOfDay(), ym.plusMonths(1).atDay(1).atStartOfDay())) {
            sums.computeIfAbsent((Integer) row[0], k -> new HashMap<>())
                    .put((TalentWalletEntryType) row[1], new long[]{((Number) row[2]).longValue(), ((Number) row[3]).longValue()});
        }
        Map<Integer, Long> tutors = new HashMap<>();
        for (Object[] row : placementRepository.countTutorsInFeePeriod(LocalDate.now())) {
            tutors.put((Integer) row[0], ((Number) row[1]).longValue());
        }
        List<TalentWallet> wallets = walletRepository.findAll();
        Map<Integer, String> names = partnerRepository.findAllById(wallets.stream().map(TalentWallet::getRootPartnerId).toList())
                .stream().collect(Collectors.toMap(Partner::getId, p -> p.getName() == null ? "" : p.getName()));

        List<CenterRow> rows = new ArrayList<>();
        for (TalentWallet w : wallets) {
            Map<TalentWalletEntryType, long[]> s = sums.getOrDefault(w.getId(), Map.of());
            long topUps = s.getOrDefault(TalentWalletEntryType.TOPUP, new long[2])[0];
            long fees = -s.getOrDefault(TalentWalletEntryType.FEE, new long[2])[0];
            long reversals = s.getOrDefault(TalentWalletEntryType.FEE_REVERSAL, new long[2])[0];
            long sessions = s.getOrDefault(TalentWalletEntryType.FEE, new long[2])[1];
            rows.add(new CenterRow(w.getRootPartnerId(), names.get(w.getRootPartnerId()), w.getCurrencyCode(), w.getBalance(),
                    w.getBalance() <= policy.lowBalanceThreshold(w.getCurrencyCode()), topUps, fees, reversals, fees - reversals,
                    sessions, tutors.getOrDefault(w.getRootPartnerId(), 0L)));
        }
        rows.sort(Comparator.comparingLong(CenterRow::netFees).reversed().thenComparing(CenterRow::balance, Comparator.reverseOrder()));

        Map<String, List<CenterRow>> byCurrency = rows.stream()
                .collect(Collectors.groupingBy(CenterRow::currency, LinkedHashMap::new, Collectors.toList()));
        List<CurrencyTotal> totals = byCurrency.entrySet().stream().map(e -> {
            List<CenterRow> r = e.getValue();
            Function<java.util.function.ToLongFunction<CenterRow>, Long> sum = f -> r.stream().mapToLong(f).sum();
            return new CurrencyTotal(e.getKey(), r.size(), sum.apply(CenterRow::balance), sum.apply(CenterRow::topUps),
                    sum.apply(CenterRow::fees), sum.apply(CenterRow::feeReversals), sum.apply(CenterRow::netFees),
                    sum.apply(CenterRow::sessionsCharged));
        }).toList();
        return new Report(ym.toString(), totals, rows);
    }
}
