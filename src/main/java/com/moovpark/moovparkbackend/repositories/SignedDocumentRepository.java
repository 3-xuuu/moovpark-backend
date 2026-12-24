package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ContractKind;
import com.moovpark.moovparkbackend.models.SignedDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SignedDocumentRepository extends JpaRepository<SignedDocument, Long> {

    Optional<SignedDocument> findFirstByKindAndSubjectIdOrderByIdDesc(ContractKind kind, Long subjectId);

    Optional<SignedDocument> findByEnvelopeId(String envelopeId);

    boolean existsByKindAndSubjectId(ContractKind kind, Long subjectId);
}
