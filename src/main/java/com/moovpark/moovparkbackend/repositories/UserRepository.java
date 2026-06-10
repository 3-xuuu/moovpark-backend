package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Integer> {

    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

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
