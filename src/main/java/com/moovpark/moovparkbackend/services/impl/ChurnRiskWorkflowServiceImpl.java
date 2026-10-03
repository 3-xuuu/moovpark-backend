package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.dto.response.ChurnRiskResponses.RiskSignal;
import com.moovpark.moovparkbackend.dto.response.ChurnRiskResponses.StudentRisk;
import com.moovpark.moovparkbackend.dto.response.ChurnRiskSnapshotResponses.BatchResult;
import com.moovpark.moovparkbackend.dto.response.ChurnRiskSnapshotResponses.BranchOption;
import com.moovpark.moovparkbackend.dto.response.ChurnRiskSnapshotResponses.DashboardSummary;
import com.moovpark.moovparkbackend.dto.response.ChurnRiskSnapshotResponses.OutcomeCohort;
import com.moovpark.moovparkbackend.dto.response.ChurnRiskSnapshotResponses.OutcomeSummary;
import com.moovpark.moovparkbackend.dto.response.ChurnRiskSnapshotResponses.SnapshotDetail;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentChurnRiskSnapshot;
import com.moovpark.moovparkbackend.models.StudentChurnRiskSnapshot.SignalEvidence;
import com.moovpark.moovparkbackend.models.enums.ChurnRiskHandlingStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.StudentChurnRiskSnapshotRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.ChurnRiskService;
import com.moovpark.moovparkbackend.services.ChurnRiskWorkflowService;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.StaffNotice;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static java.time.DayOfWeek.MONDAY;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChurnRiskWorkflowServiceImpl implements ChurnRiskWorkflowService {

    private static final Set<String> SUPPORTED_LANGUAGES = Set.of("vi", "en", "th", "id", "ms", "zh", "fr", "es");
    private static final Pattern MEDICAL_OR_CHILD_LABEL = Pattern.compile(
            "\\b(?:adhd|autis(?:m|tic|me|mo)?|dyslex(?:ia|ic)|diagnos(?:is|ed|e)|disorder|developmental\\s+delay|attention\\s+deficit|hyperactiv\\w*|lazy|problem child|bad child|unmotivated|undisciplined|difficult child|nakal|malas|paresseux|perezoso)\\b|tự\\s*k[ỷỉ]|rối\\s*loạn|chậm\\s*phát\\s*triển|tăng\\s*động|giảm\\s*chú\\s*ý|lười\\s*(?:biếng|học)?|hư\\s*(?:hỏng)?|vô\\s*kỷ\\s*luật|trẻ\\s*cá\\s*biệt|自闭|多动|发育迟缓|障碍|坏孩子|懒惰|ออทิสติก|สมาธิสั้น|พัฒนาการช้า|เด็กเกเร|ขี้เกียจ",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern INTERNAL_RISK_LABEL = Pattern.compile(
            "\\b(?:churn|dropout|attrition|at[- ]risk|risk score|risk level)\\b|nguy\\s*cơ\\s*nghỉ\\s*học|điểm\\s*rủi\\s*ro|mức\\s*rủi\\s*ro|risiko\\s*berhenti|risque\\s*d.abandon|riesgo\\s*de\\s*abandono|流失风险|退学风险|ความเสี่ยง.*ลาออก",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private final StudentChurnRiskSnapshotRepository snapshotRepository;
    private final StudentRepository studentRepository;
    private final PartnerRepository partnerRepository;
    private final StaffRepository staffRepository;
    private final ChurnRiskService churnRiskService;
    private final AiServiceClient aiServiceClient;
    private final NotificationService notificationService;

    @Override
    public BatchResult runAll(LocalDate asOf) {
        BatchResult total = emptyResult();
        for (Partner root : partnerRepository.findByParentIdIsNull()) {
            if (!batchEnabled(root)) continue;
            try {
                total = total.plus(runRoot(root.getId(), asOf));
            } catch (Exception error) {
                log.warn("Weekly churn batch failed for root {}: {}", root.getId(), error.getMessage());
                total = total.plus(new BatchResult(0, 0, 0, 0, 1));
            }
        }
        return total;
    }

    @Override
    public BatchResult runRoot(Integer rootTenantId, LocalDate asOf) {
        Partner root = partnerRepository.findById(rootTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Root tenant not found."));
        List<Integer> partnerIds = new ArrayList<>();
        partnerIds.add(rootTenantId);
        partnerIds.addAll(partnerRepository.findIdsByParentId(rootTenantId));
        var dashboard = churnRiskService.assess(rootTenantId, null, List.copyOf(partnerIds), asOf);
        LocalDate assessmentWeek = asOf.with(TemporalAdjusters.previousOrSame(MONDAY));
        String lang = normalizeLanguage(root.getSourceLang());

        Map<Integer, Student> students = studentRepository.findAllById(
                        dashboard.students().stream().map(StudentRisk::studentId).toList())
                .stream().filter(student -> rootTenantId.equals(student.getRootTenantId()))
                .collect(Collectors.toMap(Student::getId, student -> student));
        Map<Integer, Integer> createdByNode = new LinkedHashMap<>();
        int created = 0;
        int skipped = 0;
        int failed = 0;

        for (StudentRisk risk : dashboard.students()) {
            Student student = students.get(risk.studentId());
            if (student == null) {
                failed++;
                continue;
            }
            StudentChurnRiskSnapshot claim = claim(rootTenantId, student, assessmentWeek, asOf, risk);
            if (claim == null) {
                skipped++;
                continue;
            }

            JsonNode json;
            try {
                json = aiServiceClient.churnExplanation(aiBody(rootTenantId, student, lang, risk, asOf));
            } catch (BusinessException error) {
                snapshotRepository.deleteById(claim.getId());
                failed++;
                if ("AI_CREDITS_EXHAUSTED".equals(error.getErrorCode())) break;
                log.warn("Churn explanation failed for root {} student {}: {}",
                        rootTenantId, student.getId(), error.getMessage());
                continue;
            } catch (RuntimeException error) {
                snapshotRepository.deleteById(claim.getId());
                failed++;
                log.warn("Churn explanation failed for root {} student {}: {}",
                        rootTenantId, student.getId(), error.getMessage());
                continue;
            }

            try {
                complete(claim, risk, student, json);
                snapshotRepository.saveAndFlush(claim);
                created++;
                createdByNode.merge(student.getBranchId() == null ? rootTenantId : student.getBranchId(), 1, Integer::sum);
            } catch (RuntimeException error) {
                // Không xóa claim sau khi AI đã trả thành công: route đã settle credit. Row GENERATING
                // giữ unique key để lần chạy lại không trừ tiền lần hai.
                failed++;
                log.error("Could not persist churn explanation for root {} student {}: {}",
                        rootTenantId, student.getId(), error.getMessage());
            }
        }

        createdByNode.forEach((nodeId, count) -> notifyManagers(rootTenantId, nodeId, lang, count));
        return new BatchResult(dashboard.assessedStudents(), dashboard.flaggedStudents(), created, skipped, failed);
    }

    private StudentChurnRiskSnapshot claim(Integer rootTenantId, Student student, LocalDate week,
                                           LocalDate asOf, StudentRisk risk) {
        if (snapshotRepository.existsByRootTenantIdAndStudentIdAndAssessmentWeek(
                rootTenantId, student.getId(), week)) return null;
        try {
            return snapshotRepository.saveAndFlush(StudentChurnRiskSnapshot.builder()
                    .rootTenantId(rootTenantId)
                    .branchId(student.getBranchId())
                    .studentId(student.getId())
                    .assessmentWeek(week)
                    .assessedAt(asOf)
                    .score(risk.score())
                    .level(risk.level())
                    .signals(risk.signals().stream().map(this::toEvidence).toList())
                    .evidenceCodes(risk.signals().stream().map(RiskSignal::code).toList())
                    .status(ChurnRiskHandlingStatus.GENERATING)
                    .build());
        } catch (DataIntegrityViolationException duplicate) {
            // Hai app instance cùng chạy: unique(root, student, week) chọn đúng một bên được gọi AI.
            return null;
        }
    }

    private Map<String, Object> aiBody(Integer rootTenantId, Student student, String lang,
                                       StudentRisk risk, LocalDate asOf) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("root_id", rootTenantId);
        body.put("partner_id", student.getBranchId() == null ? rootTenantId : student.getBranchId());
        body.put("lang", lang);
        Map<String, Object> studentData = new LinkedHashMap<>();
        studentData.put("placeholder", "{{child}}");
        studentData.put("age", student.getDateOfBirth() == null ? null
                : Period.between(student.getDateOfBirth(), asOf).getYears());
        body.put("student", studentData);
        body.put("score", risk.score());
        body.put("level", risk.level());
        body.put("signals", risk.signals().stream().map(signal -> {
            Map<String, Object> evidence = new LinkedHashMap<>();
            evidence.put("code", signal.code());
            evidence.put("points", signal.points());
            evidence.put("current_value", signal.currentValue());
            evidence.put("baseline_value", signal.baselineValue());
            evidence.put("occurrences", signal.occurrences());
            evidence.put("evidence_date", signal.evidenceDate() == null ? null : signal.evidenceDate().toString());
            return evidence;
        }).toList());
        return body;
    }

    private void complete(StudentChurnRiskSnapshot snapshot, StudentRisk risk, Student student, JsonNode json) {
        String reason = requiredText(json, "reason");
        String message = requiredText(json, "message_draft");
        List<String> codes = textList(json.path("evidence_codes"), "evidence_codes");
        List<String> approach = textList(json.path("approach"), "approach");
        List<String> expectedCodes = risk.signals().stream().map(RiskSignal::code).toList();
        if (!codes.equals(expectedCodes)) throw new BusinessException("AI changed churn evidence codes.");
        if (!reason.contains("{{child}}") || !message.contains("{{child}}")) {
            throw new BusinessException("AI churn explanation did not preserve {{child}}.");
        }
        String all = reason + "\n" + String.join("\n", approach) + "\n" + message;
        if (all.chars().anyMatch(Character::isDigit)) {
            throw new BusinessException("AI churn explanation exposed numeric evidence.");
        }
        if (MEDICAL_OR_CHILD_LABEL.matcher(all).find()) {
            throw new BusinessException("AI churn explanation used a diagnosis or child label.");
        }
        if (INTERNAL_RISK_LABEL.matcher(message).find()) {
            throw new BusinessException("AI parent message exposed an internal churn label.");
        }
        if (approach.isEmpty() || approach.size() > 3) {
            throw new BusinessException("AI churn approach must contain one to three actions.");
        }

        String childName = student.getFullName() == null || student.getFullName().isBlank()
                ? "the child" : student.getFullName().trim();
        snapshot.setReason(reason.replace("{{child}}", childName));
        snapshot.setEvidenceCodes(codes);
        snapshot.setApproach(approach.stream().map(item -> item.replace("{{child}}", childName)).toList());
        snapshot.setMessageDraft(message.replace("{{child}}", childName));
        snapshot.setStatus(ChurnRiskHandlingStatus.OPEN);
        snapshot.setModel(textOrNull(json.get("model")));
        snapshot.setPromptTokens(integerOrNull(json.path("usage").get("promptTokens")));
        snapshot.setCompletionTokens(integerOrNull(json.path("usage").get("completionTokens")));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SnapshotDetail> list(Integer rootTenantId, Integer callerBranchId, Integer requestedBranchId,
                                     ChurnRiskHandlingStatus status, String level, Pageable pageable) {
        Integer branchId = effectiveBranch(rootTenantId, callerBranchId, requestedBranchId);
        String normalizedLevel = normalizeLevel(level);
        Page<StudentChurnRiskSnapshot> page = snapshotRepository.findVisible(
                rootTenantId, branchId, status, normalizedLevel, pageable);
        Map<Integer, String> names = studentRepository.findAllById(
                        page.getContent().stream().map(StudentChurnRiskSnapshot::getStudentId).distinct().toList())
                .stream().collect(Collectors.toMap(Student::getId, Student::getFullName));
        Map<Integer, String> branches = partnerRepository.findAllById(
                        page.getContent().stream().map(StudentChurnRiskSnapshot::getBranchId)
                                .filter(java.util.Objects::nonNull).distinct().toList())
                .stream().collect(Collectors.toMap(Partner::getId, Partner::getName));
        List<SnapshotDetail> content = page.getContent().stream()
                .map(snapshot -> toDetail(snapshot, names.get(snapshot.getStudentId()),
                        branches.get(snapshot.getBranchId())))
                .toList();
        return new PageImpl<>(content, pageable, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardSummary dashboard(Integer rootTenantId, Integer callerBranchId, Integer requestedBranchId,
                                      LocalDate asOf) {
        Integer branchId = effectiveBranch(rootTenantId, callerBranchId, requestedBranchId);
        var counts = snapshotRepository.summarizeVisible(rootTenantId, branchId);
        var outcomes = snapshotRepository.summarizeOutcomes(rootTenantId, branchId);
        long contactedEvaluated = value(outcomes.getContactedEvaluated());
        long contactedRetained = value(outcomes.getContactedRetained());
        long notContactedEvaluated = value(outcomes.getNotContactedEvaluated());
        long notContactedRetained = value(outcomes.getNotContactedRetained());
        long pending = snapshotRepository.countPendingOutcomes(rootTenantId, branchId, asOf.minusDays(60));

        List<Partner> visibleBranches = branchId == null
                ? partnerRepository.findByParentId(rootTenantId)
                : partnerRepository.findById(branchId).stream().toList();
        List<BranchOption> branches = visibleBranches.stream()
                .map(partner -> new BranchOption(partner.getId(), partner.getName()))
                .sorted(java.util.Comparator.comparing(BranchOption::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
        return new DashboardSummary(
                value(counts.getTotalSnapshots()), value(counts.getOpenCount()), value(counts.getHighOpenCount()),
                value(counts.getContactedCount()), value(counts.getResolvedCount()),
                branches,
                new OutcomeSummary(
                        cohort(contactedEvaluated, contactedRetained),
                        cohort(notContactedEvaluated, notContactedRetained),
                        pending));
    }

    @Override
    @Transactional(readOnly = true)
    public SnapshotDetail get(Integer id, Integer rootTenantId, Integer branchId) {
        StudentChurnRiskSnapshot snapshot = inScope(id, rootTenantId, branchId, false);
        String name = studentRepository.findById(snapshot.getStudentId()).map(Student::getFullName).orElse(null);
        String branchName = snapshot.getBranchId() == null ? null
                : partnerRepository.findById(snapshot.getBranchId()).map(Partner::getName).orElse(null);
        return toDetail(snapshot, name, branchName);
    }

    @Override
    @Transactional
    public SnapshotDetail updateStatus(Integer id, String status, String note,
                                       Integer rootTenantId, Integer branchId, Integer actingUserId) {
        StudentChurnRiskSnapshot snapshot = snapshotRepository.lockByIdAndRootTenantId(id, rootTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Churn risk snapshot not found."));
        assertBranch(snapshot, branchId);
        ChurnRiskHandlingStatus target = ChurnRiskHandlingStatus.valueOf(status.toUpperCase(Locale.ROOT));
        assertTransition(snapshot.getStatus(), target);
        LocalDateTime now = LocalDateTime.now();
        snapshot.setStatus(target);
        snapshot.setHandlingNote(note == null || note.isBlank() ? null : note.trim());
        snapshot.setHandledByUserId(actingUserId);
        snapshot.setHandledAt(now);
        if (target == ChurnRiskHandlingStatus.CONTACTED && snapshot.getContactedAt() == null) {
            snapshot.setContactedAt(now);
        }
        StudentChurnRiskSnapshot saved = snapshotRepository.save(snapshot);
        String name = studentRepository.findById(saved.getStudentId()).map(Student::getFullName).orElse(null);
        String branchName = saved.getBranchId() == null ? null
                : partnerRepository.findById(saved.getBranchId()).map(Partner::getName).orElse(null);
        return toDetail(saved, name, branchName);
    }

    @Override
    @Transactional
    public SnapshotDetail updateMessageDraft(Integer id, String messageDraft,
                                             Integer rootTenantId, Integer branchId) {
        StudentChurnRiskSnapshot snapshot = snapshotRepository.lockByIdAndRootTenantId(id, rootTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Churn risk snapshot not found."));
        assertBranch(snapshot, branchId);
        if (snapshot.getStatus() != ChurnRiskHandlingStatus.OPEN) {
            throw new BusinessException("The outreach draft can only be edited before contact.");
        }
        String value = messageDraft.trim();
        if (MEDICAL_OR_CHILD_LABEL.matcher(value).find()) {
            throw new BusinessException("The outreach draft cannot contain a diagnosis or child label.");
        }
        if (INTERNAL_RISK_LABEL.matcher(value).find()) {
            throw new BusinessException("The outreach draft cannot expose an internal churn label.");
        }
        snapshot.setMessageDraft(value);
        StudentChurnRiskSnapshot saved = snapshotRepository.save(snapshot);
        String name = studentRepository.findById(saved.getStudentId()).map(Student::getFullName).orElse(null);
        String branchName = saved.getBranchId() == null ? null
                : partnerRepository.findById(saved.getBranchId()).map(Partner::getName).orElse(null);
        return toDetail(saved, name, branchName);
    }

    @Override
    @Transactional
    public int evaluateMaturedOutcomes(LocalDate asOf) {
        int evaluated = 0;
        LocalDate cutoff = asOf.minusDays(60);
        while (true) {
            List<StudentChurnRiskSnapshot> batch = snapshotRepository.findOutcomeCandidates(
                    cutoff, PageRequest.of(0, 200));
            if (batch.isEmpty()) return evaluated;
            Map<Integer, Student> students = studentRepository.findAllById(
                            batch.stream().map(StudentChurnRiskSnapshot::getStudentId).distinct().toList())
                    .stream().collect(Collectors.toMap(Student::getId, student -> student));
            LocalDateTime evaluatedAt = LocalDateTime.now();
            for (StudentChurnRiskSnapshot snapshot : batch) {
                Student student = students.get(snapshot.getStudentId());
                boolean retained = student != null
                        && !StudentStatus.NO_LONGER_STUDYING.equals(student.getStatus());
                snapshot.setRetainedAfter60Days(retained);
                snapshot.setOutcomeEvaluatedAt(evaluatedAt);
            }
            snapshotRepository.saveAllAndFlush(batch);
            evaluated += batch.size();
        }
    }

    private StudentChurnRiskSnapshot inScope(Integer id, Integer rootTenantId, Integer branchId,
                                              boolean includeGenerating) {
        StudentChurnRiskSnapshot snapshot = snapshotRepository.findByIdAndRootTenantId(id, rootTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Churn risk snapshot not found."));
        assertBranch(snapshot, branchId);
        if (!includeGenerating && snapshot.getStatus() == ChurnRiskHandlingStatus.GENERATING) {
            throw new ResourceNotFoundException("Churn risk snapshot not found.");
        }
        return snapshot;
    }

    private void assertBranch(StudentChurnRiskSnapshot snapshot, Integer branchId) {
        if (branchId != null && !branchId.equals(snapshot.getBranchId())) {
            throw new ForbiddenException("The churn risk snapshot does not belong to your branch.");
        }
    }

    private Integer effectiveBranch(Integer rootTenantId, Integer callerBranchId, Integer requestedBranchId) {
        if (callerBranchId != null && requestedBranchId != null && !callerBranchId.equals(requestedBranchId)) {
            throw new ForbiddenException("The requested branch is outside your scope.");
        }
        if (callerBranchId == null && requestedBranchId != null
                && !partnerRepository.existsByIdAndParentId(requestedBranchId, rootTenantId)) {
            throw new ForbiddenException("The requested branch is outside your scope.");
        }
        return callerBranchId == null ? requestedBranchId : callerBranchId;
    }

    private String normalizeLevel(String level) {
        if (level == null || level.isBlank()) return null;
        String normalized = level.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("MEDIUM", "HIGH").contains(normalized)) {
            throw new BusinessException("Risk level must be MEDIUM or HIGH.");
        }
        return normalized;
    }

    private long value(Number value) {
        return value == null ? 0L : value.longValue();
    }

    private OutcomeCohort cohort(long evaluated, long retained) {
        double rate = evaluated == 0 ? 0.0 : Math.round(retained * 1000.0 / evaluated) / 10.0;
        return new OutcomeCohort(evaluated, retained, rate);
    }

    private void assertTransition(ChurnRiskHandlingStatus current, ChurnRiskHandlingStatus target) {
        boolean allowed = current == target
                || current == ChurnRiskHandlingStatus.OPEN
                || (current == ChurnRiskHandlingStatus.CONTACTED
                    && (target == ChurnRiskHandlingStatus.RESOLVED || target == ChurnRiskHandlingStatus.DISMISSED));
        if (!allowed || target == ChurnRiskHandlingStatus.GENERATING || target == ChurnRiskHandlingStatus.OPEN) {
            throw new BusinessException("Invalid churn risk status transition from " + current + " to " + target + ".");
        }
    }

    private void notifyManagers(Integer rootTenantId, Integer nodeId, String lang, int count) {
        Set<Integer> recipients = new LinkedHashSet<>();
        partnerRepository.findById(nodeId).map(Partner::getUserId).ifPresent(recipients::add);
        staffRepository.findActiveWithUserByPartnerId(nodeId).stream()
                .filter(staff -> staff.getRole() == StaffRole.ACADEMIC)
                .map(staff -> staff.getUserId())
                .forEach(recipients::add);
        String subject = riskSubject(lang, count);
        recipients.forEach(userId -> notificationService.notifyStaffUser(
                rootTenantId, userId, StaffNotice.CHURN_RISK_READY, subject, "/admin/churn-risks"));
    }

    private String riskSubject(String lang, int count) {
        return switch (lang) {
            case "vi" -> count + " học viên cần được kiểm tra";
            case "th" -> "มีนักเรียน " + count + " คนที่ควรตรวจสอบ";
            case "id" -> count + " siswa perlu ditinjau";
            case "ms" -> count + " pelajar perlu disemak";
            case "zh" -> count + " 名学生需要关注";
            case "fr" -> count + " élèves à examiner";
            case "es" -> count + " estudiantes necesitan revisión";
            default -> count + " students need review";
        };
    }

    private boolean batchEnabled(Partner root) {
        PartnerStatus status = root.getStatus();
        return status == null || status == PartnerStatus.ACTIVATE || status == PartnerStatus.APPROVED;
    }

    private String normalizeLanguage(String lang) {
        String value = lang == null ? "en" : lang.trim().toLowerCase(Locale.ROOT);
        return SUPPORTED_LANGUAGES.contains(value) ? value : "en";
    }

    private SignalEvidence toEvidence(RiskSignal signal) {
        return new SignalEvidence(signal.code(), signal.points(), signal.currentValue(), signal.baselineValue(),
                signal.occurrences(), signal.evidenceDate());
    }

    private SnapshotDetail toDetail(StudentChurnRiskSnapshot snapshot, String studentName, String branchName) {
        return new SnapshotDetail(
                snapshot.getId(), snapshot.getStudentId(), studentName, snapshot.getBranchId(), branchName,
                snapshot.getAssessmentWeek(), snapshot.getAssessedAt(), snapshot.getScore(), snapshot.getLevel(),
                snapshot.getSignals().stream().map(signal ->
                        new com.moovpark.moovparkbackend.dto.response.ChurnRiskSnapshotResponses.SignalEvidence(
                                signal.getCode(), signal.getPoints(), signal.getCurrentValue(),
                                signal.getBaselineValue(), signal.getOccurrences(), signal.getEvidenceDate())).toList(),
                snapshot.getReason(), List.copyOf(snapshot.getEvidenceCodes()), List.copyOf(snapshot.getApproach()),
                snapshot.getMessageDraft(), snapshot.getStatus().name(), snapshot.getHandlingNote(),
                snapshot.getHandledByUserId(), snapshot.getHandledAt(), snapshot.getContactedAt(),
                snapshot.getRetainedAfter60Days(), snapshot.getOutcomeEvaluatedAt(), snapshot.getModel(),
                snapshot.getPromptTokens(), snapshot.getCompletionTokens(), snapshot.getCreatedAt(), snapshot.getUpdatedAt());
    }

    private String requiredText(JsonNode json, String field) {
        String value = textOrNull(json == null ? null : json.get(field));
        if (value == null || value.isBlank()) throw new BusinessException("AI churn response missing " + field + ".");
        return value.trim();
    }

    private List<String> textList(JsonNode node, String field) {
        if (node == null || !node.isArray()) throw new BusinessException("AI churn response missing " + field + ".");
        List<String> values = new ArrayList<>();
        node.forEach(item -> {
            if (!item.isTextual() || item.asText().isBlank()) {
                throw new BusinessException("AI churn response has invalid " + field + ".");
            }
            values.add(item.asText().trim());
        });
        return List.copyOf(values);
    }

    private String textOrNull(JsonNode node) {
        return node != null && node.isTextual() && !node.asText().isBlank() ? node.asText().trim() : null;
    }

    private Integer integerOrNull(JsonNode node) {
        return node != null && node.isIntegralNumber() ? node.asInt() : null;
    }

    private BatchResult emptyResult() {
        return new BatchResult(0, 0, 0, 0, 0);
    }
}
