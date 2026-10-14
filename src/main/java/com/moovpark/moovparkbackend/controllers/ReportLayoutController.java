package com.moovpark.moovparkbackend.controllers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.ReportLayoutRequests.LayoutRequest;
import com.moovpark.moovparkbackend.dto.request.ReportLayoutRequests.PreviewRequest;
import com.moovpark.moovparkbackend.dto.response.ReportLayoutResponses.LayoutDto;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.ReportLayout;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContext.Persona;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.ReportLayoutService;
import com.moovpark.moovparkbackend.services.impl.ReportLayoutPdfService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Layout học bạ dạng khối (docs/HOC_BA_DIEN_TU_PLAN.md §3.7f). Thuộc trung tâm mẹ: nhân sự học vụ đọc, chỉ trung tâm mẹ (chủ + học vụ)
 * soạn và công bố. Trung tâm lấy từ token.
 */
@RestController
@RequestMapping("/api/report-layouts")
@RequiredArgsConstructor
@Tag(name = "Report layouts", description = "Block-based layouts for printed report cards")
public class ReportLayoutController {

    private static final String READERS = "hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')";
    private static final String WRITERS = "hasAnyRole('CENTER','COMPLEX','ACADEMIC')";

    private final ReportLayoutService layoutService;
    private final ReportLayoutPdfService pdfService;
    private final CallerContextService callerContextService;
    private final PartnerRepository partnerRepository;
    private final ObjectMapper mapper = new ObjectMapper();

    @PreAuthorize(READERS)
    @Operation(summary = "[WEB] Every version of the center's report layouts")
    @GetMapping
    public List<LayoutDto> list(@AuthenticationPrincipal User user) {
        return layoutService.list(root(user)).stream().map(this::dto).toList();
    }

    @PreAuthorize(READERS)
    @Operation(summary = "[WEB] A starting layout with the usual blocks")
    @GetMapping("/default")
    public Object defaultLayout() {
        return layoutService.defaultLayout();
    }

    @PreAuthorize(READERS)
    @Operation(summary = "[WEB] One layout version")
    @GetMapping("/{id}")
    public LayoutDto get(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return dto(layoutService.get(root(user), id));
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Create a draft layout")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LayoutDto create(@Valid @RequestBody LayoutRequest request, @AuthenticationPrincipal User user) {
        return dto(layoutService.create(headOffice(user).rootId(), user.getId(), request.name(), request.layout(), request.scope(), request.scopeId()));
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Edit a draft layout")
    @PutMapping("/{id}")
    public LayoutDto update(@PathVariable Integer id, @Valid @RequestBody LayoutRequest request, @AuthenticationPrincipal User user) {
        return dto(layoutService.update(headOffice(user).rootId(), id, request.name(), request.layout()));
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Publish a draft: it becomes immutable and replaces the layout in use")
    @PostMapping("/{id}/publish")
    public LayoutDto publish(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return dto(layoutService.publish(headOffice(user).rootId(), user.getId(), id));
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Start a new draft version from an existing layout")
    @PostMapping("/{id}/new-version")
    @ResponseStatus(HttpStatus.CREATED)
    public LayoutDto newVersion(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return dto(layoutService.newVersion(headOffice(user).rootId(), user.getId(), id));
    }

    @PreAuthorize(READERS)
    @Operation(summary = "[WEB] Validate a layout and render it with sample data as PDF (nothing is saved)")
    @PostMapping("/preview")
    public ResponseEntity<byte[]> preview(@Valid @RequestBody PreviewRequest request, @RequestParam(required = false) String lang,
                                          @AuthenticationPrincipal User user) {
        Integer rootId = root(user);
        var doc = layoutService.parseAndValidate(request.layout());
        String center = partnerRepository.findById(rootId).map(p -> p.getName()).orElse(null);
        byte[] pdf = pdfService.render(doc, layoutService.sampleData(center, lang), lang);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"layout-preview.pdf\"").body(pdf);
    }

    private LayoutDto dto(ReportLayout l) {
        try {
            return new LayoutDto(l.getId(), l.getLineageId(), l.getVersion(), l.getStatus(), l.getScope(), l.getScopeId(), l.getName(),
                    mapper.readTree(l.getLayout()), l.getPublishedAt(), l.getCreatedAt());
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Stored layout is not valid JSON: " + l.getId(), ex);
        }
    }

    private Integer root(User user) {
        return callerContextService.templateScope(callerContextService.resolve(user)).rootTenantId();
    }

    private CallerContext headOffice(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (ctx.persona() != Persona.ROOT_OWNER && ctx.persona() != Persona.ROOT_STAFF) {
            throw new ForbiddenException("Only the head office of the center can change report layouts.");
        }
        return ctx;
    }
}
