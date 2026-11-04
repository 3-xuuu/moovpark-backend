package com.moovpark.moovparkbackend.services.crm;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Điều kiện SQL cho phạm vi dữ liệu, dùng chung giữa báo cáo chiến dịch và báo cáo 3 tầng.
 *
 * <p>WHY tách khỏi từng service: ba bảng khác nhau có cột phạm vi khác nhau (khách có {@code country} + {@code owner_user_id};
 * deal có bản sao nước và mã tỉnh nằm ở account). Nếu mỗi báo cáo tự viết lại thì một lần đổi luật vùng là một báo cáo rò
 * dữ liệu. {@code CrmScopeIT} so kết quả Specification với {@link #contacts} để hai đường không lệch.</p>
 */
final class CrmScopeSql {

    private CrmScopeSql() {
    }

    /**
     * Điều kiện tương đương {@code CrmContactSpecs.visibleTo}.
     *
     * @param alias bí danh bảng {@code crm_contacts}
     */
    static String contacts(CrmScope scope, MapSqlParameterSource p, String alias) {
        if (scope == null) return " AND FALSE";
        if (scope.isGlobal()) return "";
        List<String> any = new ArrayList<>();
        if (!scope.countries().isEmpty()) {
            any.add(alias + ".country IN (:scCountries)");
            p.addValue("scCountries", scope.countries());
        }
        if (scope.userId() != null) {
            any.add(alias + ".owner_user_id = :scUser");
            p.addValue("scUser", scope.userId());
        }
        List<String> covered = new ArrayList<>();
        int i = 0;
        for (CrmScope.Coverage cov : scope.coverage()) {
            String country = "scCovCountry" + i;
            p.addValue(country, cov.country());
            if (cov.subdivisionCode() == null) {
                covered.add(alias + ".country = :" + country);
            } else {
                String sub = "scCovSub" + i;
                p.addValue(sub, cov.subdivisionCode());
                covered.add("(" + alias + ".country = :" + country + " AND " + alias + ".subdivision_code = :" + sub + ")");
            }
            i++;
        }
        if (!covered.isEmpty()) {
            any.add("(" + alias + ".owner_user_id IS NULL AND (" + String.join(" OR ", covered) + "))");
        }
        return any.isEmpty() ? " AND FALSE" : " AND (" + String.join(" OR ", any) + ")";
    }

    /**
     * Điều kiện tương đương {@code CrmAccountDealSpecs.dealVisibleTo}: nước của deal, chủ deal, hoặc deal chưa có chủ và
     * account nằm trong kho vùng. Mã tỉnh của deal nằm ở account nên phải JOIN trái account (deal vẫn lọt nếu thiếu account).
     *
     * @param dealAlias    bí danh bảng {@code crm_deals}
     * @param accountAlias bí danh bảng {@code crm_accounts} đã LEFT JOIN
     */
    static String deals(CrmScope scope, MapSqlParameterSource p, String dealAlias, String accountAlias) {
        if (scope == null) return " AND FALSE";
        if (scope.isGlobal()) return "";
        List<String> any = new ArrayList<>();
        if (!scope.countries().isEmpty()) {
            any.add(dealAlias + ".country IN (:scCountries)");
            p.addValue("scCountries", scope.countries());
        }
        if (scope.userId() != null) {
            any.add(dealAlias + ".owner_user_id = :scUser");
            p.addValue("scUser", scope.userId());
        }
        List<String> covered = new ArrayList<>();
        int i = 0;
        for (CrmScope.Coverage cov : scope.coverage()) {
            String country = "scCovCountry" + i;
            p.addValue(country, cov.country());
            if (cov.subdivisionCode() == null) {
                covered.add(dealAlias + ".country = :" + country);
            } else {
                String sub = "scCovSub" + i;
                p.addValue(sub, cov.subdivisionCode());
                covered.add("(" + dealAlias + ".country = :" + country + " AND " + accountAlias + ".subdivision_code = :" + sub + ")");
            }
            i++;
        }
        if (!covered.isEmpty()) {
            any.add("(" + dealAlias + ".owner_user_id IS NULL AND (" + String.join(" OR ", covered) + "))");
        }
        return any.isEmpty() ? " AND FALSE" : " AND (" + String.join(" OR ", any) + ")";
    }
}
