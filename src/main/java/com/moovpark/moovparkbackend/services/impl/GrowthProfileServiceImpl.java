package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.GrowthProfileResponses.GrowthProfileContext;
import com.moovpark.moovparkbackend.dto.response.GrowthProfileResponses.GrowthReadiness;
import com.moovpark.moovparkbackend.dto.response.GrowthProfileResponses.MissingEvidence;
import com.moovpark.moovparkbackend.dto.response.GrowthProfileResponses.SkillPoint;
import com.moovpark.moovparkbackend.dto.response.GrowthProfileResponses.SkillSeries;
import com.moovpark.moovparkbackend.models.Report;
import com.moovpark.moovparkbackend.models.ReportTemplate;
import com.moovpark.moovparkbackend.repositories.AttendanceRepository;
import com.moovpark.moovparkbackend.repositories.ReportRepository;
import com.moovpark.moovparkbackend.repositories.ReportTemplateRepository;
import com.moovpark.moovparkbackend.services.GrowthProfileService;
import com.moovpark.moovparkbackend.services.SkillDimensionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class GrowthProfileServiceImpl implements GrowthProfileService {

    static final int REQUIRED_APPROVED_REPORTS = 2;
    static final int REQUIRED_REPORT_DATES = 2;
    static final int REQUIRED_SESSION_NOTES = 8;

    private final ReportRepository reportRepository;
    private final ReportTemplateRepository reportTemplateRepository;
    private final AttendanceRepository attendanceRepository;
    private final SkillDimensionService skillDimensionService;

    @Override
    @Transactional(readOnly = true)
    public GrowthProfileContext getContext(Integer studentId, Integer rootTenantId, Integer branchId) {
        List<Report> reports = branchId == null
                ? reportRepository.findApprovedForGrowthProfile(studentId, rootTenantId)
                : reportRepository.findApprovedForGrowthProfileInBranch(studentId, rootTenantId, branchId);
        long sessionNotes = branchId == null
                ? attendanceRepository.countGrowthProfileNotesInRoot(studentId, rootTenantId)
                : attendanceRepository.countGrowthProfileNotesInBranch(studentId, branchId);

        int distinctDates = (int) reports.stream()
                .map(GrowthProfileAnalytics::reportDate)
                .filter(Objects::nonNull)
                .distinct()
                .count();
        boolean reportPathReady = reports.size() >= REQUIRED_APPROVED_REPORTS
                && distinctDates >= REQUIRED_REPORT_DATES;
        boolean notePathReady = sessionNotes >= REQUIRED_SESSION_NOTES;

        boolean ready = reportPathReady || notePathReady;
        var missing = new ArrayList<MissingEvidence>();
        if (!ready) {
            if (reports.size() < REQUIRED_APPROVED_REPORTS) {
                missing.add(new MissingEvidence("APPROVED_REPORTS", REQUIRED_APPROVED_REPORTS, reports.size()));
            }
            if (distinctDates < REQUIRED_REPORT_DATES) {
                missing.add(new MissingEvidence("REPORT_DATES", REQUIRED_REPORT_DATES, distinctDates));
            }
            if (sessionNotes < REQUIRED_SESSION_NOTES) {
                missing.add(new MissingEvidence("SESSION_NOTES", REQUIRED_SESSION_NOTES, sessionNotes));
            }
        }

        List<Integer> templateIds = reports.stream()
                .map(Report::getReportTemplateId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Integer, ReportTemplate> templatesById = new LinkedHashMap<>();
        if (!templateIds.isEmpty()) {
            reportTemplateRepository.findWithSectionsByIdInAndRootTenantId(templateIds, rootTenantId)
                    .forEach(template -> templatesById.put(template.getId(), template));
        }

        Map<String, String> skillNames = new LinkedHashMap<>();
        Map<String, Integer> skillOrder = new LinkedHashMap<>();
        skillDimensionService.getEffectiveDimensions(rootTenantId).forEach(skill -> {
            skillNames.put(skill.key(), skill.name());
            skillOrder.put(skill.key(), skill.sortOrder());
        });
        List<SkillSeries> series = GrowthProfileAnalytics.buildSeries(reports, templatesById).entrySet().stream()
                .sorted(java.util.Comparator.comparingInt(
                        entry -> skillOrder.getOrDefault(entry.getKey(), Integer.MAX_VALUE)))
                .map(entry -> new SkillSeries(
                        entry.getKey(),
                        skillNames.getOrDefault(entry.getKey(), entry.getKey()),
                        GrowthProfileAnalytics.trend(entry.getValue()),
                        entry.getValue().stream()
                                .map(point -> new SkillPoint(point.date(), point.score(), point.reportCount()))
                                .toList()))
                .toList();

        return new GrowthProfileContext(
                studentId,
                new GrowthReadiness(
                        ready,
                        reportPathReady,
                        notePathReady,
                        reports.size(),
                        distinctDates,
                        sessionNotes,
                        List.copyOf(missing)),
                series);
    }
}
