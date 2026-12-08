package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.config.CrmProperties;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.utils.LanguageResolver;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Màn Thị trường: admin khai múi giờ, giờ làm việc, tuần làm việc, ngày nghỉ, hạn SLA, ngôn ngữ thư, người gửi và pháp nhân
 * báo giá cho từng nước, lưu ở bảng {@code crm_markets} thay vì sửa yml và deploy lại.
 *
 * <p>WHY dòng DB thay hẳn mục yml thay vì trộn từng trường: người sửa phải thấy đúng những gì đang chạy. Trộn nửa yml nửa DB
 * làm "xoá một ô" thành "quay về giá trị yml mà không ai thấy trên màn hình".</p>
 *
 * <p>WHY nước mặc định không sửa ở đây: lịch của nó được bean {@code crmBusinessCalendar} giữ ở throttle, xuất file,
 * nút Hiện, nên đổi lúc đang chạy không đến được các nơi đó. Nước mặc định vẫn cấu hình bằng yml.</p>
 */
@Slf4j
@Service
public class CrmMarketSettingsService {

    private static final Pattern HHMM = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s<>@,;\"]+@[^\\s<>@,;\"]+\\.[^\\s<>@,;\"]+$");
    /** Vài trăm ngày nghỉ là quá đủ cho nhiều năm; chặn để một dòng không phình vô hạn. */
    private static final int MAX_HOLIDAYS = 400;

    /** Một thị trường như hiển thị và như lưu. {@code source}: DB (admin khai) hoặc YML (cấu hình máy chủ). */
    public record MarketView(String country, String zone, String workStart, String workEnd, List<String> workdays,
                             List<String> holidays, int slaHours, String locale, String senderName, String senderEmail,
                             String quoteEntityName, String quoteEntityAddress, String quoteEntityTaxId, boolean gdpr,
                             String source, boolean isDefault) {
    }

    /** Dữ liệu admin gửi lên. Mọi trường chữ được cắt khoảng trắng; rỗng nghĩa là không khai. */
    public record MarketRequest(String zone, String workStart, String workEnd, List<String> workdays, List<String> holidays,
                                Integer slaHours, String locale, String senderName, String senderEmail,
                                String quoteEntityName, String quoteEntityAddress, String quoteEntityTaxId, Boolean gdpr) {
    }

    private final JdbcTemplate jdbc;
    private final CrmMarkets markets;
    private final CrmAuditService auditService;
    /** Tên miền được dùng làm địa chỉ gửi: miền của hai địa chỉ gửi mặc định và miền con của chúng. */
    private final List<String> senderDomains;

    public CrmMarketSettingsService(JdbcTemplate jdbc, CrmMarkets markets, CrmAuditService auditService,
                                    @Value("${app.crm.mail.one-to-one-from}") String oneToOneFrom,
                                    @Value("${app.crm.mail.campaign-from}") String campaignFrom) {
        this.jdbc = jdbc;
        this.markets = markets;
        this.auditService = auditService;
        this.senderDomains = List.of(domainOf(oneToOneFrom), domainOf(campaignFrom)).stream()
                .filter(d -> d != null && !d.isBlank()).distinct().toList();
    }

    /** Nạp dòng DB vào {@link CrmMarkets} khi ứng dụng sẵn sàng (sau Flyway). */
    @EventListener(ApplicationReadyEvent.class)
    public void loadOnStartup() {
        reload();
    }

    /** Dấu vết của bảng ở lần nạp gần nhất; node khác đổi bảng thì dấu vết lệch và node này nạp lại. */
    private volatile String lastSignature;

    /**
     * Mỗi node tự nạp lại khi bảng đổi. WHY: {@link #save}/{@link #remove} chỉ đổi bộ nhớ của node nhận yêu cầu; các node còn lại
     * sẽ giữ lịch, SLA, người gửi và cờ GDPR cũ tới khi khởi động lại. So dấu vết (số dòng + updated_at lớn nhất) nên một lượt
     * kiểm chỉ tốn một câu SELECT nhỏ và không đụng vào bộ nhớ khi bảng không đổi.
     */
    @Scheduled(fixedDelayString = "${app.crm.markets.refresh-ms:60000}", initialDelayString = "${app.crm.markets.refresh-ms:60000}")
    public void refreshIfChanged() {
        try {
            if (!signature().equals(lastSignature)) reload();
        } catch (RuntimeException ex) {
            log.warn("CRM markets: kiểm thay đổi lỗi ({}), giữ nguyên bộ nhớ", ex.getClass().getSimpleName());
        }
    }

    private String signature() {
        return jdbc.queryForObject("SELECT count(*) || '|' || coalesce(max(updated_at)::text, '') FROM crm_markets", String.class);
    }

    /**
     * Nạp ngay trong giao dịch (kết quả trả về của save/remove đọc từ bộ nhớ nên cần thấy thay đổi), nhưng nếu giao dịch
     * KHÔNG commit thì nạp lại từ DB để bộ nhớ không giữ giá trị chưa từng được lưu.
     */
    private void reloadWithRollbackGuard() {
        reload();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) reload();
                }
            });
        }
    }

    /** Đọc lại mọi dòng DB và áp vào {@link CrmMarkets}. Dòng hỏng bị bỏ qua và ghi log, không làm hỏng CRM. */
    public void reload() {
        this.lastSignature = signature();
        List<CrmMarkets.Override> rows = jdbc.query("SELECT * FROM crm_markets ORDER BY country", (rs, i) -> {
            String entityName = rs.getString("quote_entity_name");
            String entityAddress = rs.getString("quote_entity_address");
            String entityTax = rs.getString("quote_entity_tax_id");
            CrmProperties.QuoteEntity entity = entityName == null && entityAddress == null && entityTax == null
                    ? null : new CrmProperties.QuoteEntity(entityName, entityAddress, entityTax);
            Boolean gdpr = (Boolean) rs.getObject("gdpr");
            return new CrmMarkets.Override(rs.getString("country").trim(), rs.getString("zone"), rs.getString("workday_start"),
                    rs.getString("workday_end"), parseDays(rs.getString("workdays")), splitList(rs.getString("holidays")),
                    rs.getInt("sla_hours"), rs.getString("locale"), rs.getString("sender_name"), rs.getString("sender_email"),
                    entity, gdpr);
        });
        List<String> skipped = markets.applyOverrides(rows);
        if (!skipped.isEmpty()) {
            log.warn("CRM markets: bỏ qua dòng hỏng của {} (dùng yml/mặc định). Sửa lại ở màn Thị trường.", skipped);
        }
    }

    /** Các thị trường đang chạy (yml + DB), nước mặc định đứng đầu. */
    @Transactional(readOnly = true)
    public List<MarketView> list() {
        Set<String> dbCountries = new TreeSet<>(jdbc.queryForList("SELECT country FROM crm_markets", String.class)
                .stream().map(String::trim).toList());
        List<MarketView> out = new ArrayList<>();
        for (CrmMarkets.Market m : markets.configuredMarkets()) {
            out.add(view(m, dbCountries.contains(m.country()) ? "DB" : "YML"));
        }
        return out;
    }

    /** Một thị trường theo nước; 404 nếu nước chưa có thị trường riêng (đang dùng mặc định). */
    @Transactional(readOnly = true)
    public MarketView get(String country) {
        String cc = requireCountry(country);
        return list().stream().filter(v -> v.country().equals(cc)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Nước " + cc + " chưa có thị trường riêng"));
    }

    /** Tạo hoặc thay hẳn thị trường của một nước. */
    @Transactional
    public MarketView save(String country, MarketRequest request, Integer actorUserId) {
        String cc = requireCountry(country);
        requireNotDefault(cc);
        Valid v = validate(request, cc);

        int updated = jdbc.update("""
                UPDATE crm_markets SET zone = ?, workday_start = ?, workday_end = ?, workdays = ?, holidays = ?, sla_hours = ?,
                       locale = ?, sender_name = ?, sender_email = ?, quote_entity_name = ?, quote_entity_address = ?,
                       quote_entity_tax_id = ?, gdpr = ?, updated_by = ?, updated_at = now()
                WHERE country = ?
                """, v.zone, v.workStart, v.workEnd, v.workdays, v.holidays, v.slaHours, v.locale, v.senderName, v.senderEmail,
                v.entityName, v.entityAddress, v.entityTaxId, v.gdpr, actorUserId, cc);
        if (updated == 0) {
            jdbc.update("""
                    INSERT INTO crm_markets (country, zone, workday_start, workday_end, workdays, holidays, sla_hours, locale,
                           sender_name, sender_email, quote_entity_name, quote_entity_address, quote_entity_tax_id, gdpr, updated_by)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, cc, v.zone, v.workStart, v.workEnd, v.workdays, v.holidays, v.slaHours, v.locale, v.senderName,
                    v.senderEmail, v.entityName, v.entityAddress, v.entityTaxId, v.gdpr, actorUserId);
        }
        auditService.record(CrmAuditService.MARKET_CHANGED, actorUserId, null, null,
                Map.of("country", cc, "op", updated == 0 ? "CREATE" : "UPDATE", "zone", v.zone, "slaHours", v.slaHours));
        reloadWithRollbackGuard();
        return get(cc);
    }

    /** Xoá dòng DB của nước: nước về mục yml (nếu có) hoặc về mặc định. */
    @Transactional
    public void remove(String country, Integer actorUserId) {
        String cc = requireCountry(country);
        requireNotDefault(cc);
        if (jdbc.update("DELETE FROM crm_markets WHERE country = ?", cc) == 0) {
            throw new ResourceNotFoundException("Thị trường " + cc + " không do admin khai ở màn hình (là cấu hình máy chủ hoặc chưa có)");
        }
        auditService.record(CrmAuditService.MARKET_CHANGED, actorUserId, null, null, Map.of("country", cc, "op", "DELETE"));
        reloadWithRollbackGuard();
    }

    // ───────────────────────── kiểm dữ liệu ─────────────────────────

    private record Valid(String zone, String workStart, String workEnd, String workdays, String holidays, int slaHours,
                         String locale, String senderName, String senderEmail, String entityName, String entityAddress,
                         String entityTaxId, boolean gdpr) {
    }

    private Valid validate(MarketRequest r, String cc) {
        String zone = trim(r.zone());
        if (zone == null) throw invalid("CRM_MARKET_ZONE_INVALID", "Thiếu múi giờ");
        try {
            ZoneId.of(zone);
        } catch (RuntimeException bad) {
            throw invalid("CRM_MARKET_ZONE_INVALID", "Múi giờ không hợp lệ: " + zone + " (ví dụ Europe/London)");
        }
        String start = trim(r.workStart());
        String end = trim(r.workEnd());
        if (start == null || end == null || !HHMM.matcher(start).matches() || !HHMM.matcher(end).matches()) {
            throw invalid("CRM_MARKET_HOURS_INVALID", "Giờ làm việc phải dạng HH:mm, ví dụ 08:00");
        }
        if (!LocalTime.parse(start).isBefore(LocalTime.parse(end))) {
            throw invalid("CRM_MARKET_HOURS_INVALID", "Giờ bắt đầu phải trước giờ kết thúc");
        }
        Set<DayOfWeek> days = parseDays(r.workdays() == null ? null : String.join(",", r.workdays()));
        if (days.isEmpty()) throw invalid("CRM_MARKET_WORKDAYS_INVALID", "Cần ít nhất một ngày làm việc trong tuần");

        Set<LocalDate> holidays = new TreeSet<>();
        for (String raw : r.holidays() == null ? List.<String>of() : r.holidays()) {
            String d = trim(raw);
            if (d == null) continue;
            try {
                holidays.add(LocalDate.parse(d));
            } catch (RuntimeException bad) {
                throw invalid("CRM_MARKET_HOLIDAY_INVALID", "Ngày nghỉ không hợp lệ: " + d + " (dạng yyyy-MM-dd)");
            }
        }
        if (holidays.size() > MAX_HOLIDAYS) {
            throw invalid("CRM_MARKET_HOLIDAY_INVALID", "Tối đa " + MAX_HOLIDAYS + " ngày nghỉ");
        }
        int sla = r.slaHours() == null ? 6 : r.slaHours();
        if (sla < 1 || sla > 72) throw invalid("CRM_MARKET_SLA_INVALID", "Hạn phản hồi từ 1 đến 72 giờ làm việc");

        String locale = trim(r.locale());
        if (locale != null) {
            locale = locale.toLowerCase(Locale.ROOT);
            if (!LanguageResolver.isSupportedLang(locale)) {
                throw invalid("CRM_MARKET_LOCALE_INVALID", "Ngôn ngữ chưa hỗ trợ: " + locale);
            }
        }
        String senderEmail = trim(r.senderEmail());
        if (senderEmail != null) {
            if (!EMAIL.matcher(senderEmail).matches()) {
                throw invalid("CRM_MARKET_SENDER_INVALID", "Địa chỉ gửi thư không hợp lệ");
            }
            String domain = senderEmail.substring(senderEmail.indexOf('@') + 1).toLowerCase(Locale.ROOT);
            // WHY giới hạn miền: địa chỉ gửi ở miền chưa xác minh trên nhà cung cấp gửi thư sẽ bị từ chối cả chiến dịch,
            // và một admin gõ nhầm miền không được làm thư của cả nước đi từ địa chỉ giả.
            if (senderDomains.stream().noneMatch(allowed -> domain.equals(allowed) || domain.endsWith("." + allowed))) {
                throw invalid("CRM_MARKET_SENDER_DOMAIN", "Địa chỉ gửi phải thuộc miền đã xác minh: " + String.join(", ", senderDomains));
            }
        }
        boolean gdpr = r.gdpr() != null ? r.gdpr() : CrmMarkets.DEFAULT_GDPR_COUNTRIES.contains(cc);
        return new Valid(zone, start, end, joinDays(days), joinDates(holidays), sla, locale, cut(trim(r.senderName()), 100),
                senderEmail, cut(trim(r.quoteEntityName()), 255), cut(trim(r.quoteEntityAddress()), 500),
                cut(trim(r.quoteEntityTaxId()), 60), gdpr);
    }

    private MarketView view(CrmMarkets.Market m, String source) {
        CrmProperties.QuoteEntity e = m.quoteEntity();
        var cal = m.calendar();
        return new MarketView(m.country(), cal.zone().getId(), cal.workStart().toString(), cal.workEnd().toString(),
                cal.workdays().stream().sorted().map(DayOfWeek::name).map(n -> n.substring(0, 3)).toList(),
                cal.holidays().stream().map(LocalDate::toString).toList(), m.slaHours(), m.locale(), m.senderName(),
                m.senderEmail(), e == null ? null : e.name(), e == null ? null : e.address(), e == null ? null : e.taxId(),
                m.gdpr(), source, m.country().equals(markets.defaultCountry()));
    }

    private String requireCountry(String country) {
        String cc = CrmMarkets.normalize(country);
        if (cc == null) throw invalid("CRM_MARKET_COUNTRY_INVALID", "Mã nước phải là ISO-2, ví dụ GB");
        return cc;
    }

    private void requireNotDefault(String cc) {
        if (cc.equals(markets.defaultCountry())) {
            throw new BusinessException("CRM_MARKET_DEFAULT_LOCKED",
                    "Nước mặc định (" + cc + ") cấu hình bằng yml trên máy chủ, không sửa ở màn hình này");
        }
    }

    private static BusinessException invalid(String code, String message) {
        return new BusinessException(code, message);
    }

    // ───────────────────────── chuyển đổi chuỗi ─────────────────────────

    static Set<DayOfWeek> parseDays(String csv) {
        Set<DayOfWeek> out = EnumSet.noneOf(DayOfWeek.class);
        for (String part : splitList(csv)) {
            String p = part.toUpperCase(Locale.ROOT);
            for (DayOfWeek d : DayOfWeek.values()) {
                if (d.name().startsWith(p) && p.length() >= 3) out.add(d);
            }
        }
        return out;
    }

    private static String joinDays(Set<DayOfWeek> days) {
        return days.stream().sorted().map(DayOfWeek::name).collect(java.util.stream.Collectors.joining(","));
    }

    private static String joinDates(Set<LocalDate> dates) {
        return dates.stream().map(LocalDate::toString).collect(java.util.stream.Collectors.joining(","));
    }

    static List<String> splitList(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        Set<String> out = new LinkedHashSet<>();
        for (String s : csv.split(",")) {
            String t = s.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return List.copyOf(out);
    }

    private static String domainOf(String from) {
        if (from == null) return null;
        int at = from.lastIndexOf('@');
        if (at < 0) return null;
        return from.substring(at + 1).replace(">", "").trim().toLowerCase(Locale.ROOT);
    }

    private static String trim(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
