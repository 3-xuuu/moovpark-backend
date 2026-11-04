package com.moovpark.moovparkbackend.services.crm;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Công thức dùng chung cho báo cáo: tỷ lệ, chênh lệch kỳ trước và gộp tiền theo loại tiền. */
final class CrmReportMath {

    private CrmReportMath() {
    }

    /** Tỷ lệ 0..1; null khi mẫu số bằng 0 (không chia cho 0 để web hiện "—" thay vì 0 gây hiểu nhầm). */
    static Double ratio(long part, long whole) {
        return whole <= 0 ? null : (double) part / (double) whole;
    }

    /** Chênh lệch tuyệt đối và phần trăm so với kỳ trước; phần trăm null khi kỳ trước bằng 0. */
    static com.moovpark.moovparkbackend.dto.response.CrmReportResponses.Delta delta(long current, long previous) {
        long absolute = current - previous;
        Double percent = previous == 0 ? null : (double) absolute / (double) previous;
        return new com.moovpark.moovparkbackend.dto.response.CrmReportResponses.Delta(absolute, percent);
    }

    static com.moovpark.moovparkbackend.dto.response.CrmReportResponses.Rate rate(long part, long whole) {
        return new com.moovpark.moovparkbackend.dto.response.CrmReportResponses.Rate(part, whole, ratio(part, whole));
    }

    /**
     * Cộng tiền theo loại tiền, KHÔNG quy đổi. Thứ tự cố định VND, USD rồi mã khác theo bảng chữ cái để payload ổn định
     * giữa các lần gọi (web cache theo query key).
     */
    static List<com.moovpark.moovparkbackend.dto.response.CrmReportResponses.MoneyTotal> money(Map<String, BigDecimal> byCurrency) {
        Map<String, BigDecimal> sorted = new LinkedHashMap<>();
        for (String currency : List.of("VND", "USD")) {
            if (byCurrency.containsKey(currency)) sorted.put(currency, byCurrency.get(currency));
        }
        byCurrency.entrySet().stream()
                .filter(e -> !"VND".equals(e.getKey()) && !"USD".equals(e.getKey()))
                .sorted(Map.Entry.comparingByKey(Comparator.nullsLast(String::compareTo)))
                .forEach(e -> sorted.put(e.getKey(), e.getValue()));
        List<com.moovpark.moovparkbackend.dto.response.CrmReportResponses.MoneyTotal> out = new ArrayList<>();
        sorted.forEach((currency, amount) -> out.add(new com.moovpark.moovparkbackend.dto.response.CrmReportResponses.MoneyTotal(
                currency, money(amount))));
        return out;
    }

    static BigDecimal money(BigDecimal amount) {
        return (amount == null ? BigDecimal.ZERO : amount).setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal weighted(BigDecimal amount, int probability) {
        return money(amount).multiply(BigDecimal.valueOf(probability))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    /** Cộng dồn tiền vào map theo loại tiền, bỏ qua null. */
    static void addMoney(Map<String, BigDecimal> target, String currency, BigDecimal amount) {
        if (currency == null) return;
        target.merge(currency, amount == null ? BigDecimal.ZERO : amount, BigDecimal::add);
    }
}
