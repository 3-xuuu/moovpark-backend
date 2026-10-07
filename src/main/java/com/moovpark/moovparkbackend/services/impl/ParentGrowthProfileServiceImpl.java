package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.response.GrowthProfileResponses.SkillSeries;
import com.moovpark.moovparkbackend.dto.response.ParentGrowthProfileResponses.ConsultationResult;
import com.moovpark.moovparkbackend.dto.response.ParentGrowthProfileResponses.ParentGrowthProfile;
import com.moovpark.moovparkbackend.dto.response.ParentGrowthProfileResponses.ParentRoadmapStep;
import com.moovpark.moovparkbackend.dto.response.ParentGrowthProfileResponses.SuggestedCourse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.GrowthProfileConsultation;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentGrowthProfile;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.GrowthProfileConsultationRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentGrowthProfileRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.services.GrowthProfilePdfService;
import com.moovpark.moovparkbackend.services.LeadService;
import com.moovpark.moovparkbackend.services.ParentGrowthProfileService;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ParentGrowthProfileServiceImpl implements ParentGrowthProfileService {

    private final StudentGrowthProfileRepository profileRepository;
    private final GrowthProfileConsultationRepository consultationRepository;
    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final PartnerRepository partnerRepository;
    private final CourseRepository courseRepository;
    private final LeadService leadService;
    private final GrowthProfilePdfService pdfService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public List<ParentGrowthProfile> listApproved(Integer studentId, Integer parentId) {
        Student student = requireOwnedStudent(studentId, parentId);
        return profileRepository.findByStudentIdAndStatusOrderByApprovedAtDesc(studentId, "APPROVED").stream()
                .filter(profile -> student.getRootTenantId().equals(profile.getRootTenantId()))
                .map(profile -> toParentView(profile, student, parentId))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ParentGrowthProfile getApproved(Integer studentId, Integer profileId, Integer parentId) {
        Student student = requireOwnedStudent(studentId, parentId);
        StudentGrowthProfile profile = approved(profileId, studentId);
        requireSameTenant(profile, student);
        return toParentView(profile, student, parentId);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] renderApprovedPdf(Integer studentId, Integer profileId, Integer parentId) {
        Student student = requireOwnedStudent(studentId, parentId);
        StudentGrowthProfile profile = approved(profileId, studentId);
        requireSameTenant(profile, student);
        return pdfService.render(toParentView(profile, student, parentId), profile.getRootTenantId(), profile.getBranchId());
    }

    @Override
    @Transactional
    public ConsultationResult requestConsultation(Integer studentId, Integer profileId, Integer courseId,
                                                   Integer parentId) {
        Student student = requireOwnedStudent(studentId, parentId);
        StudentGrowthProfile profile = profileRepository.lockApproved(profileId, studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Approved growth profile not found."));
        requireSameTenant(profile, student);

        Set<Integer> roadmapCourseIds = profile.getRoadmap().stream()
                .map(StudentGrowthProfile.RoadmapStep::getSuggestedCourseId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (!roadmapCourseIds.contains(courseId) || !profile.getCandidateCourseIds().contains(courseId)) {
            throw new BusinessException("The course is not an approved recommendation in this growth profile.");
        }

        var existing = consultationRepository.findByProfileIdAndParentIdAndCourseId(profileId, parentId, courseId);
        if (existing.isPresent()) return result(existing.get(), true);

        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommended course not found."));
        Partner owner = partnerRepository.findById(course.getPartnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Course center not found."));
        if (!profile.getRootTenantId().equals(owner.getId())
                && !profile.getRootTenantId().equals(owner.getParentId())) {
            throw new ForbiddenException("Recommended course is outside the student's center.");
        }
        Parent parent = parentRepository.findById(parentId)
                .orElseThrow(() -> new ForbiddenException("Parent profile not found."));

        String title = localizedCourseTitle(course, profile.getLang(), profile.getRootTenantId());
        Integer leadId = leadService.submitGrowthProfileConsultation(owner.getId(), parent.getFullName(),
                parent.getPhone(), parent.getEmail(), student.getFullName(), title, profileId);
        GrowthProfileConsultation request = consultationRepository.save(GrowthProfileConsultation.builder()
                .profileId(profileId)
                .studentId(studentId)
                .parentId(parentId)
                .courseId(courseId)
                .leadId(leadId)
                .build());
        return result(request, false);
    }

    private Student requireOwnedStudent(Integer studentId, Integer parentId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ForbiddenException("Parents can only view their own children's data."));
        if (student.getParentId() == null || !student.getParentId().equals(parentId)
                || student.getRootTenantId() == null) {
            throw new ForbiddenException("Parents can only view their own children's data.");
        }
        return student;
    }

    private StudentGrowthProfile approved(Integer profileId, Integer studentId) {
        return profileRepository.findByIdAndStudentIdAndStatus(profileId, studentId, "APPROVED")
                .orElseThrow(() -> new ResourceNotFoundException("Approved growth profile not found."));
    }

    private void requireSameTenant(StudentGrowthProfile profile, Student student) {
        if (!profile.getRootTenantId().equals(student.getRootTenantId())) {
            throw new ForbiddenException("Growth profile is outside the student's center.");
        }
    }

    private ParentGrowthProfile toParentView(StudentGrowthProfile profile, Student student, Integer parentId) {
        Partner root = partnerRepository.findById(profile.getRootTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Center not found."));
        // Khoá thuộc root hoặc chi nhánh trực tiếp: lấy tập id 1 lần (trước: 1 câu exists mỗi khoá).
        Set<Integer> treeIds = new java.util.HashSet<>(partnerRepository.findIdsByParentId(root.getId()));
        treeIds.add(root.getId());
        Map<Integer, Course> courses = courseRepository.findAllById(profile.getRoadmap().stream()
                        .map(StudentGrowthProfile.RoadmapStep::getSuggestedCourseId)
                        .filter(java.util.Objects::nonNull).distinct().toList()).stream()
                .filter(course -> treeIds.contains(course.getPartnerId()))
                .collect(Collectors.toMap(Course::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        Set<Integer> requested = consultationRepository.findByProfileIdAndParentId(profile.getId(), parentId).stream()
                .map(GrowthProfileConsultation::getCourseId).collect(Collectors.toSet());

        List<ParentRoadmapStep> roadmap = profile.getRoadmap().stream().map(step -> {
            Course course = step.getSuggestedCourseId() == null ? null : courses.get(step.getSuggestedCourseId());
            SuggestedCourse suggested = course == null ? null : new SuggestedCourse(course.getId(),
                    localizedCourseTitle(course, profile.getLang(), root.getId()), course.getLevel(),
                    requested.contains(course.getId()));
            return new ParentRoadmapStep(step.getHorizon(), step.getGoal(), List.copyOf(step.getInClass()),
                    List.copyOf(step.getAtHome()), suggested);
        }).toList();

        return new ParentGrowthProfile(profile.getId(), student.getId(), student.getFullName(), root.getName(),
                profile.getLang(), profile.getOverview(), List.copyOf(profile.getSkillInsights()),
                List.copyOf(profile.getLearningStyle()), roadmap, List.copyOf(profile.getParentTips()),
                skillSeries(profile), profile.getApprovedAt(), profile.getCreatedAt());
    }

    private String localizedCourseTitle(Course course, String lang, Integer rootId) {
        String sourceLang = partnerRepository.findById(rootId).map(Partner::getSourceLang).orElse("en");
        return LocalizationHelper.pick(course.getTitleI18n(), course.getTitle(), lang, sourceLang);
    }

    private List<SkillSeries> skillSeries(StudentGrowthProfile profile) {
        Object raw = profile.getEvidenceSnapshot() == null ? null : profile.getEvidenceSnapshot().get("skillSeries");
        if (raw == null) return List.of();
        try {
            return objectMapper.convertValue(raw, new TypeReference<List<SkillSeries>>() {});
        } catch (IllegalArgumentException ignored) {
            return List.of();
        }
    }

    private static ConsultationResult result(GrowthProfileConsultation request, boolean existing) {
        return new ConsultationResult(request.getId(), request.getCourseId(), existing, request.getCreatedAt());
    }
}
