package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Integer> {

    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    /**
     * Bulk exists-check cho import Excel: thay vi 2 query/dong (existsByUsername +
     * existsByEmail) x hang nghin dong, preload 1 LAN toan bo user co username/email
     * trung khop danh sach email trong file. Ca 2 tham so cung truyen 1 collection
     * (username == email == emailKey o luong tao PH qua import).
     */
    List<User> findByUsernameInOrEmailIn(Collection<String> usernames, Collection<String> emails);

    /**
     * List user theo 1 role cụ thể (vd SYSTEM_ACCOUNTANT) — phục vụ trang quản lý
     * kế toán hệ thống của SYSTEM_ADMIN.
     *
     * WHY JOIN u.roles: roles là @ElementCollection (bảng user_roles). JPQL JOIN
     * trên collection cho phép lọc theo từng phần tử mà không cần native query.
     */
    @Query("SELECT u FROM User u JOIN u.roles r WHERE r = :role ORDER BY u.id DESC")
    List<User> findByRole(@Param("role") UserRole role);
}
