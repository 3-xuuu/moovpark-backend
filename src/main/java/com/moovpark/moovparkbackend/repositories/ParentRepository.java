package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Parent;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ParentRepository extends JpaRepository<Parent, Integer> {

    // LINQ: Parents.FirstOrDefault(p => p.UserId == userId)
    Optional<Parent> findByUserId(String userId);

    // LINQ: Parents.Include(p => p.Partner).FirstOrDefault(p => p.UserId == userId)
    @EntityGraph(attributePaths = {"partner"})
    Optional<Parent> findWithPartnerByUserId(String userId);

    // LINQ: Parents.FirstOrDefault(s => s.Email == email)
    Optional<Parent> findByEmail(String email);

    // LINQ: Parents.Where(p => p.Partner.CenterId == centerId)
    List<Parent> findByPartner_Center_Id(Integer centerId);

    @Query("SELECT p.id FROM Partner p WHERE p.center.id = :centerId")
    List<Integer> findIdsByCenterId(@Param("centerId") Integer centerId);

    List<Parent> findByPartnerId(Integer partnerId);

    List<Parent> findByPartnerIdAndIdIn(Integer partnerId, List<Integer> parentIds);
}
