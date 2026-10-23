package com.moovpark.moovparkbackend.utils;

import java.util.Map;
import java.util.Set;

/**
 * CurrencyResolver — single source of truth cho mapping Country → Currency.
 *
 * WHY utility class thay vì enum?
 *   → Country code là ISO 3166-1 alpha-2 (2 ký tự), currency là ISO 4217 (3 ký tự).
 *     Enum phình nhanh khi thêm quốc gia, utility class + Map đơn giản hơn
 *     và dễ mở rộng khi Moovpark expand sang nước mới.
 *
 * WHY default SGD?
 *   → Singapore là market chính ngoài Việt Nam. Nếu partner chưa set country
 *     (legacy data), fallback SGD an toàn hơn USD vì platform không operate ở Mỹ.
 */
public final class CurrencyResolver {

    private CurrencyResolver() {}

    /** Canonicalize transaction evidence without inferring a currency for unknown history. */
    public static String snapshotCode(String sourceCurrency) {
        return sourceCurrency == null ? null : sourceCurrency.toUpperCase(java.util.Locale.ROOT);
    }

    /**
     * Currency NIÊM YẾT cho mọi thị trường ngoài Việt Nam.
     *
     * <p><b>ĐỔI TỪ "SGD" → "USD" ngày 2026-09-03</b> (quyết định kinh doanh: định vị
     * toàn cầu, không neo vào Singapore). Anchor mới: net $99/tháng, $990/năm.</p>
     *
     * <p><b>WHY hằng số thay vì literal rải rác?</b> Trước đây chuỗi {@code "SGD"} bị
     * hardcode ở 7 chỗ trong SubscriptionServiceImpl + EmailServiceImpl. Đổi tiền tệ
     * lần sau mà sót 1 chỗ = invoice ghi 1 currency, email in currency khác. Gom về
     * đây để đổi 1 nơi.</p>
     *
     * <p><b>GOTCHA — tên cột DB KHÔNG đổi.</b> {@code plan_pricing.base_price_sgd_cents},
     * {@code invoice_subscriptions.unit_price_sgd_cents}… vẫn giữ hậu tố {@code _sgd_}
     * nhưng nội dung GIỜ LÀ USD cents. Đổi tên cột đụng 5 file migration đã chạy prod
     * + 4 entity + ~12 chỗ FE, rủi ro cao mà lợi ích chỉ là thẩm mỹ. Đọc hậu tố
     * {@code _sgd_cents} là "đơn vị nhỏ nhất của tiền tệ quốc tế", KHÔNG phải "đô Sing".</p>
     *
     * <p><b>GOTCHA — invoice CŨ vẫn mang currency "SGD".</b> Mọi chỗ format tiền phải
     * đọc {@code invoice.currency} thay vì giả định, và vẫn phải xử lý được "SGD".</p>
     */
    public static final String INTERNATIONAL_CURRENCY = "USD";

    /**
     * Map ISO country code → ISO currency code.
     *
     * 6 nước đầu (VN/SG/MY/TH/ID/PH) là thị trường vận hành gốc — GIỮ NGUYÊN
     * giá trị, nhiều nơi (payroll, royalty, revenue ledger) đã phụ thuộc.
     * Phần mở rộng bên dưới phục vụ center/complex mở ở nước khác cần lương/
     * hoa hồng/ledger tính đúng nội tệ — KHÔNG đụng tới giá subscription SaaS
     * (bảng plan_pricing chỉ có cột base_price_vnd/base_price_sgd_cents, VN
     * dùng VND còn lại toàn bộ dùng SGD cố định — xem PublicSubscriptionController;
     * đây là mô hình giá nhị phân cố ý, KHÔNG map theo currency ở đây).
     *
     * Chỉ thêm currency có 0 hoặc 2 chữ số thập phân (khớp {@link #minorUnitsPerMajor}).
     * Bỏ qua nhóm 3 chữ số thập phân (KWD/BHD/OMR/JOD...) vì hiếm đối tác và
     * cần xử lý riêng — các nước đó rơi về fallback SGD như trước.
     */
    private static final Map<String, String> COUNTRY_TO_CURRENCY = Map.ofEntries(
            Map.entry("VN", "VND"),
            Map.entry("SG", "SGD"),
            Map.entry("MY", "MYR"),
            Map.entry("TH", "THB"),
            Map.entry("ID", "IDR"),
            Map.entry("PH", "PHP"),
            // --- Mở rộng global ---
            Map.entry("US", "USD"),
            Map.entry("GB", "GBP"),
            Map.entry("AU", "AUD"),
            Map.entry("NZ", "NZD"),
            Map.entry("CA", "CAD"),
            Map.entry("CN", "CNY"),
            Map.entry("HK", "HKD"),
            Map.entry("TW", "TWD"),
            Map.entry("JP", "JPY"),
            Map.entry("KR", "KRW"),
            Map.entry("IN", "INR"),
            Map.entry("CH", "CHF"),
            Map.entry("SE", "SEK"),
            Map.entry("NO", "NOK"),
            Map.entry("DK", "DKK"),
            Map.entry("RU", "RUB"),
            Map.entry("BR", "BRL"),
            Map.entry("MX", "MXN"),
            Map.entry("AE", "AED"),
            Map.entry("SA", "SAR"),
            Map.entry("QA", "QAR"),
            Map.entry("ZA", "ZAR"),
            Map.entry("EG", "EGP"),
            Map.entry("NG", "NGN"),
            Map.entry("KE", "KES"),
            Map.entry("PK", "PKR"),
            Map.entry("BD", "BDT"),
            Map.entry("LK", "LKR"),
            Map.entry("NP", "NPR"),
            // --- Châu Âu ngoài Eurozone + Trung Đông (thêm 2026-09-03) ---
            // Thiếu nhóm này thì partner ở đó rơi về fallback SGD, và
            // TimeZoneResolver rơi về Asia/Singapore (lệch 5-7 giờ) → "hôm nay"
            // của business day tính sai. Hai map phải luôn có CÙNG tập nước.
            Map.entry("PL", "PLN"),
            Map.entry("CZ", "CZK"),
            Map.entry("HU", "HUF"),
            Map.entry("RO", "RON"),
            Map.entry("BG", "BGN"),
            Map.entry("TR", "TRY"),
            Map.entry("IL", "ILS"),
            Map.entry("UA", "UAH"),
            // ISK là currency 0 chữ số thập phân — ĐÃ thêm vào minorUnitsPerMajor bên dưới.
            Map.entry("IS", "ISK"),
            // --- Eurozone (20 nước — HR gia nhập 01/01/2023) ---
            Map.entry("HR", "EUR"),
            Map.entry("AT", "EUR"), Map.entry("BE", "EUR"), Map.entry("CY", "EUR"),
            Map.entry("EE", "EUR"), Map.entry("FI", "EUR"), Map.entry("FR", "EUR"),
            Map.entry("DE", "EUR"), Map.entry("GR", "EUR"), Map.entry("IE", "EUR"),
            Map.entry("IT", "EUR"), Map.entry("LV", "EUR"), Map.entry("LT", "EUR"),
            Map.entry("LU", "EUR"), Map.entry("MT", "EUR"), Map.entry("NL", "EUR"),
            Map.entry("PT", "EUR"), Map.entry("SK", "EUR"), Map.entry("SI", "EUR"),
            Map.entry("ES", "EUR"), Map.entry("MC", "EUR"),
            // --- My Latinh noi tieng Tay Ban Nha (them cung dot mo ngon ngu "es") ---
            // Doi tac o day duoc tra luong/hoa hong/ledger bang noi te thay vi roi ve SGD.
            // CLP va PYG la currency 0 chu so thap phan — DA them vao minorUnitsPerMajor.
            // MX (MXN) da nam trong nhom mo rong phia tren — KHONG khai lai:
            // Map.ofEntries nem IllegalArgumentException khi trung khoa, va no nem luc
            // nap lop nen app chet ngay tu khoi dong.
            Map.entry("AR", "ARS"), Map.entry("BO", "BOB"), Map.entry("CL", "CLP"),
            Map.entry("CO", "COP"), Map.entry("CR", "CRC"), Map.entry("DO", "DOP"),
            Map.entry("GT", "GTQ"), Map.entry("HN", "HNL"), Map.entry("NI", "NIO"),
            Map.entry("PA", "PAB"), Map.entry("PE", "PEN"), Map.entry("PY", "PYG"),
            Map.entry("UY", "UYU"),
            // Ecuador, El Salvador va Puerto Rico dung THANG dong USD (khong co noi te rieng).
            Map.entry("EC", "USD"), Map.entry("SV", "USD"), Map.entry("PR", "USD"),
            // --- Chau Phi noi tieng Phap (them cung dot mo ngon ngu "fr") ---
            // XOF (Tay Phi) va XAF (Trung Phi) deu la franc CFA, ISO 4217 quy dinh 0 chu
            // so thap phan — quen khai o minorUnitsPerMajor la moi so tien sai 100 lan.
            Map.entry("BF", "XOF"), Map.entry("BJ", "XOF"), Map.entry("CI", "XOF"),
            Map.entry("ML", "XOF"), Map.entry("NE", "XOF"), Map.entry("SN", "XOF"),
            Map.entry("TG", "XOF"),
            Map.entry("CG", "XAF"), Map.entry("CM", "XAF"), Map.entry("GA", "XAF"),
            Map.entry("TD", "XAF"),
            Map.entry("GN", "GNF"), // franc Guinee — cung nhom 0 chu so thap phan
            Map.entry("MA", "MAD"),
            // MGA (ariary Madagascar) tren thuc te chia 1/5, nhung ISO 4217 khai minor
            // unit = 2 → de roi vao nhanh mac dinh 100, KHONG them vao nhom 0-decimal.
            Map.entry("MG", "MGA")
    );

    /** Tập hợp currency codes hợp lệ — derive từ COUNTRY_TO_CURRENCY values. */
    public static final Set<String> SUPPORTED_CURRENCIES = Set.copyOf(COUNTRY_TO_CURRENCY.values());

    /**
     * Resolve currency từ country code.
     *
     * @param countryCode ISO 3166-1 alpha-2 (e.g. "VN", "SG"). Null-safe.
     * @return ISO 4217 currency code (e.g. "VND", "SGD"). Default "SGD".
     */
    public static String fromCountry(String countryCode) {
        if (countryCode == null || countryCode.isBlank()) return "SGD";
        return COUNTRY_TO_CURRENCY.getOrDefault(countryCode.trim().toUpperCase(), "SGD");
    }

    /**
     * Kiểm tra country code có hợp lệ (nằm trong danh sách supported) hay không.
     */
    public static boolean isSupportedCountry(String countryCode) {
        if (countryCode == null || countryCode.isBlank()) return false;
        return COUNTRY_TO_CURRENCY.containsKey(countryCode.trim().toUpperCase());
    }

    /**
     * Quick check: có phải Việt Nam không?
     * Dùng cho payment gateway routing (VNPay vs Stripe).
     */
    public static boolean isVietnam(String countryCode) {
        return countryCode != null && "VN".equalsIgnoreCase(countryCode.trim());
    }

    /**
     * Currency niêm yết GÓI SaaS (subscription) — CHỈ 2 tầng cố định: VND (VN),
     * USD (mọi nước ngoài còn lại). KHÁC {@link #fromCountry}
     * (currency VẬN HÀNH của trung tâm — 100+ mã, dùng cho học phí/lương/KPI).
     *
     * WHY tách riêng khỏi fromCountry() thay vì dùng thẳng?
     * -> fromCountry() trả >100 currency khác nhau (MXN/THB/PHP/...) — nhưng
     *    plan_pricing có cột giá quốc tế sgd_cents (hiện niêm yết USD). Một Center
     *    ở Mexico phải rơi vào USD (không có cột MXN riêng) chứ không phải
     *    "unsupported". Hàm này chốt đúng 2 giá trị hợp lệ cho ngữ cảnh
     *    subscription, tránh nhầm với danh sách currency vận hành rộng hơn.
     */
    public static String resolveSubscriptionCurrency(String countryCode) {
        if (isVietnam(countryCode)) return "VND";
        return INTERNATIONAL_CURRENCY;
    }

    /**
     * Số đơn vị nhỏ nhất trong 1 đơn vị chính của currency.
     *
     * <p><b>VND/IDR/JPY/KRW = 1</b> (không dùng đơn vị lẻ trong thực tế).
     * <b>Còn lại (SGD/MYR/THB/PHP + toàn bộ currency mở rộng: USD/EUR/GBP/...) = 100.</b></p>
     *
     * <p><b>WHY cần hàm này:</b> hệ thống có 2 quy ước lưu tiền song song —
     * subscription/hoa hồng affiliate lưu ĐƠN VỊ NHỎ NHẤT (plan_pricing dùng cột
     * {@code base_price_sgd_cents}), còn phí nền tảng/học phí/MoovPass lưu ĐƠN VỊ
     * CHÍNH (MoovPass S$3 → phí S$0.15). Cộng thẳng 2 nhóm với nhau sai 100 lần
     * cho SGD. Mọi báo cáo trộn 2 nhóm PHẢI quy đổi qua đây trước.</p>
     *
     * <p>GOTCHA: thêm currency mới vào {@link #COUNTRY_TO_CURRENCY} PHẢI xét hàm
     * này — currency 0-decimal (kiểu JPY/KRW) liệt kê ở nhánh "1", currency
     * 3-decimal (KWD/BHD/OMR) KHÔNG được thêm ở đây (chưa xử lý).</p>
     */
    public static int minorUnitsPerMajor(String currencyCode) {
        if (currencyCode == null) return 1;
        return switch (currencyCode.trim().toUpperCase()) {
            // ISK thêm 2026-09-03 cùng lúc với IS — ISO 4217 quy định 0 chữ số
            // thập phân. Quên dòng này là số tiền của partner Iceland sai 100 lần.
            // XOF/XAF (franc CFA Tay & Trung Phi), GNF (franc Guinee), CLP (peso Chile)
            // va PYG (guarani Paraguay) deu la 0 chu so thap phan theo ISO 4217 — them
            // cung dot mo ngon ngu fr/es. Thieu dong nay thi luong/hoa hong cua doi tac
            // o cac nuoc do sai dung 100 lan, khong loi, khong log.
            case "VND", "IDR", "JPY", "KRW", "ISK", "XOF", "XAF", "GNF", "CLP", "PYG" -> 1;
            default -> 100; // SGD, MYR, THB, PHP + toàn bộ currency mở rộng
        };
    }

    /** Quy đổi số tiền lưu ở đơn vị nhỏ nhất về đơn vị chính (S$12000 cents → 120.00). */
    public static java.math.BigDecimal minorToMajor(long minorAmount, String currencyCode) {
        int factor = minorUnitsPerMajor(currencyCode);
        return factor == 1
                ? java.math.BigDecimal.valueOf(minorAmount)
                : java.math.BigDecimal.valueOf(minorAmount)
                        .divide(java.math.BigDecimal.valueOf(factor), 2, java.math.RoundingMode.HALF_UP);
    }

    /**
     * Quy đổi số tiền lưu ở đơn vị chính về đơn vị nhỏ nhất (S$120 → 12000 cents).
     * Chiều ngược lại minorToMajor — dùng khi 1 số tiền vốn ở đơn vị chính (vd
     * royalty_periods.fee_amount) cần ghi vào cột theo quy ước đơn vị nhỏ nhất
     * (vd affiliate_commissions.commission_amount, cùng quy ước với SaaS invoice).
     */
    public static long majorToMinor(long majorAmount, String currencyCode) {
        return majorAmount * minorUnitsPerMajor(currencyCode);
    }
}
