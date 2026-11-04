package com.moovpark.moovparkbackend.dto.response;

import java.util.List;
import java.util.Map;

/** Dữ liệu trả về cho phạm vi, thị trường, quy tắc vùng và sơ đồ đội ngũ của CRM (Phase A). */
public final class CrmScopeResponses {

    private CrmScopeResponses() {
    }

    /** Một nơi người này nhận khách chưa gán: cả nước khi {@code subdivisionCode} null. */
    public record CoverageView(String country, String subdivisionCode) {
    }

    /** Phạm vi của người đang đăng nhập, để web chọn tab mặc định và ghi rõ "bạn đang thấy gì" ở đầu trang. */
    public record CrmScopeView(String level, List<String> countries, boolean isManager, List<CoverageView> coverage,
                               boolean enabled, List<String> managerCountries) {
    }

    public record MarketView(String country, String zone, String workStart, String workEnd, int slaHours, String locale,
                             boolean gdpr, boolean configured) {
    }

    public record RuleView(Integer id, String country, String subdivisionCode, String subdivisionName, String postalPrefix,
                           Integer userId, String userName) {
    }

    public record SubdivisionView(String code, String name) {
    }

    /** Tình hình một nước ở màn quy tắc vùng: khách chưa gán, số sales, số quy tắc, tỉnh chưa ai phụ trách. */
    public record CountryOverview(String country, long unassigned, int sales, int rules, List<SubdivisionView> uncoveredSubdivisions) {
    }

    public record StaffRef(Integer id, String fullName) {
    }

    public record SalesRef(Integer id, String fullName, List<String> subdivisions, boolean wholeCountry) {
    }

    /** Một nước trong sơ đồ đội ngũ. {@code warnings} là mã ổn định (NO_MANAGER, NO_SALES, SUBDIVISIONS_UNCOVERED). */
    public record TeamCountry(String country, List<StaffRef> managers, List<SalesRef> sales, List<StaffRef> marketing,
                              List<StaffRef> accountants, List<String> warnings) {
    }

    public record TeamRegion(String region, List<TeamCountry> countries) {
    }

    public record TeamMap(List<TeamRegion> regions, List<StaffRef> salesWithoutTerritory, Map<String, Integer> warningCounts) {
    }
}
