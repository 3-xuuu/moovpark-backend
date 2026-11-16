package com.moovpark.moovparkbackend.utils;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * DomainValidator — validate custom domain user nhap (vd "kidsacademy.com").
 *
 * <p>WHY tach khoi {@link SlugValidator}:</p>
 * Slug la 1 label DNS (a-z0-9-), con custom domain la FQDN nhieu label phan tach
 * bang dau cham, co TLD. Hai contract khac han → tach validator rieng (SRP).
 *
 * <p>RULES:</p>
 * <ol>
 *   <li>Lowercase, tong do dai &le; 253 (gioi han DNS).</li>
 *   <li>Moi label 1..63 ky tu, charset a-z0-9-, khong bat dau/ket thuc bang '-'.</li>
 *   <li>It nhat 2 label (phai co TLD): "example.com" OK, "example" KHONG.</li>
 *   <li>Khong cho domain thuoc moovpark.com — phan do quan ly bang slug, tranh
 *       user "claim" subdomain he thong qua duong custom domain.</li>
 *   <li>Bo prefix "www." khi normalize — apex la canonical, www tro ve sau.</li>
 *   <li>TLD phai la chu cai (hoac punycode xn--): chan dia chi IP ("169.254.169.254") vi domain nay duoc dua cho
 *       Vercel/DNS xu ly, khong bao gio duoc tro vao ha tang noi bo (TC-I-02).</li>
 *   <li>Chan cac duoi chi dung noi bo / du phong ({@code .internal}, {@code .local}, {@code .localhost}, {@code .lan}...).</li>
 * </ol>
 */
public final class DomainValidator {

    public static final int MAX_TOTAL_LENGTH = 253;
    public static final int MAX_LABEL_LENGTH = 63;

    /** Domain platform — cam dat custom domain trung de tranh chiem route he thong. */
    private static final Set<String> BLOCKED_SUFFIXES = Set.of(
            "moovpark.com", "vercel.app", "vercel-dns.com"
    );

    /** TLD cong khai: chi chu cai (2..63) hoac punycode IDN ("xn--..."). Khong cho toan so → khong the la IP. */
    private static final Pattern TLD = Pattern.compile("^(?:[a-z]{2,63}|xn--[a-z0-9-]{1,59})$");

    /** Duoi khong bao gio la domain cong khai: mang noi bo, du phong theo RFC 2606/6761/6762, Tor. */
    private static final Set<String> RESERVED_TLDS = Set.of(
            "internal", "local", "localhost", "localdomain", "lan", "intranet", "corp", "home", "private",
            "test", "invalid", "example", "onion", "arpa"
    );

    /** 1 label DNS: a-z0-9, hyphen o giua, dai 1..63. */
    private static final Pattern LABEL = Pattern.compile(
            "^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$"
    );

    private DomainValidator() { /* utility */ }

    /**
     * @return null neu hop le, hoac error message neu khong.
     * Cung contract voi SlugValidator (tra String) → caller chon throw hay tra ve UI.
     */
    public static String validate(String domain) {
        String d = normalize(domain);
        if (d.isBlank()) {
            return "Domain must not be empty";
        }
        if (d.length() > MAX_TOTAL_LENGTH) {
            return "Domain is too long (max " + MAX_TOTAL_LENGTH + " characters)";
        }
        if (d.contains("..") || d.startsWith(".") || d.endsWith(".")) {
            return "Domain format is invalid";
        }

        String[] labels = d.split("\\.");
        if (labels.length < 2) {
            return "Please enter a full domain including the extension, e.g. example.com";
        }
        for (String label : labels) {
            if (label.length() > MAX_LABEL_LENGTH || !LABEL.matcher(label).matches()) {
                return "Domain contains an invalid segment: '" + label + "'";
            }
        }

        String tld = labels[labels.length - 1];
        if (!TLD.matcher(tld).matches()) {
            return "The domain extension must be letters only; IP addresses are not allowed";
        }
        if (RESERVED_TLDS.contains(tld)) {
            return "This domain extension is reserved for internal use and cannot be used as a custom domain.";
        }

        for (String blocked : BLOCKED_SUFFIXES) {
            if (d.equals(blocked) || d.endsWith("." + blocked)) {
                return "This domain is managed by the platform and cannot be used as a custom domain.";
            }
        }
        return null;
    }

    /**
     * Normalize: trim + lowercase + strip scheme/path + bo "www." dan dau.
     *
     * WHY strip "www.": apex (example.com) la canonical. Neu user nhap www.example.com,
     * ta luu apex va huong dan tro ca apex + www → tranh 2 ban ghi tach roi.
     * WHY strip scheme/path: user hay copy "https://example.com/" tu trinh duyet.
     */
    public static String normalize(String domain) {
        if (domain == null) return "";
        String d = domain.trim().toLowerCase();
        d = d.replaceFirst("^https?://", "");   // bo scheme
        d = d.replaceFirst("/.*$", "");          // bo path/query
        d = d.replaceFirst("^www\\.", "");       // bo www dan dau
        return d;
    }
}
