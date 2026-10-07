package com.moovpark.moovparkbackend;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Khoá số câu SQL của các mẫu nạp dữ liệu từng gây N+1 ẩn ở tầng mapping
 * (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §1.1, §2).
 *
 * <p>Trước khi sửa (đo 2026-10-06): 10 partner = 11 câu ({@code tenant_settings} cho từng
 * partner, do {@code Partner.tenantSetting} là OneToOne phía inverse); 10 user = 11 câu
 * ({@code user_roles} cho từng user, do {@code User.roles} EAGER). Test đỏ = có ai đó map ngược
 * lại TenantSetting vào Partner, hoặc gỡ {@code default_batch_fetch_size}.</p>
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("test")
@Transactional
class PersistenceQueryCountIT {

    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    @Autowired PartnerRepository partnerRepository;
    @Autowired UserRepository userRepository;
    @Autowired StaffRepository staffRepository;

    private int rootId;
    private final List<Integer> childIds = new ArrayList<>();
    private final List<Integer> userIds = new ArrayList<>();
    private Statistics stats;

    @BeforeEach
    void seed() {
        rootId = insertPartner("COMPLEX", null);
        for (int i = 0; i < 10; i++) {
            int child = insertPartner("PARTNER", rootId);
            childIds.add(child);
            // Nửa có dòng tenant_settings, nửa không — partner không có dòng từng làm query lặp theo từng dòng.
            if (i % 2 == 0) jdbc.update("INSERT INTO tenant_settings (partner_id) VALUES (?)", child);
        }
        for (int i = 0; i < 10; i++) {
            User u = User.builder().username("qc" + i + "@example.test").password("x")
                    .email("qc" + i + "@example.test").roles(Set.of(UserRole.RECEPTION)).build();
            userIds.add(userRepository.save(u).getId());
        }
        for (int i = 0; i < 10; i++) {
            // 5 staff ở root (không có tenant_settings), 5 ở chi nhánh có tenant_settings.
            int partnerId = i < 5 ? rootId : childIds.get(0);
            jdbc.update("INSERT INTO staffs (partner_id, user_id, role, is_active) VALUES (?, ?, 'RECEPTION', true)",
                    partnerId, userIds.get(i));
        }
        em.flush();
        em.clear();
        stats = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        stats.clear();
    }

    @Test
    @DisplayName("Nạp danh sách partner: 1 câu, không kèm tenant_settings cho từng partner")
    void partnerList_doesNotLoadTenantSettingsPerRow() {
        List<Partner> children = partnerRepository.findByParentId(rootId);

        assertThat(children).hasSize(10);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Nạp 1 partner theo id: 1 câu")
    void partnerById_isOneStatement() {
        assertThat(partnerRepository.findById(rootId)).isPresent();
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Nạp nhiều user bằng query: roles nạp theo lô, không 1 câu/user")
    void userList_loadsRolesInOneBatch() {
        List<User> users = userRepository.findAllById(userIds);

        assertThat(users).hasSize(10);
        assertThat(users).allSatisfy(u -> assertThat(u.getRoles()).containsExactly(UserRole.RECEPTION));
        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(2);
    }

    @Test
    @DisplayName("Staff JOIN FETCH user + partner: số câu không tăng theo số dòng")
    void staffWithUser_doesNotScaleWithRows() {
        List<Staff> staffs = staffRepository.findWithUserByPartnerIdAndRole(rootId, StaffRole.RECEPTION);

        assertThat(staffs).hasSize(10);
        assertThat(staffs).allSatisfy(s -> assertThat(s.getUser().getRoles()).isNotEmpty());
        // 1 câu chính + 1 câu roles theo lô.
        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(2);
    }

    private int insertPartner(String type, Integer parentId) {
        return jdbc.queryForObject(
                "INSERT INTO partners (name, partner_type, parent_id, is_verified, operated_by) VALUES (?, ?, ?, false, 'ROOT') RETURNING id",
                Integer.class, "QC " + type, type, parentId);
    }
}
