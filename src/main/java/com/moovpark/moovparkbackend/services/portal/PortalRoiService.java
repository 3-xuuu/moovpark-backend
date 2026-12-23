package com.moovpark.moovparkbackend.services.portal;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import com.moovpark.moovparkbackend.utils.PortalRoiPdfI18n;
import com.moovpark.moovparkbackend.utils.PortalRoiPdfI18n.Key;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.*;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class PortalRoiService {
    private static final MathContext MC = new MathContext(16, RoundingMode.HALF_UP);
    private static final Set<String> OUTLOOKS = Set.of("CONSERVATIVE", "BASE", "UPSIDE");

    private final PortalRoiAssumptionRepository assumptionRepository;
    private final PortalRoiScenarioRepository scenarioRepository;
    private final ObjectMapper objectMapper;
    private final PdfRenderSupport pdf;

    public record CalculateRequest(
            String model, String outlook, String name,
            BigDecimal area, BigDecimal rent, BigDecimal avgTicket, BigDecimal dailyVisitors,
            BigDecimal fnbConversionPct, BigDecimal avgFnbSpend, BigDecimal payroll,
            BigDecimal workingCapital, BigDecimal classesRevenue,
            BigDecimal existingCenters, BigDecimal studentsPerCenter, BigDecimal avgTuition) {}

    public record AssumptionResponse(Long id, String productLine, String model, String country,
                                     String currency, int version, boolean approved,
                                     Map<String, BigDecimal> defaults) {}

    public record CalculationResponse(Long assumptionSetId, String productLine, String model,
                                      String outlook, String currency, int assumptionVersion,
                                      boolean assumptionsApproved, Map<String, BigDecimal> inputs,
                                      Map<String, BigDecimal> metrics, List<BigDecimal> cumulativeCashFlow) {}

    public record ScenarioResponse(Long id, String name, String model, String outlook, String currency,
                                   int assumptionVersion, LocalDateTime createdAt,
                                   Map<String, BigDecimal> metrics) {}

    public List<AssumptionResponse> assumptions(Investment investment) {
        SortedSet<String> models = new TreeSet<>();
        List<PortalRoiAssumptionSet> active = assumptionRepository
                .findByProductLineAndActiveTrueOrderByModelKeyAscVersionDesc(investment.getProductLine());
        active.forEach(a -> models.add(a.getModelKey()));
        // Chọn bộ giả định từ danh sách đã nạp, cùng luật với resolve() (trước: 1–2 câu mỗi model).
        String country = investment.getCountry() == null ? "*" : investment.getCountry().toUpperCase(Locale.ROOT);
        return models.stream()
                .map(model -> latestFor(active, model, country)
                        .or(() -> latestFor(active, model, "*"))
                        .orElseThrow(() -> new NoSuchElementException("No active ROI assumptions for " + model)))
                .map(this::toAssumptionResponse).toList();
    }

    public CalculationResponse calculate(Investment investment, CalculateRequest request) {
        String model = normalizeModel(investment.getProductLine(), request.model());
        String outlook = normalizeOutlook(request.outlook());
        PortalRoiAssumptionSet assumption = resolve(investment, model);
        JsonNode c = readTree(assumption.getConfigJson());
        return "MOOVOS_FRANCHISE".equals(investment.getProductLine())
                ? calculateFranchise(assumption, c, outlook, request)
                : calculateLicensing(assumption, c, outlook, request);
    }

    @Transactional
    public ScenarioResponse save(Investment investment, CalculateRequest request) {
        CalculationResponse result = calculate(investment, request);
        String name = request.name() == null || request.name().isBlank()
                ? result.model() + " · " + result.outlook() : request.name().trim();
        if (name.length() > 150) name = name.substring(0, 150);
        PortalRoiScenario entity = PortalRoiScenario.builder()
                .investmentId(investment.getId()).assumptionSetId(result.assumptionSetId())
                .name(name).outlook(result.outlook())
                .inputJson(writeJson(request)).resultJson(writeJson(result))
                .createdAt(LocalDateTime.now()).build();
        scenarioRepository.save(entity);
        return toScenario(entity, result);
    }

    public List<ScenarioResponse> list(Investment investment) {
        return scenarioRepository.findByInvestmentIdOrderByCreatedAtDesc(investment.getId()).stream()
                .map(s -> toScenario(s, readResult(s.getResultJson()))).toList();
    }

    public byte[] renderPdf(Investment investment, Long scenarioId) {
        return renderPdf(investment, scenarioId, "en");
    }

    public byte[] renderPdf(Investment investment, Long scenarioId, String lang) {
        PortalRoiScenario scenario = scenarioRepository.findByIdAndInvestmentId(scenarioId, investment.getId())
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("ROI scenario not found"));
        CalculationResponse r = readResult(scenario.getResultJson());
        StringBuilder rows = new StringBuilder();
        r.metrics().forEach((key, value) -> rows.append("<tr><td>").append(PdfRenderSupport.esc(label(key, lang)))
                .append("</td><td class='number'>").append(PdfRenderSupport.esc(formatMetric(key, value, r.currency(), lang)))
                .append("</td></tr>"));
        String approval = tr(lang, r.assumptionsApproved() ? Key.APPROVED : Key.DRAFT);
        String html = """
                <html><head><style>
                @page { size:A4; margin:28mm 20mm; } body{font-family:'DejaVu Sans';color:#172033;font-size:11px}
                h1{color:#0b1f3a;font-size:24px;margin-bottom:4px}.muted{color:#64748b}.notice{padding:10px;background:#fff7ed;border:1px solid #fdba74;margin:16px 0}
                table{width:100%%;border-collapse:collapse;margin-top:18px}td{padding:8px;border-bottom:1px solid #e2e8f0}.number{text-align:right;font-weight:bold}
                </style></head><body><h1>%s</h1><div class='muted'>%s · %s · %s · %s</div>
                <div class='notice'>%s. %s</div>
                <table>%s</table><p class='muted'>%s: %s · %s: %s</p></body></html>
                """.formatted(tr(lang, Key.TITLE), PdfRenderSupport.esc(scenario.getName()), r.model(), outlook(lang, r.outlook()),
                tr(lang, Key.ASSUMPTION_VERSION).formatted(r.assumptionVersion()), approval, tr(lang, Key.DISCLAIMER), rows,
                tr(lang, Key.INVESTOR), PdfRenderSupport.esc(investment.getFullName()), tr(lang, Key.GENERATED), LocalDateTime.now());
        return pdf.toPdf(html, "portal ROI scenario", scenarioId.intValue());
    }

    private CalculationResponse calculateLicensing(PortalRoiAssumptionSet a, JsonNode c, String outlook, CalculateRequest q) {
        Map<String, BigDecimal> in = new LinkedHashMap<>();
        BigDecimal area = input(in, "area", q.area(), c, "defaultArea");
        BigDecimal rent = input(in, "rent", q.rent(), c, "defaultRent");
        BigDecimal avgTicket = input(in, "avgTicket", q.avgTicket(), c, "defaultAvgTicket");
        BigDecimal visitors = input(in, "dailyVisitors", q.dailyVisitors(), c, "defaultDailyVisitors");
        BigDecimal conversion = input(in, "fnbConversionPct", q.fnbConversionPct(), c, "defaultFnbConversionPct").divide(bd(100), MC);
        BigDecimal avgFnb = input(in, "avgFnbSpend", q.avgFnbSpend(), c, "defaultAvgFnbSpend");
        BigDecimal payroll = input(in, "payroll", q.payroll(), c, "defaultPayroll");
        BigDecimal workingCapital = input(in, "workingCapital", q.workingCapital(), c, "defaultWorkingCapital");
        BigDecimal classesRevenue = input(in, "classesRevenue", q.classesRevenue(), c, "defaultClassesRevenue");

        Factors f = factors(outlook);
        BigDecimal licensingFee = cfg(c, "licensingFee").multiply(cfg(c, "exchangeRate"), MC);
        BigDecimal setupFee = cfg(c, "setupFee").multiply(cfg(c, "exchangeRate"), MC);
        BigDecimal deposit = area.multiply(rent, MC).multiply(cfg(c, "depositMonths"), MC);
        BigDecimal fitout = area.multiply(cfg(c, "fitoutPerSqm"), MC);
        BigDecimal totalCapex = sum(licensingFee, setupFee, deposit, fitout, workingCapital).multiply(f.capex(), MC);

        BigDecimal passRevenue = visitors.multiply(avgTicket, MC).multiply(bd(30), MC).multiply(f.revenue(), MC);
        BigDecimal fnbRevenue = visitors.multiply(conversion, MC).multiply(avgFnb, MC).multiply(bd(30), MC).multiply(f.revenue(), MC);
        BigDecimal classRev = classesRevenue.multiply(f.revenue(), MC);
        BigDecimal totalRevenue = sum(passRevenue, fnbRevenue, classRev);
        BigDecimal fixedOpex = sum(area.multiply(rent, MC), area.multiply(cfg(c, "utilitiesPerSqm"), MC), payroll,
                cfg(c, "saasFeeAnnual").divide(bd(12), MC)).multiply(f.opex(), MC);
        BigDecimal variableOpex = sum(passRevenue.add(classRev).multiply(cfg(c, "royaltyRate"), MC),
                totalRevenue.multiply(cfg(c, "marketingRate"), MC), fnbRevenue.multiply(cfg(c, "cogsFnbRate"), MC));
        BigDecimal totalOpex = fixedOpex.add(variableOpex, MC);
        return result(a, outlook, in, totalCapex, totalRevenue, totalOpex);
    }

    private CalculationResponse calculateFranchise(PortalRoiAssumptionSet a, JsonNode c, String outlook, CalculateRequest q) {
        Map<String, BigDecimal> in = new LinkedHashMap<>();
        BigDecimal centers = input(in, "existingCenters", q.existingCenters(), c, "defaultExistingCenters");
        BigDecimal students = input(in, "studentsPerCenter", q.studentsPerCenter(), c, "defaultStudentsPerCenter");
        BigDecimal tuition = input(in, "avgTuition", q.avgTuition(), c, "defaultAvgTuition");
        Factors f = factors(outlook);
        BigDecimal totalStudents = centers.multiply(students, MC);
        BigDecimal annualSaved = centers.multiply(cfg(c, "staffReducedPerCenter"), MC)
                .multiply(cfg(c, "avgStaffSalary"), MC).multiply(bd(12), MC).multiply(f.revenue(), MC);
        BigDecimal affiliate = totalStudents.multiply(cfg(c, "affiliateReferralRate"), MC)
                .multiply(tuition, MC).multiply(bd(12), MC).multiply(f.revenue(), MC);
        BigDecimal annualFee = centers.multiply(cfg(c, "platformBaseFeePerCenter")
                .add(cfg(c, "platformFeePerStudent").multiply(students, MC), MC), MC)
                .multiply(bd(12), MC).multiply(f.opex(), MC);
        BigDecimal capex = centers.multiply(cfg(c, "licensingFeePerCenter"), MC).multiply(f.capex(), MC);
        Map<String, BigDecimal> metrics = new LinkedHashMap<>();
        BigDecimal annualBenefit = annualSaved.add(affiliate, MC).subtract(annualFee, MC);
        BigDecimal monthly = annualBenefit.divide(bd(12), MC);
        metrics.put("staffCostSavedAnnual", annualSaved); metrics.put("affiliateRevenueAnnual", affiliate);
        metrics.put("platformFeeAnnual", annualFee); metrics.put("netAnnualBenefit", annualBenefit);
        metrics.put("oneTimeLicensingFee", capex); metrics.put("netProfit", monthly);
        metrics.put("breakevenMonths", monthly.signum() > 0 ? capex.divide(monthly, 0, RoundingMode.CEILING) : bd(-1));
        return baseResult(a, outlook, in, metrics, cashFlow(capex, monthly));
    }

    private CalculationResponse result(PortalRoiAssumptionSet a, String outlook, Map<String, BigDecimal> in,
                                       BigDecimal capex, BigDecimal revenue, BigDecimal opex) {
        BigDecimal profit = revenue.subtract(opex, MC);
        Map<String, BigDecimal> metrics = new LinkedHashMap<>();
        metrics.put("totalCapex", capex); metrics.put("monthlyRevenue", revenue); metrics.put("monthlyOpex", opex);
        metrics.put("netProfit", profit);
        metrics.put("profitMarginPct", revenue.signum() > 0 ? profit.divide(revenue, MC).multiply(bd(100), MC) : BigDecimal.ZERO);
        metrics.put("breakevenMonths", profit.signum() > 0 ? capex.divide(profit, 0, RoundingMode.CEILING) : bd(-1));
        return baseResult(a, outlook, in, metrics, cashFlow(capex, profit));
    }

    private CalculationResponse baseResult(PortalRoiAssumptionSet a, String outlook, Map<String, BigDecimal> in,
                                             Map<String, BigDecimal> metrics, List<BigDecimal> flow) {
        return new CalculationResponse(a.getId(), a.getProductLine(), a.getModelKey(), outlook, a.getCurrency(),
                a.getVersion(), a.getApprovedAt() != null, in, metrics, flow);
    }

    private List<BigDecimal> cashFlow(BigDecimal capex, BigDecimal monthly) {
        List<BigDecimal> result = new ArrayList<>(); BigDecimal cumulative = capex.negate(); result.add(cumulative);
        for (int i = 1; i <= 60; i++) { cumulative = cumulative.add(monthly, MC); result.add(cumulative); }
        return result;
    }

    /** Version cao nhất của (model, country) trong danh sách đã sắp version giảm dần theo từng model. */
    private static Optional<PortalRoiAssumptionSet> latestFor(List<PortalRoiAssumptionSet> active,
                                                                          String model, String country) {
        return active.stream()
                .filter(a -> model.equals(a.getModelKey()) && country.equals(a.getCountry()))
                .findFirst();
    }

    private PortalRoiAssumptionSet resolve(Investment i, String model) {
        String country = i.getCountry() == null ? "*" : i.getCountry().toUpperCase(Locale.ROOT);
        return assumptionRepository.findFirstByProductLineAndModelKeyAndCountryAndActiveTrueOrderByVersionDesc(i.getProductLine(), model, country)
                .or(() -> assumptionRepository.findFirstByProductLineAndModelKeyAndCountryAndActiveTrueOrderByVersionDesc(i.getProductLine(), model, "*"))
                .orElseThrow(() -> new NoSuchElementException("No active ROI assumptions for " + model));
    }

    private AssumptionResponse toAssumptionResponse(PortalRoiAssumptionSet a) {
        JsonNode c = readTree(a.getConfigJson()); Map<String, BigDecimal> defaults = new LinkedHashMap<>();
        c.fields().forEachRemaining(e -> { if (e.getKey().startsWith("default") && e.getValue().isNumber()) defaults.put(e.getKey(), e.getValue().decimalValue()); });
        return new AssumptionResponse(a.getId(), a.getProductLine(), a.getModelKey(), a.getCountry(), a.getCurrency(),
                a.getVersion(), a.getApprovedAt() != null, defaults);
    }

    private ScenarioResponse toScenario(PortalRoiScenario s, CalculationResponse r) {
        return new ScenarioResponse(s.getId(), s.getName(), r.model(), s.getOutlook(), r.currency(),
                r.assumptionVersion(), s.getCreatedAt(), r.metrics());
    }

    private CalculationResponse readResult(String json) { try { return objectMapper.readValue(json, CalculationResponse.class); } catch (Exception e) { throw new IllegalStateException(e); } }
    private JsonNode readTree(String json) { try { return objectMapper.readTree(json); } catch (Exception e) { throw new IllegalStateException(e); } }
    private String writeJson(Object value) { try { return objectMapper.writeValueAsString(value); } catch (JsonProcessingException e) { throw new IllegalStateException(e); } }
    private String normalizeModel(String productLine, String model) { return "MOOVOS_FRANCHISE".equals(productLine) ? "SOFTWARE" : (model == null ? "STANDARD" : model.trim().toUpperCase(Locale.ROOT)); }
    private String normalizeOutlook(String value) { String v = value == null ? "BASE" : value.trim().toUpperCase(Locale.ROOT); if (!OUTLOOKS.contains(v)) throw new IllegalArgumentException("Invalid ROI outlook"); return v; }
    private BigDecimal input(Map<String, BigDecimal> inputs, String key, BigDecimal supplied, JsonNode c, String defaultKey) { BigDecimal v = supplied == null ? cfg(c, defaultKey) : supplied; if (v.signum() < 0) throw new IllegalArgumentException(key + " must not be negative"); inputs.put(key, v); return v; }
    private BigDecimal cfg(JsonNode c, String key) { JsonNode n = c.get(key); if (n == null || !n.isNumber()) throw new IllegalStateException("Missing ROI assumption: " + key); return n.decimalValue(); }
    private BigDecimal sum(BigDecimal... values) { return Arrays.stream(values).reduce(BigDecimal.ZERO, (x, y) -> x.add(y, MC)); }
    private BigDecimal bd(long n) { return BigDecimal.valueOf(n); }
    private Factors factors(String outlook) { return switch (outlook) { case "CONSERVATIVE" -> new Factors(new BigDecimal("0.85"), new BigDecimal("1.10"), new BigDecimal("1.05")); case "UPSIDE" -> new Factors(new BigDecimal("1.15"), new BigDecimal("0.95"), new BigDecimal("0.95")); default -> new Factors(BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE); }; }
    private String label(String key, String lang) {
        Key translationKey = switch (key) {
            case "totalCapex" -> Key.TOTAL_CAPEX;
            case "monthlyRevenue" -> Key.MONTHLY_REVENUE;
            case "monthlyOpex" -> Key.MONTHLY_OPEX;
            case "netProfit" -> Key.NET_PROFIT;
            case "profitMarginPct" -> Key.PROFIT_MARGIN;
            case "breakevenMonths" -> Key.BREAKEVEN_MONTHS;
            case "staffCostSavedAnnual" -> Key.STAFF_COST_SAVED_ANNUAL;
            case "affiliateRevenueAnnual" -> Key.AFFILIATE_REVENUE_ANNUAL;
            case "platformFeeAnnual" -> Key.PLATFORM_FEE_ANNUAL;
            case "netAnnualBenefit" -> Key.NET_ANNUAL_BENEFIT;
            case "oneTimeLicensingFee" -> Key.ONE_TIME_LICENSING_FEE;
            default -> null;
        };
        return translationKey == null ? key.replaceAll("([a-z])([A-Z])", "$1 $2").replace("Pct", "%") : tr(lang, translationKey);
    }
    private String formatMetric(String key, BigDecimal value, String currency, String lang) {
        if ("profitMarginPct".equals(key)) return "%,.2f%%".formatted(value);
        if ("breakevenMonths".equals(key)) return value.signum() < 0
                ? tr(lang, Key.OVER_60_MONTHS) : "%s %s".formatted(value.toBigInteger(), tr(lang, Key.MONTHS));
        return money(value, currency);
    }
    private String outlook(String lang, String value) {
        return tr(lang, switch (value) { case "CONSERVATIVE" -> Key.CONSERVATIVE; case "UPSIDE" -> Key.UPSIDE; default -> Key.BASE; });
    }
    private String tr(String lang, Key key) { return PortalRoiPdfI18n.t(lang, key); }
    private String money(BigDecimal value, String currency) { return "%s %,.2f".formatted(currency, value); }
    private record Factors(BigDecimal revenue, BigDecimal capex, BigDecimal opex) {}
}
