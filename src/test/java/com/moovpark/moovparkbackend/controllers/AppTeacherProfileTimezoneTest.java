package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.TeacherService;
import com.moovpark.moovparkbackend.services.TenantClock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/** TC-I-12: teacher web tính "hôm nay" theo múi giờ của TRUNG TÂM, nên profile phải trả `timezone`. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AppTeacherProfileTimezoneTest {

    @Mock TeacherService teacherService;
    @Mock UserRepository userRepository;
    @Mock TenantClock tenantClock;
    @InjectMocks AppTeacherController controller;

    @Test
    @SuppressWarnings("unchecked")
    void profileCarriesTheTenantTimezone() {
        User user = User.builder().id(7).username("t@example.test").password("x").build();
        Teacher teacher = new Teacher();
        teacher.setId(42);
        teacher.setUserId(7);
        teacher.setRootTenantId(56);
        when(userRepository.findByUsername("t@example.test")).thenReturn(Optional.of(user));
        when(teacherService.findWithCertificatesByUserId(7)).thenReturn(Optional.of(teacher));
        when(tenantClock.zoneOf(56)).thenReturn(ZoneId.of("Asia/Ho_Chi_Minh"));

        var res = controller.getTeacherByUsername("t@example.test", user);

        assertThat(((Map<String, Object>) res.getBody())).containsEntry("timezone", "Asia/Ho_Chi_Minh");
    }
}
