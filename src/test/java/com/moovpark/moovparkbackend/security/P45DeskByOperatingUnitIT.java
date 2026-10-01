package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.ChatMembershipService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * P4.5 (docs/ROLE_FUNCTION_MAP.md §11.7) — hàng đợi chat "Nhà trường" theo ĐVVH của người hỏi:
 * lễ tân chi nhánh chỉ thấy phụ huynh của chi nhánh mình; lễ tân trụ sở thấy đơn vị trực thuộc
 * nhưng không thấy khách của chi nhánh nhượng quyền; chủ trường thấy hết.
 */
class P45DeskByOperatingUnitIT extends RoleAuditTestSupport {

    @Autowired ChatMembershipService membership;

    @Test
    @DisplayName("P4.5c: phụ huynh có con ở chi nhánh A — lễ tân A và trụ sở thấy, lễ tân B không")
    void deskFollowsTheChildsHomeBranch() {
        Partner center = rootCenter("P45c");
        Partner a = branchOf(center, "A");
        Partner b = branchOf(center, "B");
        User parent = parentWithChildAt(center, a);
        String room = ChatMembershipService.deskRoom(center.getId(), parent.getId());

        assertThat(membership.isRoomMember(parent.getId(), room)).isTrue();
        assertThat(membership.isRoomMember(staffOf(a, StaffRole.RECEPTION).getId(), room)).isTrue();
        assertThat(membership.isRoomMember(staffOf(center, StaffRole.RECEPTION).getId(), room)).isTrue();
        assertThat(membership.isRoomMember(ownerUserOf(center).getId(), room)).isTrue();
        assertThat(membership.isRoomMember(staffOf(b, StaffRole.RECEPTION).getId(), room))
                .as("Lễ tân chi nhánh B không phụ trách phụ huynh của A").isFalse();
        assertThat(membership.isRoomMember(ownerUserOf(a).getId(), room))
                .as("Chủ chi nhánh A trả lời khách của mình").isTrue();
    }

    @Test
    @DisplayName("P4.5d: khách của chi nhánh nhượng quyền — lễ tân trụ sở không thấy, chủ trường vẫn thấy")
    void franchiseCustomersStayWithTheFranchise() {
        Partner center = rootCenter("P45d");
        Partner franchise = branchOf(center, "franchise");
        franchise.setOperatedBy(OperatedBy.THIRD_PARTY);
        partnerRepository.save(franchise);
        User parent = parentWithChildAt(center, franchise);
        String room = ChatMembershipService.deskRoom(center.getId(), parent.getId());

        assertThat(membership.isRoomMember(staffOf(franchise, StaffRole.RECEPTION).getId(), room)).isTrue();
        assertThat(membership.isRoomMember(staffOf(center, StaffRole.RECEPTION).getId(), room)).isFalse();
        assertThat(membership.isRoomMember(ownerUserOf(center).getId(), room)).isTrue();
    }

    @Test
    @DisplayName("P4.5e: phụ huynh chưa có con gắn chi nhánh — về trụ sở, lễ tân chi nhánh không thấy")
    void askerWithoutHomeGoesToHeadquarters() {
        Partner center = rootCenter("P45e");
        Partner a = branchOf(center, "A");
        User parent = parentOf(center);
        String room = ChatMembershipService.deskRoom(center.getId(), parent.getId());

        assertThat(membership.deskUnitsOf(parent.getId(), center.getId())).containsExactly(center.getId());
        assertThat(membership.isRoomMember(staffOf(center, StaffRole.RECEPTION).getId(), room)).isTrue();
        assertThat(membership.isRoomMember(staffOf(a, StaffRole.RECEPTION).getId(), room)).isFalse();
    }

    private User parentWithChildAt(Partner root, Partner home) {
        User parentUser = parentOf(root);
        Integer parentId = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId()))
                .map(Parent::getId).findFirst().orElseThrow();
        Student child = studentOf(root, parentId);
        child.setBranchId(home.getId());
        studentRepository.save(child);
        return parentUser;
    }
}
