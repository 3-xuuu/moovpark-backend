package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CampaignFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ContactFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.AssignOwner;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.SavedFilter;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Bộ lọc duy nhất {@code CrmContactSpecs#fromFilter}: danh sách, bộ lọc đã lưu và chiến dịch phải chọn cùng một tập
 * khách cho cùng một bộ lọc.
 */
@SpringBootTest
@ActiveProfiles("test")
class CrmContactFilterIT {

    @Autowired CrmContactService contactService;
    @Autowired CrmTemplateService templateService;
    @Autowired CrmCampaignService campaignService;
    @Autowired CrmContactRepository contactRepository;
    @Autowired UserRepository userRepository;

    private static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private CrmContact contact(String group, String province) {
        var d = contactService.create(new CreateContact("flt-" + uid() + "@example.com", "TT " + uid(), "Lan", null,
                province, "VN", "test"));
        contactService.setTags(d.id(), Set.of(group));
        return contactRepository.findById(d.id()).orElseThrow();
    }

    private Set<Integer> ids(ContactFilter f, Integer viewer) {
        return contactService.search(f, viewer, 0, 100).items().stream()
                .map(com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactSummary::id).collect(Collectors.toSet());
    }

    @Test
    @DisplayName("Cùng một bộ lọc: số khách ở danh sách bằng số khách 'khớp' ở xem trước chiến dịch, với mọi trường lọc của chiến dịch")
    void listAndCampaignPreviewAgree() {
        String g = "g" + uid();
        String province = "Tinh" + uid();
        CrmContact a = contact(g, province);
        CrmContact b = contact(g, province);
        CrmContact c = contact(g, province + "-khac");
        contactService.changeStage(a.getId(), new com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeStage(CrmStage.DEMO, null), 1);
        CrmContact stale = contactRepository.findById(b.getId()).orElseThrow();
        stale.setLastActivityAt(LocalDateTime.now().minusDays(30));
        stale.setScore(60);
        contactRepository.save(stale);
        Integer templateId = templateService.create(new SaveTemplate("Flt " + uid(), CrmTemplateKind.CAMPAIGN, "S", "B"), 1).id();

        CampaignFilter[] filters = {
                new CampaignFilter(null, null, null, null, null, g, null),
                new CampaignFilter(CrmStage.DEMO, null, null, null, null, g, null),
                new CampaignFilter(null, CrmSource.MANUAL, province, null, null, g, null),
                new CampaignFilter(null, null, province.toUpperCase(), 50, null, g, null),
                new CampaignFilter(null, null, null, null, 7, g, null),
                new CampaignFilter(null, null, null, null, null, g, "tt"),
        };
        for (CampaignFilter f : filters) {
            long inList = contactService.search(f.toContactFilter(), null, 0, 100).total();
            int inPreview = campaignService.preview(new PreviewCampaign(templateId, f)).matching();
            assertEquals(inList, inPreview, "bộ lọc " + f);
        }
        assertEquals(Set.of(a.getId(), b.getId(), c.getId()), ids(filters[0].toContactFilter(), null));
        assertEquals(Set.of(a.getId()), ids(filters[1].toContactFilter(), null));
        assertEquals(Set.of(b.getId()), ids(filters[3].toContactFilter(), null), "tỉnh khớp một phần không phân biệt hoa thường, điểm ≥ 50");
        assertEquals(Set.of(b.getId()), ids(filters[4].toContactFilter(), null), "chỉ b im lặng quá 7 ngày");
    }

    @Test
    @DisplayName("'mine' dùng người gọi, 'unassigned' lấy khách chưa gán; mine mà không biết người gọi là 400")
    void mineAndUnassigned() {
        String g = "g" + uid();
        User sales = userRepository.save(User.builder().username("flt-" + uid() + "@test.local").email("flt-" + uid() + "@test.local")
                .password("{noop}x").fullName("sales").isActive(true).roles(Set.of(UserRole.SYSTEM_SALES)).build());
        CrmContact mine = contact(g, "Hà Nội");
        CrmContact other = contact(g, "Hà Nội");
        contactService.assignOwner(mine.getId(), new AssignOwner(sales.getId()));

        ContactFilter byTag = new ContactFilter(null, null, null, null, null, null, null, null, null, g);
        assertEquals(Set.of(mine.getId()), ids(new ContactFilter(null, null, null, null, true, null, null, null, null, g), sales.getId()));
        assertEquals(Set.of(other.getId()), ids(new ContactFilter(null, null, null, null, null, true, null, null, null, g), sales.getId()));
        assertEquals(Set.of(mine.getId()), ids(new ContactFilter(null, null, null, sales.getId(), null, null, null, null, null, g), null));
        assertEquals(2, ids(byTag, null).size());
        assertEquals("CRM_FILTER_INVALID", assertThrows(BusinessException.class,
                () -> ids(new ContactFilter(null, null, null, null, true, null, null, null, null, g), null)).getErrorCode());
    }

    @Test
    @DisplayName("Giá trị âm của minScore / silentDays bị từ chối với CRM_FILTER_INVALID")
    void negativeValuesAreRejected() {
        for (ContactFilter bad : new ContactFilter[]{
                new ContactFilter(null, null, null, null, null, null, null, -1, null, null),
                new ContactFilter(null, null, null, null, null, null, null, null, -5, null)}) {
            assertEquals("CRM_FILTER_INVALID", assertThrows(BusinessException.class, () -> ids(bad, null)).getErrorCode());
        }
    }

    @Test
    @DisplayName("Bộ lọc đã lưu đời cũ có silent=true được hiểu là im lặng 7 ngày và chọn đúng cùng tập khách")
    void legacySilentFlagMeansSevenDays() {
        String g = "g" + uid();
        CrmContact fresh = contact(g, "Hà Nội");
        CrmContact quiet = contact(g, "Hà Nội");
        CrmContact stored = contactRepository.findById(quiet.getId()).orElseThrow();
        stored.setLastActivityAt(LocalDateTime.now().minusDays(10));
        contactRepository.save(stored);

        ContactFilter legacy = new SavedFilter(null, null, null, null, g, null, null, true).toContactFilter();

        assertEquals(7, legacy.silentDays());
        assertEquals(Set.of(quiet.getId()), ids(legacy, null));
        assertEquals(Set.of(fresh.getId(), quiet.getId()),
                ids(new SavedFilter(null, null, null, null, g, null, null, false).toContactFilter(), null));
    }

    @Test
    @DisplayName("Gõ nguyên một email: là một điều kiện như các điều kiện khác, vẫn kết hợp với giai đoạn; danh sách và chiến dịch cùng kết quả")
    void exactEmailCombinesWithOtherFilters() {
        String g = "g" + uid();
        CrmContact c = contact(g, "Hà Nội");
        String email = c.getEmail();
        Integer templateId = templateService.create(new SaveTemplate("Em " + uid(), CrmTemplateKind.CAMPAIGN, "S", "B"), 1).id();

        assertEquals(Set.of(c.getId()), ids(new ContactFilter(email, null, null, null, null, null, null, null, null, null), null));
        assertEquals(Set.of(c.getId()), ids(new ContactFilter(email.toUpperCase(), null, null, null, null, null, null, null, null, null), null),
                "email không phân biệt hoa thường");
        assertEquals(Set.of(), ids(new ContactFilter(email, CrmStage.WON, null, null, null, null, null, null, null, null), null),
                "email khớp nhưng khách không ở giai đoạn WON nên không được trả về");
        assertEquals(Set.of(), ids(new ContactFilter(email, null, null, null, true, null, null, null, null, null), 999_999),
                "email khớp nhưng khách không phải của người gọi");

        var matching = new CampaignFilter(null, null, null, null, null, null, email);
        assertEquals(contactService.search(matching.toContactFilter(), null, 0, 100).total(),
                campaignService.preview(new PreviewCampaign(templateId, matching)).matching(),
                "xem trước chiến dịch và danh sách cùng một tập khách");
        var notWon = new CampaignFilter(CrmStage.WON, null, null, null, null, null, email);
        assertEquals(0, campaignService.preview(new PreviewCampaign(templateId, notWon)).matching());
    }
}
