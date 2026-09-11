package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Integer> {

    // ------------------------------------------------------------------
    // username / email da MA HOA (random IV) -> khong so sanh thang cot duoc.
    // Cac method duoi giu NGUYEN ten + chu ky cu (17+ call site khong doi) nhung
    // la default method: tu hash qua IdentityBlindIndex roi goi query hash.
    //
    // Ve "OR cot = :plain" (dinh la du phong cho row chua backfill) THUC TE VO HIEU:
    // Hibernate ap AttributeConverter len ca THAM SO JPQL khi so voi thuoc tinh co
    // @Convert -> :plain bi ma hoa (IV ngau nhien) truoc khi so sanh, khong bao gio
    // khop. Su co prod 2026-09-11: deploy dau chua set pii-index-key -> hash SHA-256
    // khong khoa, sau set khoa -> HMAC lech -> login chet, ve plain khong cuu.
    // Bao ve thuc su nam o PiiIndexBackfill: boot nao cung lay mau kiem tra hash,
    // lech khoa thi tinh lai toan bang. Giu ve plain vi vo hai (va dung o dev khi
    // chua co khoa: converter fail-open tra plaintext).
    // ------------------------------------------------------------------

    @Query("SELECT u FROM User u WHERE u.usernameHash = :hash OR u.username = :plain")
    Optional<User> findByUsernameHashOrPlain(@Param("hash") String hash, @Param("plain") String plain);

    @Query("SELECT u FROM User u WHERE u.emailHash = :hash OR u.email = :plain")
    Optional<User> findByEmailHashOrPlain(@Param("hash") String hash, @Param("plain") String plain);

    @Query("SELECT COUNT(u) > 0 FROM User u WHERE u.usernameHash = :hash OR u.username = :plain")
    boolean existsByUsernameHashOrPlain(@Param("hash") String hash, @Param("plain") String plain);

    @Query("SELECT COUNT(u) > 0 FROM User u WHERE u.emailHash = :hash OR u.email = :plain")
    boolean existsByEmailHashOrPlain(@Param("hash") String hash, @Param("plain") String plain);

    @Query("""
            SELECT u FROM User u
            WHERE u.usernameHash IN :hashes OR u.emailHash IN :hashes
               OR u.username IN :plains OR u.email IN :plains
            """)
    List<User> findByIdentityHashInOrPlainIn(@Param("hashes") Collection<String> hashes,
                                             @Param("plains") Collection<String> plains);

    default Optional<User> findByUsername(String username) {
        if (username == null) return Optional.empty();
        return findByUsernameHashOrPlain(IdentityBlindIndex.hashOf(username), username);
    }

    default Optional<User> findByEmail(String email) {
        if (email == null) return Optional.empty();
        return findByEmailHashOrPlain(IdentityBlindIndex.hashOf(email), email);
    }

    default boolean existsByUsername(String username) {
        return username != null && existsByUsernameHashOrPlain(IdentityBlindIndex.hashOf(username), username);
    }

    default boolean existsByEmail(String email) {
        return email != null && existsByEmailHashOrPlain(IdentityBlindIndex.hashOf(email), email);
    }

    /**
     * Bulk exists-check cho import Excel: thay vi 2 query/dong (existsByUsername +
     * existsByEmail) x hang nghin dong, preload 1 LAN toan bo user co username/email
     * trung khop danh sach email trong file. Ca 2 tham so cung truyen 1 collection
     * (username == email == emailKey o luong tao PH qua import).
     */
    default List<User> findByUsernameInOrEmailIn(Collection<String> usernames, Collection<String> emails) {
        java.util.Set<String> plains = new java.util.HashSet<>();
        if (usernames != null) plains.addAll(usernames);
        if (emails != null) plains.addAll(emails);
        plains.remove(null);
        if (plains.isEmpty()) return List.of();
        return findByIdentityHashInOrPlainIn(IdentityBlindIndex.hashAll(plains), plains);
    }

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
