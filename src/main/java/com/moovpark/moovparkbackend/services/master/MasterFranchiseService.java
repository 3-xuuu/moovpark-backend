package com.moovpark.moovparkbackend.services.master;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.MasterEarning;
import com.moovpark.moovparkbackend.models.MasterFranchise;
import com.moovpark.moovparkbackend.models.MasterLocation;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RoyaltyPeriod;
import com.moovpark.moovparkbackend.models.enums.RoyaltyPeriodStatus;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.MasterEarningRepository;
import com.moovpark.moovparkbackend.repositories.MasterFranchiseRepository;
import com.moovpark.moovparkbackend.repositories.MasterLocationRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RoyaltyPeriodRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;

/** Quy tắc Master Franchise: độc quyền theo tỉnh, 20% royalty từ điểm 1, 50% phí cấp phép từ điểm 3. */
@Service
@RequiredArgsConstructor
public class MasterFranchiseService {

    public static final BigDecimal ROYALTY_SHARE = new BigDecimal("20");
    public static final BigDecimal LICENSE_FEE_SHARE = new BigDecimal("50");
    /** Hai điểm đầu của mỗi tỉnh được miễn phí cấp phép nên Master không có phần chia. */
    public static final int FREE_LOCATIONS = 2;
    public static final int RENEW_WINDOW_DAYS = 60;
    /** Ký gia hạn kịp nhưng bấm muộn vẫn được; quá mốc này phải ký thoả thuận mới. */
    public static final int RENEW_GRACE_DAYS = 30;

    private record Share(MasterFranchise master, MasterLocation location) {}

    private final MasterFranchiseRepository masters;
    private final MasterLocationRepository locations;
    private final MasterEarningRepository earnings;
    private final PartnerRepository partners;
    private final InvestmentRepository investments;
    private final RoyaltyPeriodRepository royaltyPeriods;

    public record Location(Long id, Integer partnerId, String name, int number, LocalDate openedOn,
                           Long licenseFeeAmount, String licenseFeeCurrency, LocalDate licenseFeeCollectedOn) {}

    public record Earning(Long id, String type, String locationName, String period, Long baseAmount,
                          BigDecimal percent, Long amount, String currency, String status, LocalDate paidOn) {}

    public record View(Long id, Integer investmentId, String name, String country, String province,
                       LocalDate termStart, LocalDate termEnd, String status, int openedThisTerm,
                       List<Location> locations, List<Earning> earnings) {}

    @Transactional
    public View create(Integer investmentId, String name, String country, String province, LocalDate termStart) {
        String area = province.trim();
        String key = provinceKey(area);
        String iso = country.trim().toUpperCase(Locale.ROOT);
        if (investmentId != null && !investments.existsById(investmentId)) {
            throw new ResourceNotFoundException("Investment not found: " + investmentId);
        }
        endLapsed(masters.findAllByCountryAndProvinceKey(iso, key));
        if (investmentId != null) {
            endLapsed(masters.findAllByInvestmentId(investmentId));
            if (masters.existsByInvestmentIdAndStatus(investmentId, MasterFranchise.ACTIVE)) {
                throw new BusinessException("MASTER_ACCOUNT_TAKEN", "This Portal account is already a Master Franchise.");
            }
        }
        if (masters.existsByCountryAndProvinceKeyAndStatus(iso, key, MasterFranchise.ACTIVE)) {
            throw new BusinessException("MASTER_AREA_TAKEN", "This province already has an active Master Franchise.");
        }
        MasterFranchise master = masters.save(MasterFranchise.builder()
                .investmentId(investmentId).name(name.trim()).country(iso).province(area).provinceKey(key)
                .termStart(termStart).termEnd(termStart.plusYears(1).minusDays(1)).build());
        return view(master);
    }

    /**
     * Gia hạn thêm một năm, chỉ quanh ngày hết hạn. Ngày bắt đầu giữ nguyên để royalty tháng cũ vẫn thuộc
     * thoả thuận.
     */
    @Transactional
    public View renew(Long id) {
        MasterFranchise master = active(id);
        if (today().isBefore(master.getTermEnd().minusDays(RENEW_WINDOW_DAYS))) {
            throw new BusinessException("MASTER_RENEW_TOO_EARLY",
                    "Renewal opens " + RENEW_WINDOW_DAYS + " days before the term ends.");
        }
        if (lapsed(master)) {
            throw new BusinessException("MASTER_LAPSED",
                    "This agreement expired more than " + RENEW_GRACE_DAYS + " days ago. Create a new one.");
        }
        master.setTermEnd(master.getTermEnd().plusDays(1).plusYears(1).minusDays(1));
        return view(masters.save(master));
    }

    /** Kết thúc sớm: thời hạn dừng ở hôm nay, royalty của các tháng trước đó vẫn được chia khi thu được. */
    @Transactional
    public View end(Long id) {
        MasterFranchise master = active(id);
        master.setStatus(MasterFranchise.ENDED);
        if (today().isBefore(master.getTermStart())) {
            // Huỷ trước khi bắt đầu: thời hạn rỗng, không chia gì.
            master.setTermEnd(master.getTermStart().minusDays(1));
        } else if (today().isBefore(master.getTermEnd())) {
            master.setTermEnd(today());
        }
        return view(masters.save(master));
    }

    /**
     * Gắn một điểm vào Master. Điểm đã từng thuộc Master khác của cùng tỉnh giữ số thứ tự, ngày khai trương và
     * phí đã thu; kỳ royalty đã thu trước khi gắn được chia bù.
     *
     * @param provinceNumber thứ tự của điểm trong tỉnh; bỏ trống thì lấy số tiếp theo.
     */
    @Transactional
    public View addLocation(Long id, Integer partnerId, LocalDate openedOn, Integer provinceNumber) {
        MasterFranchise master = active(id);
        if (!partners.existsById(partnerId)) throw new ResourceNotFoundException("Partner not found: " + partnerId);
        MasterLocation previous = null;
        for (MasterLocation row : locations.findAllByPartnerId(partnerId)) {
            MasterFranchise owner = masters.findById(row.getMasterId()).orElseThrow();
            if (row.getMasterId().equals(id) || MasterFranchise.ACTIVE.equals(owner.getStatus())) {
                throw new BusinessException("MASTER_LOCATION_TAKEN", "This location already belongs to a Master Franchise.");
            }
            if (sameArea(owner, master) && (previous == null || row.getId() > previous.getId())) previous = row;
        }
        MasterLocation.MasterLocationBuilder row = MasterLocation.builder().masterId(id).partnerId(partnerId);
        if (previous != null) {
            row.provinceNumber(previous.getProvinceNumber()).openedOn(previous.getOpenedOn())
                    .licenseFeeAmount(previous.getLicenseFeeAmount())
                    .licenseFeeCurrency(previous.getLicenseFeeCurrency())
                    .licenseFeeCollectedOn(previous.getLicenseFeeCollectedOn());
        } else {
            row.provinceNumber(freeNumber(master, provinceNumber)).openedOn(openedOn);
        }
        locations.save(row.build());
        royaltyPeriods.findAllByPartnerIdOrderByPeriodDesc(partnerId).stream()
                .filter(p -> p.getStatus() == RoyaltyPeriodStatus.COLLECTED)
                .forEach(this::accrueRoyalty);
        return view(master);
    }

    /** Gỡ một điểm gắn nhầm (kể cả phí ghi nhầm). Đã chi trả khoản nào thì không gỡ được nữa. */
    @Transactional
    public View removeLocation(Long locationId) {
        MasterLocation location = location(locationId);
        List<MasterEarning> rows = earnings.findAllByLocationId(locationId);
        if (rows.stream().anyMatch(e -> MasterEarning.PAID.equals(e.getStatus()))) {
            throw new BusinessException("MASTER_LOCATION_PAID", "A share of this location is already paid out.");
        }
        earnings.deleteAll(rows);
        earnings.flush();
        locations.delete(location);
        locations.flush();
        return view(masters.findById(location.getMasterId()).orElseThrow());
    }

    /**
     * Ghi nhận phí cấp phép đã thực thu của một điểm; từ điểm thứ 3, sinh 50% cho Master đang có hiệu lực vào ngày
     * thu, kể cả khi ghi nhận sau khi thoả thuận đã kết thúc.
     */
    @Transactional
    public View recordLicenseFee(Long locationId, long amount, String currency, LocalDate collectedOn) {
        MasterLocation location = location(locationId);
        MasterFranchise owner = masters.findById(location.getMasterId()).orElseThrow();
        List<MasterLocation> history = locations.findAllByPartnerId(location.getPartnerId());
        if (location.getLicenseFeeCollectedOn() != null
                || history.stream().anyMatch(l -> l.getLicenseFeeCollectedOn() != null)) {
            throw new BusinessException("MASTER_FEE_RECORDED", "The license fee of this location is already recorded.");
        }
        String code = currency.trim().toUpperCase(Locale.ROOT);
        for (MasterLocation row : history) {
            row.setLicenseFeeAmount(amount);
            row.setLicenseFeeCurrency(code);
            row.setLicenseFeeCollectedOn(collectedOn);
            locations.save(row);
        }
        Share to = agreementFor(history, collectedOn, collectedOn, false);
        if (to != null && to.location().getProvinceNumber() > FREE_LOCATIONS && amount > 0
                && !earnings.existsByLocationIdAndType(to.location().getId(), MasterEarning.LICENSE_FEE)) {
            earnings.save(MasterEarning.builder().masterId(to.master().getId()).locationId(to.location().getId())
                    .type(MasterEarning.LICENSE_FEE).baseAmount(amount).percent(LICENSE_FEE_SHARE)
                    .amount(share(amount, LICENSE_FEE_SHARE)).currency(code).build());
        }
        return view(owner);
    }

    /**
     * Gọi trong cùng transaction với việc thu royalty: thu được tiền mới phát sinh phần chia. Tháng doanh thu phải
     * nằm trong thời hạn của Master và điểm đã khai trương, dù tiền thu về sau đó.
     */
    @Transactional
    public void accrueRoyalty(RoyaltyPeriod period) {
        long fee = period.getFeeAmount() == null ? 0 : period.getFeeAmount();
        MasterEarning existing = earnings.findByRoyaltyPeriodId(period.getId()).orElse(null);
        if (existing != null) {
            // Kỳ được mở lại rồi thu lại: khoản chưa trả đi theo số mới.
            if (!MasterEarning.PENDING.equals(existing.getStatus())) return;
            if (fee <= 0) {
                earnings.delete(existing);
                return;
            }
            existing.setBaseAmount(fee);
            existing.setAmount(share(fee, ROYALTY_SHARE));
            existing.setCurrency(period.getCurrency());
            earnings.save(existing);
            return;
        }
        if (fee <= 0) return;
        List<MasterLocation> history = locations.findAllByPartnerId(period.getPartnerId());
        if (history.isEmpty()) return;
        YearMonth month = YearMonth.parse(period.getPeriod());
        Share to = agreementFor(history, month.atDay(1), month.atEndOfMonth(), true);
        if (to == null) return;
        earnings.save(MasterEarning.builder().masterId(to.master().getId()).locationId(to.location().getId())
                .type(MasterEarning.ROYALTY).royaltyPeriodId(period.getId()).period(period.getPeriod())
                .baseAmount(fee).percent(ROYALTY_SHARE)
                .amount(share(fee, ROYALTY_SHARE)).currency(period.getCurrency()).build());
    }

    @Transactional
    public View markPaid(Long earningId, LocalDate paidOn) {
        MasterEarning earning = earnings.findById(earningId)
                .orElseThrow(() -> new ResourceNotFoundException("Earning not found: " + earningId));
        if (MasterEarning.PAID.equals(earning.getStatus())) {
            throw new BusinessException("MASTER_EARNING_PAID", "This amount is already paid.");
        }
        earning.setStatus(MasterEarning.PAID);
        earning.setPaidOn(paidOn);
        earnings.save(earning);
        return view(masters.findById(earning.getMasterId()).orElseThrow());
    }

    @Transactional(readOnly = true)
    public List<View> list() {
        return masters.findAllByOrderByCreatedAtDesc().stream().map(this::view).toList();
    }

    /** Khu vực của thoả thuận hiện tại, kèm khoản được chia của mọi thoả thuận đã ký bằng tài khoản này. */
    @Transactional(readOnly = true)
    public View forInvestor(Integer investmentId) {
        List<MasterFranchise> all = masters.findAllByInvestmentId(investmentId);
        return all.stream()
                .max(Comparator.<MasterFranchise, Boolean>comparing(m -> MasterFranchise.ACTIVE.equals(m.getStatus()))
                        .thenComparing(MasterFranchise::getId))
                .map(current -> view(current, all))
                .orElse(null);
    }

    private View view(MasterFranchise m) {
        return view(m, List.of(m));
    }

    private View view(MasterFranchise m, List<MasterFranchise> agreements) {
        List<MasterLocation> rows = locations.findAllByMasterIdOrderByProvinceNumberAsc(m.getId());
        Map<Long, String> names = new HashMap<>();
        List<Location> items = new ArrayList<>();
        for (MasterLocation l : rows) {
            String name = partnerName(l.getPartnerId());
            names.put(l.getId(), name);
            items.add(new Location(l.getId(), l.getPartnerId(), name, l.getProvinceNumber(), l.getOpenedOn(),
                    l.getLicenseFeeAmount(), l.getLicenseFeeCurrency(), l.getLicenseFeeCollectedOn()));
        }
        // Kỳ một năm đang chạy (gia hạn sớm không đẩy kỳ sang năm sau).
        LocalDate from = m.getTermStart();
        while (!from.plusYears(1).isAfter(today()) && !from.plusYears(1).isAfter(m.getTermEnd())) from = from.plusYears(1);
        LocalDate since = from;
        int openedThisTerm = (int) rows.stream()
                .filter(l -> !l.getOpenedOn().isBefore(since) && l.getOpenedOn().isBefore(since.plusYears(1)))
                .count();
        List<Earning> money = agreements.stream()
                .flatMap(a -> earnings.findAllByMasterIdOrderByCreatedAtDesc(a.getId()).stream())
                .sorted(Comparator.comparing(MasterEarning::getId, Comparator.nullsFirst(Comparator.reverseOrder())))
                .map(e -> new Earning(e.getId(), e.getType(),
                        names.computeIfAbsent(e.getLocationId(), key -> locations.findById(key)
                                .map(l -> partnerName(l.getPartnerId())).orElse("")),
                        e.getPeriod(), e.getBaseAmount(), e.getPercent(), e.getAmount(), e.getCurrency(),
                        e.getStatus(), e.getPaidOn()))
                .toList();
        return new View(m.getId(), m.getInvestmentId(), m.getName(), m.getCountry(), m.getProvince(),
                m.getTermStart(), m.getTermEnd(), m.getStatus(), openedThisTerm, items, money);
    }

    private String partnerName(Integer partnerId) {
        return partners.findById(partnerId).map(Partner::getName).orElse("#" + partnerId);
    }

    private MasterLocation location(Long locationId) {
        return locations.findById(locationId)
                .orElseThrow(() -> new ResourceNotFoundException("Location not found: " + locationId));
    }

    /** Thoả thuận phủ khoảng ngày đã cho; tháng bàn giao thuộc về thoả thuận cũ hơn. */
    private Share agreementFor(List<MasterLocation> history, LocalDate from, LocalDate to, boolean mustBeOpen) {
        Share match = null;
        for (MasterLocation l : history) {
            MasterFranchise m = masters.findById(l.getMasterId()).orElse(null);
            if (m == null || m.getTermEnd().isBefore(m.getTermStart()) || m.getTermStart().isAfter(to)
                    || m.getTermEnd().isBefore(from) || (mustBeOpen && l.getOpenedOn().isAfter(to))) continue;
            if (match == null || m.getTermStart().isBefore(match.master().getTermStart())) match = new Share(m, l);
        }
        return match;
    }

    private int freeNumber(MasterFranchise master, Integer requested) {
        List<MasterLocation> province = locations.findAllByMasterIdIn(
                masters.findAllByCountryAndProvinceKey(master.getCountry(), master.getProvinceKey())
                        .stream().map(MasterFranchise::getId).toList());
        if (requested == null) return province.stream().mapToInt(MasterLocation::getProvinceNumber).max().orElse(0) + 1;
        if (province.stream().anyMatch(l -> l.getProvinceNumber().equals(requested))) {
            throw new BusinessException("MASTER_LOCATION_NUMBER", "Another location of this province has that number.");
        }
        return requested;
    }

    private void endLapsed(List<MasterFranchise> agreements) {
        for (MasterFranchise m : agreements) {
            if (MasterFranchise.ACTIVE.equals(m.getStatus()) && lapsed(m)) {
                m.setStatus(MasterFranchise.ENDED);
                // Ghi ngay để chỉ mục "một thoả thuận đang chạy" không chặn bản ghi mới.
                masters.saveAndFlush(m);
            }
        }
    }

    private static boolean lapsed(MasterFranchise m) {
        return today().isAfter(m.getTermEnd().plusDays(RENEW_GRACE_DAYS));
    }

    private static boolean sameArea(MasterFranchise a, MasterFranchise b) {
        return a.getCountry().equals(b.getCountry()) && a.getProvinceKey().equals(b.getProvinceKey());
    }

    /** Bỏ dấu, tiền tố "Tỉnh/TP/Thành phố" và khoảng trắng để một tỉnh không có hai Master vì gõ khác nhau. */
    static String provinceKey(String province) {
        String plain = Normalizer.normalize(province.toLowerCase(Locale.ROOT).replace('đ', 'd'), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}", "").trim()
                .replaceFirst("^(thanh pho|tinh|tp)(\\.|\\s)+", "")
                .replaceFirst("\\s+(city|province)$", "")
                .replaceAll("[^\\p{L}\\p{M}\\p{N}]", "");
        return Set.of("hcm", "hcmc", "tphcm", "saigon", "sg").contains(plain) ? "hochiminh" : plain;
    }

    private static LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    }

    private MasterFranchise active(Long id) {
        MasterFranchise master = masters.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Master Franchise not found: " + id));
        if (!MasterFranchise.ACTIVE.equals(master.getStatus())) {
            throw new BusinessException("MASTER_ENDED", "This Master Franchise agreement has ended.");
        }
        return master;
    }

    private static long share(long base, BigDecimal percent) {
        return BigDecimal.valueOf(base).multiply(percent).divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN).longValue();
    }
}
