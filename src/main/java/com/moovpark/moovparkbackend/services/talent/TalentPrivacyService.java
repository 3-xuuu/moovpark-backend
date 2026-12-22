package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import com.moovpark.moovparkbackend.models.enums.InterviewStatus;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TalentPrivacyService {
    private final FileService files;
    private final TalentProfileRepository profiles;
    private static final String ERASED_SUFFIX = "@deleted.invalid";

    /** Ứng viên đã xóa tài khoản: tên chỉ còn là chữ giữ chỗ, không hiện như một người thật. */
    public static boolean isErased(TalentProfile profile) {
        return profile.getEmail() != null && profile.getEmail().endsWith(ERASED_SUFFIX);
    }

    private final TalentCertificateRepository certificates;
    private final JobApplicationRepository applications;
    private final JobInterviewRepository interviews;
    private final SavedJobRepository savedJobs;
    private final TalentClassTakeRepository classTakes;
    private final com.moovpark.moovparkbackend.repositories.TalentContactUnlockRepository contactUnlocks;
    private final com.moovpark.moovparkbackend.repositories.TalentInviteRepository invites;
    private final TalentRosterRepository rosterRepository;
    private final TalentSavedSearchRepository savedSearches;
    private final EntityManager entityManager;

    @Transactional
    public void deleteCv(TalentProfile profile) {
        files.deletePrivateFile(profile.getCvUrl());
        profile.setCvUrl(null);
        profiles.save(profile);
    }

    @Transactional
    public void erase(TalentProfile profile) {
        deleteCv(profile);
        var ownedCertificates = certificates.findByTalentProfileIdOrderByIdAsc(profile.getId());
        for (var certificate : ownedCertificates) files.deletePrivateFile(certificate.getFileUrl());
        certificates.deleteAll(ownedCertificates);
        // Công khai, mở liên hệ, lời mời: xoá hết. Sổ Credits của tổ chức vẫn giữ (khoản đã trả).
        contactUnlocks.deleteByTalentProfileId(profile.getId());
        invites.deleteByTalentProfileId(profile.getId());
        // Đăng hộ (Phase 2b): xoá mọi dòng talent_roster của gia sư (đồng ý, rút, mời); hồ sơ đăng hộ cũng thôi thuộc trung tâm.
        rosterRepository.deleteByTalentProfileId(profile.getId());
        // Tìm kiếm đã lưu + token huỷ thư báo: hồ sơ chỉ ẩn danh hoá chứ không bị xoá dòng nên không trông vào ON DELETE CASCADE.
        savedSearches.deleteByTalentProfileId(profile.getId());
        savedJobs.deleteAll(savedJobs.findByTalentProfileIdOrderByCreatedAtDesc(profile.getId()));
        // Lượt nhận lớp phụ huynh (Phase 2c): dòng TUTOR trỏ tới hồ sơ này; lớp phụ huynh đã chọn gia sư giữ nguyên, chỉ mất liên kết.
        classTakes.deleteByTaker(com.moovpark.moovparkbackend.models.enums.TalentClassTakerType.TUTOR, profile.getId());
        var ownedApplications = applications.findByTalentProfileIdOrderByCreatedAtDesc(profile.getId());
        for (var application : ownedApplications) {
            application.setNote(null);
            application.setRating(null);
            if (!application.getStage().isTerminal()) application.moveTo(ApplicationStage.REJECTED);
            applications.save(application);
        }
        if (!ownedApplications.isEmpty()) {
            var ownedInterviews = interviews.findByJobApplicationIdInOrderByScheduledAtDesc(
                    ownedApplications.stream().map(a -> a.getId()).toList());
            for (var interview : ownedInterviews) {
                interview.setNote(null);
                interview.setHybeliveCode(null);
                interview.setHybeliveDeepLink(null);
                if (interview.getStatus() == InterviewStatus.SCHEDULED || interview.getStatus() == InterviewStatus.LIVE)
                    interview.setStatus(InterviewStatus.CANCELLED);
            }
            interviews.saveAll(ownedInterviews);
        }
        entityManager.createQuery("delete from TalentOtpCode c where c.emailHash = :hash or c.email = :email")
                .setParameter("hash", IdentityBlindIndex.hashOf(profile.getEmail()))
                .setParameter("email", profile.getEmail()).executeUpdate();
        profile.setEmail("deleted-" + UUID.randomUUID() + ERASED_SUFFIX);
        profile.setFullName("Deleted candidate");
        profile.setPhone(null); profile.setHeadline(null); profile.setYearsExp(null);
        profile.setBio(null); profile.setSkills(null); profile.setVideoUrl(null);
        profile.setCountry(null); profile.setProvince(null); profile.setOpenToWork(false);
        profile.setSubjects(null); profile.setGradeLevels(null); profile.setCertificates(null);
        profile.setTeachLatitude(null); profile.setTeachLongitude(null); profile.setTeachRadiusKm(null);
        profile.setTeachOnline(false); profile.setAvailability(null);
        if (profile.getAvatarUrl() != null) files.deleteFile(profile.getAvatarUrl());
        profile.setAvatarUrl(null);
        profile.setPublicProfile(false); profile.setPublicSlug(null); profile.setManagedByPartnerId(null);
        profile.setIdentityVerifiedAt(null); profile.setIdentityVerifiedByUserId(null);
        profiles.saveAndFlush(profile);
    }
}
