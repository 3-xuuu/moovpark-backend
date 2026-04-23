package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Parent;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ParentRepository extends JpaRepository<Parent, Integer> {

    // WHY: Đồng bộ hóa kiểu dữ liệu Integer cho userId (JWT Identity).
    Optional<Parent> findByUserId(Integer userId);

    @EntityGraph(attributePaths = {"partner"})
    Optional<Parent> findWithPartnerByUserId(Integer userId);

    Optional<Parent> findByEmail(String email);

    @org.springframework.data.jpa.repository.Query("SELECT p FROM Parent p WHERE p.partnerId = :partnerId OR p.partnerId IN (SELECT sub.id FROM Partner sub WHERE sub.parentId = :partnerId)")
    List<Parent> findByPartnerId(@org.springframework.data.repository.query.Param("partnerId") Integer partnerId);

    List<Parent> findByPartnerIdAndIdIn(Integer partnerId, List<Integer> parentIds);
}
