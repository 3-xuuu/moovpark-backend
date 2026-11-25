package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.GrowthProfileRequests.UpdateGrowthProfileRequest;
import com.moovpark.moovparkbackend.dto.response.GrowthProfileResponses.GrowthProfileContext;
import com.moovpark.moovparkbackend.dto.response.StudentGrowthProfileResponses.GrowthProfileDetail;
import com.moovpark.moovparkbackend.exceptions.AiServiceException;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Report;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentGrowthProfile;
import com.moovpark.moovparkbackend.models.StudentGrowthProfile.RoadmapStep;
import com.moovpark.moovparkbackend.models.StudentGrowthProfile.SkillInsight;
import com.moovpark.moovparkbackend.repositories.AttendanceRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.ReportRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentGrowthProfileRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.GrowthProfileService;
import com.moovpark.moovparkbackend.services.StudentGrowthProfileWorkflowService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class StudentGrowthProfileWorkflowServiceImpl implements StudentGrowthProfileWorkflowService {

    private static final Set<String> HORIZONS = Set.of("1-3m", "3-6m", "6-12m");
    private static final Pattern SCORE_LIKE = Pattern.compile(
            "\\d+(?:[.,]\\d+)?\\s?%|\\b\\d+(?:[.,]\\d+)?\\s*/\\s*(?:5|10|100)\\b|\\b(?:score|điểm|points?)\\s*[:=]?\\s*\\d",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final List<String> MEDICAL_LABELS = List.of(
            "adhd", "autism", "autistic", "autisme", "autismo", "dyslexia", "diagnosis",
            "developmental delay", "attention deficit", "hyperactive", "disorder", "gangguan",
            "keterlambatan perkembangan", "trastorno", "retraso del desarrollo", "retard de développement",
            "tự kỷ", "tự kỉ", "rối loạn", "chậm phát triển", "tăng động", "giảm chú ý", "thiểu năng",
            "自闭", "多动", "发育迟缓", "障碍", "自閉症", "発達障害", "注意欠如",
            "ออทิสติก", "สมาธิสั้น", "พัฒนาการช้า", "자폐", "주의력결핍", "과잉행동", "발달지연");

    private final StudentGrowthProfileRepository profileRepository;
    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final PartnerRepository partnerRepository;
    private final ReportRepository reportRepository;
    private final AttendanceRepository attendanceRepository;
    private final ClassScheduleRepository classScheduleRepository;
    private final ClassRepository classRepository;
    private final CourseRepository courseRepository;
    private final StudentClassRepository studentClassRepository;

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;
    private final GrowthProfileService growthProfileService;
    private final AiServiceClient aiServiceClient;
    private final ObjectMapper objectMapper;

    @Override
    public GrowthProfileDetail generate(Integer studentId, String requestedLang, Integer rootTenantId,
                                        Integer branchId, Integer generatedByUserId) {
        GrowthProfileContext context = growthProfileService.getContext(studentId, rootTenantId, branchId);
        if (!context.readiness().ready()) {
            throw new BusinessException("Not enough evidence to generate a growth profile.");
        }
        Student student = studentRepository.findByIdAndRootTenantId(studentId, rootTenantId)
                .orElseThrow(() -> new ForbiddenException("The student does not belong to your center."));
        String lang = resolveLanguage(student, requestedLang, rootTenantId);
        Integer age = student.getDateOfBirth() == null ? null
                : Period.between(student.getDateOfBirth(), LocalDate.now()).getYears();

        List<String> classmateNames = branchId == null
                ? studentClassRepository.findClassmateNamesInRoot(studentId, rootTenantId)
                : studentClassRepository.findClassmateNamesInBranch(studentId, branchId);
        var nameMasker = ReportAiDraftSupport.NameMasker.of(student.getFullName(), classmateNames);

        List<String> notes = branchId == null
                ? attendanceRepository.findGrowthProfileNotesInRoot(studentId, rootTenantId)
                : attendanceRepository.findGrowthProfileNotesInBranch(studentId, branchId);
        notes = nameMasker.apply(evenSample(notes, 30));

        List<Report> approvedReports = branchId == null
                ? reportRepository.findApprovedForGrowthProfile(studentId, rootTenantId)
                : reportRepository.findApprovedForGrowthProfileInBranch(studentId, rootTenantId, branchId);
        approvedReports.sort(Comparator.comparing(GrowthProfileAnalytics::reportDate,
                Comparator.nullsLast(Comparator.naturalOrder())));

        List<ClassSchedule> history = branchId == null
                ? classScheduleRepository.findGrowthCoursesForStudentInRoot(studentId, rootTenantId)
                : classScheduleRepository.findGrowthCoursesForStudentInBranch(studentId, branchId);
        List<ClassSchedule> offerings = branchId == null
                ? classScheduleRepository.findOpenGrowthCourseOfferingsInRoot(rootTenantId)
                : classScheduleRepository.findOpenGrowthCourseOfferingsInBranch(branchId);
        Map<Integer, Course> coursesById = courseRepository.findAllById(
                        java.util.stream.Stream.concat(history.stream(), offerings.stream())
                                .map(ClassSchedule::getCourseId).filter(java.util.Objects::nonNull).distinct().toList())
                .stream().collect(java.util.stream.Collectors.toMap(Course::getId, Function.identity()));
        Map<Integer, com.moovpark.moovparkbackend.models.ClassEntity> classesById = classRepository.findAllById(
                        java.util.stream.Stream.concat(history.stream(), offerings.stream())
                                .map(ClassSchedule::getClassId)
                                .filter(java.util.Objects::nonNull).distinct().toList())
                .stream().collect(java.util.stream.Collectors.toMap(
                        com.moovpark.moovparkbackend.models.ClassEntity::getId, Function.identity()));
        Map<Integer, CourseHistory> historyByCourse = courseHistory(history, coursesById, classesById);
        Set<Integer> takenCourseIds = new LinkedHashSet<>(historyByCourse.keySet());
        Set<Integer> completedCourseIds = historyByCourse.entrySet().stream()
                .filter(entry -> entry.getValue().completed())
                .map(Map.Entry::getKey)
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        List<Candidate> candidates = candidates(context, historyByCourse, takenCourseIds, completedCourseIds, age,
                offerings, coursesById, classesById);

        Map<String, String> skillTrends = new LinkedHashMap<>();
        context.skillSeries().forEach(series -> skillTrends.put(series.skillKey(), series.trend()));

        var body = new LinkedHashMap<String, Object>();
        body.put("root_id", rootTenantId);
        body.put("partner_id", branchId == null ? rootTenantId : branchId);
        body.put("lang", lang);
        body.put("student", mapOfNullable(
                "placeholder", "{{child}}",
                "age", age,
                "gender", student.getGender() == null ? null : student.getGender().name().substring(0, 1)));
        body.put("skill_series", context.skillSeries().stream().map(series -> Map.of(
                "skill", series.skillKey(),
                "name", series.skillName(),
                "trend", series.trend(),
                "points", series.points().stream().map(point -> Map.of(
                        "date", point.date().toString(), "score", point.score())).toList())).toList());
        body.put("courses_taken", historyByCourse.values().stream().map(CourseHistory::toInput).toList());
        body.put("session_notes_sample", notes);
        body.put("past_report_guidance", recentGuidance(approvedReports, nameMasker));
        body.put("candidate_courses", candidates.stream().map(Candidate::toInput).toList());
        LearningSignals signals = learningSignals(studentId, rootTenantId, branchId);
        body.put("attendance_by_term", signals.attendance());
        body.put("homework_by_term", signals.homework());
        body.put("moovpass", signals.moovpass());

        JsonNode json = aiServiceClient.growthProfile(body);
        ParsedContent content = parseAiContent(json, skillTrends,
                candidates.stream().map(candidate -> candidate.course().getId()).toList(), student.getFullName());

        Map<String, Object> evidence = objectMapper.convertValue(context, new TypeReference<>() {});
        evidence.put("coursesTaken", historyByCourse.values().stream().map(CourseHistory::toInput).toList());
        evidence.put("candidateCourses", candidates.stream().map(Candidate::toInput).toList());
        evidence.put("sessionNoteSampleSize", notes.size());

        StudentGrowthProfile profile = StudentGrowthProfile.builder()
                .rootTenantId(rootTenantId)
                .branchId(branchId)
                .studentId(studentId)
                .status("PENDING")
                .lang(lang)
                .overview(content.overview())
                .skillInsights(content.skillInsights())
                .learningStyle(content.learningStyle())
                .roadmap(content.roadmap())
                .parentTips(content.parentTips())
                .evidenceSnapshot(evidence)
                .skillTrends(skillTrends)
                .candidateCourseIds(candidates.stream().map(candidate -> candidate.course().getId()).toList())
                .model(textOrNull(json.get("model")))
                .promptTokens(json.path("usage").path("promptTokens").isNumber()
                        ? json.path("usage").path("promptTokens").asInt() : null)
                .completionTokens(json.path("usage").path("completionTokens").isNumber()
                        ? json.path("usage").path("completionTokens").asInt() : null)
                .generatedByUserId(generatedByUserId)
                .build();
        return toDetail(profileRepository.save(profile));
    }

    @Override
    @Transactional(readOnly = true)
    public List<GrowthProfileDetail> list(Integer studentId, Integer rootTenantId, Integer branchId) {
        List<StudentGrowthProfile> profiles = branchId == null
                ? profileRepository.findByStudentIdAndRootTenantIdOrderByCreatedAtDesc(studentId, rootTenantId)
                : profileRepository.findByStudentIdAndRootTenantIdAndBranchIdOrderByCreatedAtDesc(
                        studentId, rootTenantId, branchId);
        return profiles.stream().map(this::toDetail).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public GrowthProfileDetail get(Integer id, Integer rootTenantId, Integer branchId) {
        return toDetail(profileInScope(id, rootTenantId, branchId));
    }

    @Override
    @Transactional
    public GrowthProfileDetail update(Integer id, UpdateGrowthProfileRequest request, Integer rootTenantId,
                                      Integer branchId, Integer actingUserId, boolean teacher) {
        StudentGrowthProfile profile = profileInScope(id, rootTenantId, branchId);
        if (teacher && !actingUserId.equals(profile.getGeneratedByUserId())) {
            throw new ForbiddenException("Teachers may only edit growth profiles they generated.");
        }
        validateContent(request.overview(), request.skillInsights(), request.learningStyle(), request.roadmap(),
                request.parentTips(), profile.getSkillTrends(), profile.getCandidateCourseIds());
        profile.setOverview(request.overview().strip());
        profile.setSkillInsights(copyInsights(request.skillInsights()));
        profile.setLearningStyle(List.copyOf(request.learningStyle()));
        profile.setRoadmap(copyRoadmap(request.roadmap()));
        profile.setParentTips(List.copyOf(request.parentTips()));
        profile.setStatus("PENDING");
        profile.setApprovedAt(null);
        profile.setApprovedByUserId(null);
        return toDetail(profileRepository.save(profile));
    }

    @Override
    @Transactional
    public GrowthProfileDetail review(Integer id, String requestedStatus, Integer rootTenantId,
                                      Integer branchId, Integer reviewerUserId) {
        StudentGrowthProfile profile = profileInScope(id, rootTenantId, branchId);
        String status = requestedStatus == null ? "" : requestedStatus.strip().toUpperCase(Locale.ROOT);
        if (!Set.of("PENDING", "APPROVED").contains(status)) {
            throw new BusinessException("Growth profile status must be PENDING or APPROVED.");
        }
        profile.setStatus(status);
        if ("APPROVED".equals(status)) {
            profile.setApprovedAt(LocalDateTime.now());
            profile.setApprovedByUserId(reviewerUserId);
        } else {
            profile.setApprovedAt(null);
            profile.setApprovedByUserId(null);
        }
        return toDetail(profileRepository.save(profile));
    }

    private String resolveLanguage(Student student, String requestedLang, Integer rootTenantId) {
        String parentLang = student.getParentId() == null ? null
                : parentRepository.findById(student.getParentId()).map(parent -> parent.getPreferredLang()).orElse(null);
        if (parentLang != null && !parentLang.isBlank()) return parentLang.strip();
        if (requestedLang != null && !requestedLang.isBlank()) return requestedLang.strip();
        return partnerRepository.findById(rootTenantId).map(partner -> partner.getSourceLang())
                .filter(value -> value != null && !value.isBlank()).orElse("en");
    }

    private Map<Integer, CourseHistory> courseHistory(List<ClassSchedule> schedules, Map<Integer, Course> coursesById,
                                                       Map<Integer, com.moovpark.moovparkbackend.models.ClassEntity> classesById) {
        Map<Integer, CourseHistory> out = new LinkedHashMap<>();
        for (ClassSchedule schedule : schedules) {
            Course course = schedule.getCourse() != null ? schedule.getCourse() : coursesById.get(schedule.getCourseId());
            if (course == null || course.getId() == null) continue;
            CourseHistory item = out.computeIfAbsent(course.getId(), ignored -> new CourseHistory(course));
            var clazz = schedule.getClassEntity() != null
                    ? schedule.getClassEntity() : classesById.get(schedule.getClassId());
            item.add(schedule, clazz);
        }
        return out;
    }

    private List<Candidate> candidates(GrowthProfileContext context, Map<Integer, CourseHistory> history,
                                       Set<Integer> takenIds, Set<Integer> completedIds, Integer age,
                                       List<ClassSchedule> offerings,
                                       Map<Integer, Course> coursesById,
                                       Map<Integer, com.moovpark.moovparkbackend.models.ClassEntity> classesById) {
        if (age == null) return List.of();
        Set<Integer> nextIds = new LinkedHashSet<>();
        history.values().forEach(item -> nextIds.addAll(item.course().getNextCourseIds()));
        Set<String> needs = new LinkedHashSet<>();
        Set<String> strengths = new LinkedHashSet<>();
        context.skillSeries().forEach(series -> {
            if ("DOWN".equals(series.trend())) needs.add(series.skillKey());
            if ("UP".equals(series.trend())) strengths.add(series.skillKey());
        });

        // Sĩ số đang học của mọi lớp đang mở: 1 câu GROUP BY thay vì 1 câu mỗi lớp trong vòng lặp.
        List<Integer> offeringClassIds = offerings.stream()
                .map(o -> o.getClassEntity() != null ? o.getClassEntity().getId() : o.getClassId())
                .filter(java.util.Objects::nonNull).distinct().toList();
        Map<Integer, Integer> activeByClass = new java.util.HashMap<>();
        if (!offeringClassIds.isEmpty()) {
            for (Object[] row : studentClassRepository.countActiveGroupedByClassIdIn(offeringClassIds)) {
                activeByClass.put((Integer) row[0], ((Number) row[1]).intValue());
            }
        }

        Map<Integer, Candidate> accepted = new LinkedHashMap<>();
        for (ClassSchedule offering : offerings) {
            Course course = offering.getCourse() != null ? offering.getCourse() : coursesById.get(offering.getCourseId());
            if (course == null || course.getId() == null || takenIds.contains(course.getId())) continue;
            if (course.getMinAge() == null || course.getMaxAge() == null
                    || age < course.getMinAge() || age > course.getMaxAge()) continue;
            if (!completedIds.containsAll(course.getPrerequisiteCourseIds())) continue;
            var clazz = offering.getClassEntity() != null
                    ? offering.getClassEntity() : classesById.get(offering.getClassId());
            if (clazz == null || clazz.isClosed()
                    || !clazz.hasCapacity(activeByClass.getOrDefault(clazz.getId(), 0))) continue;
            int needMatches = overlap(course.getTargetSkills(), needs);
            int strengthMatches = overlap(course.getTargetSkills(), strengths);
            boolean next = nextIds.contains(course.getId());
            List<String> reasons = new ArrayList<>();
            reasons.add("open class with capacity and age match");
            if (next) reasons.add("listed as a next course");
            if (needMatches > 0) reasons.add("supports growth needs: " + joinedOverlap(course.getTargetSkills(), needs));
            if (strengthMatches > 0) reasons.add("extends strengths: " + joinedOverlap(course.getTargetSkills(), strengths));
            accepted.putIfAbsent(course.getId(), new Candidate(course, next, needMatches, strengthMatches,
                    String.join("; ", reasons)));
        }
        return accepted.values().stream()
                .sorted(Comparator.comparing(Candidate::next).reversed()
                        .thenComparing(Candidate::needMatches, Comparator.reverseOrder())
                        .thenComparing(Candidate::strengthMatches, Comparator.reverseOrder())
                        .thenComparing(candidate -> candidate.course().getLevelOrder(),
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(candidate -> candidate.course().getId()))
                .limit(5)
                .toList();
    }

    private int overlap(List<String> values, Set<String> wanted) {
        if (values == null) return 0;
        return (int) values.stream().filter(wanted::contains).distinct().count();
    }

    private String joinedOverlap(List<String> values, Set<String> wanted) {
        if (values == null) return "";
        return String.join(", ", values.stream().filter(wanted::contains).distinct().toList());
    }

    private List<LinkedHashMap<String, Object>> recentGuidance(List<Report> reports,
                                                               ReportAiDraftSupport.NameMasker masker) {
        int from = Math.max(0, reports.size() - 10);
        return reports.subList(from, reports.size()).stream().map(report -> mapOfNullable(
                "date", GrowthProfileAnalytics.reportDate(report) == null
                        ? null : GrowthProfileAnalytics.reportDate(report).toString(),
                "strengths", masker.apply(report.getAiStrengths() == null ? List.of() : report.getAiStrengths()),
                "improvements", masker.apply(report.getAiImprovements() == null ? List.of() : report.getAiImprovements()),
                "next_steps", masker.apply(report.getAiNextSteps() == null ? List.of() : report.getAiNextSteps()))).toList();
    }

    private ParsedContent parseAiContent(JsonNode json, Map<String, String> skillTrends,
                                         List<Integer> candidateIds, String childName) {
        if (json == null || !json.isObject()) throw AiServiceException.providerFailed("AI service returned an invalid growth profile.");
        Function<String, String> fill = value -> value == null ? null
                : value.replace("{{child}}", childName == null ? "" : childName);
        String overview = fill.apply(requiredText(json, "overview"));
        List<SkillInsight> insights = new ArrayList<>();
        JsonNode insightNodes = json.path("skill_insights");
        if (!insightNodes.isArray()) throw AiServiceException.providerFailed("AI service returned invalid skill insights.");
        insightNodes.forEach(node -> insights.add(new SkillInsight(
                requiredText(node, "skill"), requiredText(node, "direction"),
                fill.apply(requiredText(node, "narrative")))));
        List<String> learning = stringList(json.path("learning_style"), fill);
        List<RoadmapStep> roadmap = new ArrayList<>();
        JsonNode roadmapNodes = json.path("roadmap");
        if (!roadmapNodes.isArray()) throw AiServiceException.providerFailed("AI service returned an invalid roadmap.");
        roadmapNodes.forEach(node -> roadmap.add(new RoadmapStep(
                requiredText(node, "horizon"), fill.apply(requiredText(node, "goal")),
                stringList(node.path("in_class"), fill), stringList(node.path("at_home"), fill),
                node.path("suggested_course_id").isIntegralNumber()
                        ? node.path("suggested_course_id").asInt() : null)));
        List<String> tips = stringList(json.path("parent_tips"), fill);
        validateContent(overview, insights, learning, roadmap, tips, skillTrends, candidateIds);
        return new ParsedContent(overview, insights, learning, roadmap, tips);
    }

    private void validateContent(String overview, List<SkillInsight> insights, List<String> learning,
                                 List<RoadmapStep> roadmap, List<String> tips,
                                 Map<String, String> skillTrends, List<Integer> candidateIds) {
        if (overview == null || overview.isBlank() || overview.length() > 5000) {
            throw new BusinessException("Growth profile overview is invalid.");
        }
        if (learning == null || learning.isEmpty() || learning.size() > 5
                || tips == null || tips.size() < 3 || tips.size() > 5) {
            throw new BusinessException("Growth profile guidance arrays are invalid.");
        }
        validateTextItems(learning, 500, "learning style");
        validateTextItems(tips, 500, "parent tips");
        Map<String, String> seen = new LinkedHashMap<>();
        for (SkillInsight insight : insights == null ? List.<SkillInsight>of() : insights) {
            if (insight == null || invalidText(insight.getSkill(), 120)
                    || invalidText(insight.getDirection(), 16)
                    || invalidText(insight.getNarrative(), 1500)
                    || seen.put(insight.getSkill(), insight.getDirection()) != null) {
                throw new BusinessException("Growth profile skill insights contain duplicates or missing keys.");
            }
            String expected = skillTrends.get(insight.getSkill());
            if (expected == null || insight.getDirection() == null
                    || !expected.equalsIgnoreCase(insight.getDirection())) {
                throw new BusinessException("Growth profile skill direction conflicts with deterministic evidence.");
            }
        }
        if (!seen.keySet().equals(skillTrends.keySet())) {
            throw new BusinessException("Growth profile must cover every deterministic skill exactly once.");
        }
        if (roadmap == null || roadmap.size() != 3) throw new BusinessException("Growth profile needs three roadmap horizons.");
        Set<String> horizons = new LinkedHashSet<>();
        for (RoadmapStep step : roadmap) {
            if (step == null || invalidText(step.getHorizon(), 16) || !horizons.add(step.getHorizon())
                    || invalidText(step.getGoal(), 1500)
                    || step.getInClass() == null || step.getInClass().isEmpty() || step.getInClass().size() > 5
                    || step.getAtHome() == null || step.getAtHome().isEmpty() || step.getAtHome().size() > 5) {
                throw new BusinessException("Growth profile roadmap is invalid.");
            }
            validateTextItems(step.getInClass(), 500, "in-class roadmap");
            validateTextItems(step.getAtHome(), 500, "at-home roadmap");
            if (step.getSuggestedCourseId() != null && !candidateIds.contains(step.getSuggestedCourseId())) {
                throw new BusinessException("Growth profile contains a course outside the deterministic candidate list.");
            }
        }
        if (!horizons.equals(HORIZONS)) throw new BusinessException("Growth profile roadmap horizons are incomplete.");
        String all = String.join("\n", allText(overview, insights, learning, roadmap, tips));
        if (SCORE_LIKE.matcher(all).find()) throw new BusinessException("Growth profile must not quote scores or percentages.");
        String folded = all.toLowerCase(Locale.ROOT);
        if (MEDICAL_LABELS.stream().anyMatch(folded::contains)) {
            throw new BusinessException("Growth profile must not use medical or psychological labels.");
        }
    }

    private void validateTextItems(List<String> values, int maxLength, String field) {
        if (values.stream().anyMatch(value -> invalidText(value, maxLength))) {
            throw new BusinessException("Growth profile " + field + " contains invalid text.");
        }
    }

    private boolean invalidText(String value, int maxLength) {
        return value == null || value.isBlank() || value.length() > maxLength;
    }

    private List<String> allText(String overview, List<SkillInsight> insights, List<String> learning,
                                 List<RoadmapStep> roadmap, List<String> tips) {
        List<String> out = new ArrayList<>();
        out.add(overview);
        insights.forEach(item -> out.add(item.getNarrative()));
        out.addAll(learning);
        roadmap.forEach(step -> {
            out.add(step.getGoal());
            out.addAll(step.getInClass());
            out.addAll(step.getAtHome());
        });
        out.addAll(tips);
        return out;
    }

    private StudentGrowthProfile profileInScope(Integer id, Integer rootTenantId, Integer branchId) {
        StudentGrowthProfile profile = profileRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Growth profile not found: " + id));
        if (!rootTenantId.equals(profile.getRootTenantId())
                || (branchId != null && !branchId.equals(profile.getBranchId()))) {
            throw new ForbiddenException("Growth profile is outside your scope.");
        }
        return profile;
    }

    private GrowthProfileDetail toDetail(StudentGrowthProfile profile) {
        return new GrowthProfileDetail(profile.getId(), profile.getStudentId(), profile.getRootTenantId(),
                profile.getBranchId(), profile.getStatus(), profile.getLang(), profile.getOverview(),
                profile.getSkillInsights(), profile.getLearningStyle(), profile.getRoadmap(), profile.getParentTips(),
                profile.getEvidenceSnapshot(), profile.getModel(), profile.getGeneratedByUserId(),
                profile.getApprovedByUserId(), profile.getApprovedAt(), profile.getCreatedAt(), profile.getUpdatedAt());
    }

    private List<SkillInsight> copyInsights(List<SkillInsight> values) {
        return values.stream().map(value -> new SkillInsight(
                value.getSkill(), value.getDirection(), value.getNarrative())).toList();
    }

    private List<RoadmapStep> copyRoadmap(List<RoadmapStep> values) {
        return values.stream().map(value -> new RoadmapStep(value.getHorizon(), value.getGoal(),
                List.copyOf(value.getInClass()), List.copyOf(value.getAtHome()), value.getSuggestedCourseId())).toList();
    }

    private static List<String> evenSample(List<String> values, int limit) {
        if (values == null || values.size() <= limit) return values == null ? List.of() : List.copyOf(values);
        List<String> out = new ArrayList<>(limit);
        for (int i = 0; i < limit; i++) {
            int index = (int) Math.round(i * (values.size() - 1.0) / (limit - 1.0));
            out.add(values.get(index));
        }
        return out;
    }

    private static String requiredText(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || !value.isTextual() || value.asText().isBlank()) {
            throw AiServiceException.providerFailed("AI service response is missing " + field + ".");
        }
        return value.asText();
    }

    private static String textOrNull(JsonNode value) {
        return value != null && value.isTextual() && !value.asText().isBlank() ? value.asText() : null;
    }

    private static List<String> stringList(JsonNode node, Function<String, String> transform) {
        if (!node.isArray()) throw AiServiceException.providerFailed("AI service returned an invalid text list.");
        List<String> values = new ArrayList<>();
        node.forEach(value -> {
            if (!value.isTextual() || value.asText().isBlank()) {
                throw AiServiceException.providerFailed("AI service returned an invalid text item.");
            }
            values.add(transform.apply(value.asText()));
        });
        return values;
    }

    private static LinkedHashMap<String, Object> mapOfNullable(Object... pairs) {
        LinkedHashMap<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) map.put((String) pairs[i], pairs[i + 1]);
        return map;
    }

    private static final class CourseHistory {
        private final Course course;
        private LocalDate from;
        private LocalDate to;
        private boolean completed;

        private CourseHistory(Course course) { this.course = course; }
        private Course course() { return course; }
        private boolean completed() { return completed; }
        private void add(ClassSchedule schedule, com.moovpark.moovparkbackend.models.ClassEntity clazz) {
            if (schedule.getDate() != null) {
                if (from == null || schedule.getDate().isBefore(from)) from = schedule.getDate();
                if (to == null || schedule.getDate().isAfter(to)) to = schedule.getDate();
            }
            completed |= clazz != null && clazz.isClosed();
        }
        private Map<String, Object> toInput() {
            return mapOfNullable("title", course.getTitle(), "level", course.getLevel(), "program", null,
                    "from", from == null ? null : from.toString(), "to", to == null ? null : to.toString(),
                    "completed", completed);
        }
    }

    private record Candidate(Course course, boolean next, int needMatches, int strengthMatches, String reason) {
        private Map<String, Object> toInput() {
            return mapOfNullable("id", course.getId(), "title", course.getTitle(), "level", course.getLevel(),
                    "program", null, "age_range", course.getMinAge() + "-" + course.getMaxAge(),
                    "why_candidate", reason);
        }
    }

    private record ParsedContent(String overview, List<SkillInsight> skillInsights, List<String> learningStyle,
                                 List<RoadmapStep> roadmap, List<String> parentTips) {}

    /** 12 tháng gần nhất, gom theo quý — đủ để thấy xu hướng mà không gửi từng buổi lên AI. */
    private static final int SIGNAL_MONTHS = 12;
    private static final int MOOVPASS_DAYS = 90;

    private record LearningSignals(List<Map<String, Object>> attendance, List<Map<String, Object>> homework,
                                   Map<String, Object> moovpass) {}

    /**
     * AI_INSIGHTS_PROPOSAL §2.4: chuyên cần, bài tập và MoovPass — BE đếm tất định, AI chỉ diễn đạt.
     * Nghỉ có phép (LEAVE_*) tách riêng khỏi vắng không phép như input v3 của nháp báo cáo.
     * MoovPass chỉ là tín hiệu đều đặn (số lượt quét), prompt cấm nêu con số.
     * Phạm vi giống phần còn lại của hồ sơ: chi nhánh nếu có, không thì cả cây root.
     */
    private LearningSignals learningSignals(Integer studentId, Integer rootTenantId, Integer branchId) {
        LocalDate since = LocalDate.now().minusMonths(SIGNAL_MONTHS).withDayOfMonth(1);
        @SuppressWarnings("unchecked")
        List<Object[]> attendanceRows = entityManager.createNativeQuery("""
                SELECT to_char(COALESCE(a.session_date, cs.date), 'YYYY-"Q"Q') AS term,
                       COUNT(*) FILTER (WHERE a.status = 'PRESENT'),
                       COUNT(*) FILTER (WHERE a.status = 'ABSENT'),
                       COUNT(*) FILTER (WHERE a.status = 'LATE'),
                       COUNT(*) FILTER (WHERE a.status IN ('LEAVE_REQUESTED', 'LEAVE_APPROVED'))
                FROM attendances a
                JOIN class_schedules cs ON cs.id = a.class_schedule_id
                JOIN partners p ON p.id = a.partner_id
                WHERE a.student_id = :studentId
                  AND COALESCE(a.session_date, cs.date) >= :since
                  AND (CAST(:branchId AS integer) IS NULL OR a.partner_id = :branchId)
                  AND (p.id = :rootId OR p.parent_id = :rootId)
                GROUP BY 1 ORDER BY 1
                """).setParameter("studentId", studentId).setParameter("since", since)
                .setParameter("branchId", branchId).setParameter("rootId", rootTenantId).getResultList();
        List<Map<String, Object>> attendance = attendanceRows.stream().map(row -> Map.<String, Object>of(
                "term", row[0], "present", ((Number) row[1]).intValue(), "absent", ((Number) row[2]).intValue(),
                "late", ((Number) row[3]).intValue(), "excused", ((Number) row[4]).intValue())).toList();

        @SuppressWarnings("unchecked")
        List<Object[]> homeworkRows = entityManager.createNativeQuery("""
                SELECT to_char(COALESCE(asg.due_at, cs.date::timestamp), 'YYYY-"Q"Q') AS term,
                       COUNT(DISTINCT asg.id),
                       COUNT(DISTINCT sub.assignment_id) FILTER (WHERE sub.submitted_at IS NOT NULL),
                       COUNT(DISTINCT sub.assignment_id) FILTER (WHERE sub.submitted_at IS NOT NULL AND sub.is_late)
                FROM assignments asg
                JOIN class_schedules cs ON cs.id = asg.class_schedule_id
                JOIN student_classes sc ON sc.class_id = cs.class_id AND sc.student_id = :studentId
                JOIN partners p ON p.id = cs.partner_id
                LEFT JOIN assignment_submissions sub ON sub.assignment_id = asg.id AND sub.student_id = :studentId
                WHERE cs.date >= :since
                  AND (CAST(:branchId AS integer) IS NULL OR cs.partner_id = :branchId)
                  AND (p.id = :rootId OR p.parent_id = :rootId)
                GROUP BY 1 ORDER BY 1
                """).setParameter("studentId", studentId).setParameter("since", since)
                .setParameter("branchId", branchId).setParameter("rootId", rootTenantId).getResultList();
        List<Map<String, Object>> homework = homeworkRows.stream().map(row -> Map.<String, Object>of(
                "term", row[0], "assigned", ((Number) row[1]).intValue(), "submitted", ((Number) row[2]).intValue(),
                "late", ((Number) row[3]).intValue())).toList();

        Number scans = (Number) entityManager.createNativeQuery("""
                SELECT COUNT(*) FROM moov_pass_scan_logs l
                JOIN moov_pass_keys k ON k.id = l.moov_pass_key_id
                JOIN partners p ON p.id = l.partner_id
                WHERE k.student_id = :studentId AND l.scanned_date >= :since
                  AND (CAST(:branchId AS integer) IS NULL OR l.partner_id = :branchId)
                  AND (p.id = :rootId OR p.parent_id = :rootId)
                """).setParameter("studentId", studentId).setParameter("since", LocalDate.now().minusDays(MOOVPASS_DAYS))
                .setParameter("branchId", branchId).setParameter("rootId", rootTenantId).getSingleResult();
        // Không có lượt quét nào = trung tâm không dùng MoovPass cho bé → không gửi, tránh AI hiểu thành "không đi học".
        Map<String, Object> moovpass = scans.longValue() == 0 ? null
                : Map.of("scans", scans.intValue(), "period_days", MOOVPASS_DAYS);
        return new LearningSignals(attendance, homework, moovpass);
    }
}
