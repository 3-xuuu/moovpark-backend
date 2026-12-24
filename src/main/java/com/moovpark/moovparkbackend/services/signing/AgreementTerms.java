package com.moovpark.moovparkbackend.services.signing;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.MasterFranchise;
import com.moovpark.moovparkbackend.models.enums.AffiliateEntityKind;
import com.moovpark.moovparkbackend.services.portal.ContractTermsService;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Điền dữ liệu vào hợp đồng Affiliate và thoả thuận Master theo ngôn ngữ người ký chọn (vi hoặc en). */
public final class AgreementTerms {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static final DateTimeFormatter ENGLISH_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    private AgreementTerms() {}

    /** Thông tin Bên B của thoả thuận Master do admin nhập lúc gửi ký. */
    public record Party(String name, String taxId, String address, String representative,
                        String representativeTitle, String email, String phone, String bankAccount) {}

    public static ContractTermsService.Terms affiliate(AffiliateAccount a, LocalDate today, String language) {
        boolean en = "en".equalsIgnoreCase(language);
        boolean organization = a.getEntityKind() == AffiliateEntityKind.ORGANIZATION;
        String name = first(a.getLegalName(), organization ? null : a.getDisplayName());
        String id = organization ? first(a.getTaxId(), a.getBusinessRegNo()) : first(a.getIdNumber(), a.getTaxId());
        String address = join(", ", a.getAddressLine(), a.getWard(), a.getDistrict(), a.getProvince());
        String representative = organization ? first(a.getRepName()) : null;

        List<String> missing = new ArrayList<>();
        if (name == null) missing.add("legalName");
        if (id == null) missing.add(organization ? "taxId" : "idNumber");
        if (address == null) missing.add("address");
        if (organization && representative == null) missing.add("repName");
        if (first(a.getBankAccountNo()) == null) missing.add("bankAccountNo");
        if (first(a.getBankName()) == null) missing.add("bankName");
        if (!missing.isEmpty()) {
            throw new BusinessException("AFFILIATE_PROFILE_INCOMPLETE",
                    "Complete your profile before signing: " + String.join(", ", missing));
        }

        Map<String, String> v = head(a.getId() + "/" + today.getYear() + "/HĐAFF-MOOVOS", today, en);
        v.put("partyName", name);
        v.put("entityType", en ? (organization ? "Organization" : "Individual")
                : (organization ? "Doanh nghiệp / Tổ chức" : "Cá nhân"));
        v.put("idNumber", id);
        v.put("address", address);
        v.put("representative", dash(representative));
        v.put("contact", dash(join(" | ", a.getPhone(), a.getEmail())));
        v.put("bankAccountNo", first(a.getBankAccountNo()));
        v.put("bankAccountHolder", dash(first(a.getBankAccountHolder(), name)));
        v.put("bankName", join(" – ", a.getBankName(), a.getBankBranch()));
        v.put("affiliateCode", dash(a.getCode()));
        v.put("signerName", organization ? representative : name);
        v.put("signerTitle", organization ? dash(a.getRepTitle()) : "–");
        return terms("affiliate_contract_", en, v);
    }

    public static ContractTermsService.Terms master(MasterFranchise m, Party p, LocalDate today, String language) {
        boolean en = "en".equalsIgnoreCase(language);
        Map<String, String> v = head(m.getId() + "/" + m.getTermStart().getYear() + "/MF-MPC", today, en);
        v.put("partyName", first(p.name()));
        v.put("partyTaxId", first(p.taxId()));
        v.put("partyAddress", first(p.address()));
        v.put("representative", first(p.representative()));
        v.put("representativeTitle", dash(p.representativeTitle()));
        v.put("contact", join(" | ", p.phone(), p.email()));
        v.put("bankAccount", dash(p.bankAccount()));
        v.put("province", m.getProvince());
        v.put("termStart", m.getTermStart().format(DAY));
        v.put("termEnd", m.getTermEnd().format(DAY));
        v.put("signerName", first(p.representative()));
        v.put("signerTitle", dash(p.representativeTitle()));
        return terms("master_agreement_", en, v);
    }

    private static ContractTermsService.Terms terms(String template, boolean en, Map<String, String> values) {
        String language = en ? "en" : "vi";
        return new ContractTermsService.Terms(template + language, language, values);
    }

    private static Map<String, String> head(String number, LocalDate today, boolean en) {
        Map<String, String> v = new LinkedHashMap<>();
        v.put("contractNo", number);
        v.put("docDate", en ? today.format(ENGLISH_DATE)
                : "ngày " + today.getDayOfMonth() + " tháng " + today.getMonthValue() + " năm " + today.getYear());
        return v;
    }

    /** Giá trị đầu tiên có nội dung, đã bỏ ký tự điều khiển; không có thì null. */
    private static String first(String... values) {
        return Stream.of(values).map(ContractTermsService::clean).filter(s -> s != null && !s.isEmpty())
                .findFirst().orElse(null);
    }

    private static String join(String separator, String... values) {
        String joined = Stream.of(values).map(ContractTermsService::clean).filter(s -> s != null && !s.isEmpty())
                .collect(Collectors.joining(separator));
        return joined.isEmpty() ? null : joined;
    }

    private static String dash(String value) {
        String clean = first(value);
        return clean == null ? "–" : clean;
    }
}
