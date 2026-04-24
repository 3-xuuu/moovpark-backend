package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.ConsultationRequests.CreateConsultationRequest;
import com.moovpark.moovparkbackend.dto.request.ConsultationRequests.UpdateConsultationStatusRequest;
import com.moovpark.moovparkbackend.dto.response.ConsultationResponses.ConsultationResponse;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Consultation;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.ConsultationStatus;
import com.moovpark.moovparkbackend.repositories.ConsultationRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.ConsultationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ConsultationServiceImpl implements ConsultationService {

    private final ConsultationRepository repository;
    private final PartnerRepository partnerRepository;

    @Override
    @Transactional
    public void submitConsultation(String slug, CreateConsultationRequest request) {
        Partner partner = partnerRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found with slug " + slug));

        Consultation entity = Consultation.builder()
                .partnerId(partner.getId())
                .name(request.name())
                .phone(request.phone())
                .email(request.email())
                .checkInDate(request.checkInDate())
                .interests(request.interests())
                .notes(request.notes())
                .source(request.source())
                .status(ConsultationStatus.PENDING)
                .build();

        repository.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ConsultationResponse> getConsultations(int partnerId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<Consultation> pageResult = repository.findAllByPartnerId(partnerId, pageable);

        Page<ConsultationResponse> dtoPage = pageResult.map(c -> ConsultationResponse.builder()
                .id(c.getId())
                .name(c.getName())
                .phone(c.getPhone())
                .email(c.getEmail())
                .checkInDate(c.getCheckInDate())
                .interests(c.getInterests())
                .notes(c.getNotes())
                .source(c.getSource())
                .status(c.getStatus().name())
                .createdAt(c.getCreatedAt() != null ? c.getCreatedAt().toString() : null)
                .build());

        return dtoPage;
    }

    @Override
    @Transactional
    public void updateConsultationStatus(Integer id, int partnerId, UpdateConsultationStatusRequest request) {
        Consultation consultation = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found"));

        if (consultation.getPartnerId() != partnerId) {
            throw new BusinessException("You do not have permission to update this consultation");
        }

        consultation.setStatus(ConsultationStatus.valueOf(request.status()));
        repository.save(consultation);
    }
}
