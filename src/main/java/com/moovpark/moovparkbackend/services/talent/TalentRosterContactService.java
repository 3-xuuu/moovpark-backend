package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.dto.request.TalentRosterRequests.ContactCentre;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Liên hệ gia sư đăng hộ: người xem trang công khai gửi lời nhắn cho TRUNG TÂM đại diện (miễn phí, không Credits). Hệ thống
 * không bao giờ gửi SĐT / email gia sư cho ai ở luồng này; trung tâm tự quyết chuyển lời nhắn cho gia sư. Thư tới email trung tâm
 * với Reply-To là email người gửi. Chống lạm dụng ở controller: Turnstile + honeypot + hạn mức theo IP và theo (IP, gia sư).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentRosterContactService {

    public static final String NOT_REPRESENTED = "TALENT_TUTOR_NOT_REPRESENTED";

    private final TalentPublicTutorService tutors;
    private final TalentRosterDirectory directory;
    private final EmailService emailService;

    @Transactional(readOnly = true)
    public void send(String tutorSlug, ContactCentre request) {
        TalentProfile profile = tutors.findVisible(tutorSlug);
        List<Partner> centres = directory.representingPartners(profile.getId());
        if (centres.isEmpty()) {
            throw new BusinessException(NOT_REPRESENTED, "This tutor is not represented by a centre.");
        }
        Partner centre = request.centreSlug() == null || request.centreSlug().isBlank() ? centres.get(0)
                : centres.stream().filter(c -> request.centreSlug().equals(c.getSlug())).findFirst()
                        .orElseThrow(() -> new ResourceNotFoundException("Centre not found."));
        if (centre.getEmail() == null || centre.getEmail().isBlank()) {
            throw new BusinessException(NOT_REPRESENTED, "This centre cannot receive messages right now.");
        }
        String tutor = TalentTutorNames.display(profile.getFullName());
        String body = EmailLayout.p("Có người muốn liên hệ gia sư <strong>" + EmailLayout.esc(tutor)
                        + "</strong> mà trung tâm bạn đang đăng hộ trên MoovPark Talent.")
                + EmailLayout.table("Người gửi", EmailLayout.esc(request.senderName()),
                        "Email", EmailLayout.esc(request.senderEmail()),
                        "Số điện thoại", EmailLayout.esc(request.senderPhone() == null || request.senderPhone().isBlank() ? "—" : request.senderPhone()),
                        "Lời nhắn", EmailLayout.esc(request.message()).replace("\n", "<br>"))
                + EmailLayout.small("Bấm Trả lời để liên hệ trực tiếp người gửi. MoovPark không gửi số điện thoại hay email của gia sư "
                        + "cho người xem trang; bạn là đầu mối liên hệ.");
        emailService.sendEmail(centre.getEmail(), "Liên hệ gia sư " + tutor + " qua MoovPark Talent",
                EmailLayout.wrap("Có người muốn liên hệ gia sư của bạn", body), request.senderEmail());
        log.info("Roster contact form: centre={}, profile={}", centre.getId(), profile.getId());
    }
}
