package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.PortalRoiAssumptionSet;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PortalRoiAssumptionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

/** UAT 10.5.3: kế toán duyệt bộ giả định ROI để portal bỏ cảnh báo "chờ Finance duyệt". */
@ExtendWith(MockitoExtension.class)
class AdminRoiAssumptionControllerTest {

    @Mock PortalRoiAssumptionRepository repository;
    @InjectMocks AdminRoiAssumptionController controller;

    private static PortalRoiAssumptionSet set(long id, int version, boolean active, LocalDateTime approvedAt) {
        return PortalRoiAssumptionSet.builder().id(id).productLine("MOOVPARK_LICENSING").modelKey("STANDARD").country("VN")
                .currency("VND").version(version).active(active).configJson("{}").approvedAt(approvedAt)
                .createdAt(LocalDateTime.now()).build();
    }

    @Test
    void approveRecordsWhoAndWhenOnce() {
        var s = set(1, 1, true, null);
        when(repository.findById(1L)).thenReturn(Optional.of(s));
        User accountant = User.builder().id(9).username("acc").email("acc@example.test").build();

        var first = controller.approve(1L, accountant).getBody();
        assertThat(first.approvedAt()).isNotNull();
        assertThat(first.approvedBy()).isEqualTo("acc@example.test");

        // Duyệt lần hai bởi người khác không ghi đè dấu vết lần đầu.
        var other = User.builder().id(10).username("adm").email("adm@example.test").build();
        var again = controller.approve(1L, other).getBody();
        assertThat(again.approvedBy()).isEqualTo("acc@example.test");
        verify(repository, org.mockito.Mockito.times(1)).save(any());
    }

    @Test
    void unknownSetIsNotFound() {
        when(repository.findById(7L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> controller.approve(7L, User.builder().id(1).build()))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void listShowsOnlyActiveSetsWithoutConfig() {
        when(repository.findAll()).thenReturn(List.of(set(1, 1, true, null), set(2, 2, false, null)));
        var out = controller.list();
        assertThat(out).hasSize(1);
        assertThat(out.get(0).id()).isEqualTo(1L);
    }
}
