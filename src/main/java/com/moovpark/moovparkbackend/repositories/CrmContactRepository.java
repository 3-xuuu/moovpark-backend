package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

/** Danh sách có lọc đi qua {@link CrmContactSpecs} + {@code findAll(spec, pageable)}. */
public interface CrmContactRepository extends JpaRepository<CrmContact, Integer>, JpaSpecificationExecutor<CrmContact> {

    Optional<CrmContact> findByEmailHash(String emailHash);

    /** Tra khách theo email đúng từng ký tự (sau chuẩn hoá) — email mã hoá nên không tìm theo chuỗi con. */
    default Optional<CrmContact> findByEmail(String email) {
        return findByEmailHash(IdentityBlindIndex.hashOf(email));
    }

    Optional<CrmContact> findBySourceAndSourceRefId(CrmSource source, Integer sourceRefId);
}
