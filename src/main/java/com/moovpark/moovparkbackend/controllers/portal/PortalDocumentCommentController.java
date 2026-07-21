package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.dto.request.portal.DocumentCommentRequest;
import com.moovpark.moovparkbackend.dto.response.portal.DocumentCommentResponse;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.PortalDocumentComment;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.PortalDocumentCommentRepository;
import com.moovpark.moovparkbackend.services.portal.PortalNotificationEvent;
import com.moovpark.moovparkbackend.services.portal.PortalNotificationType;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/** Deal Room MVP — bình luận theo điều khoản (mục 5.3 kế hoạch portal). */
@RestController
@RequestMapping("/api/portal/documents/{type}/comments")
@RequiredArgsConstructor
public class PortalDocumentCommentController {

    private final InvestmentRepository investmentRepository;
    private final PortalDocumentCommentRepository commentRepository;
    private final ApplicationEventPublisher eventPublisher;

    private static final Set<String> ALLOWED_TYPES = Set.of("nda", "terms", "contract");

    private Investment getCurrentInvestor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth.getName();
        return investmentRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Investor not found"));
    }

    @GetMapping
    public ResponseEntity<?> list(@PathVariable String type) {
        if (!ALLOWED_TYPES.contains(type)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        Investment investor = getCurrentInvestor();
        List<PortalDocumentComment> comments =
                commentRepository.findByInvestmentIdAndDocumentTypeOrderByCreatedAtAsc(investor.getId(), type);

        List<DocumentCommentResponse> response = comments.stream()
                .map(c -> new DocumentCommentResponse(c.getId(), c.getClauseRef(), c.getBody(), c.getAuthorType(), c.isResolved(), c.getCreatedAt()))
                .toList();
        return ResponseEntity.ok(response);
    }

    @PostMapping
    public ResponseEntity<?> create(@PathVariable String type, @Valid @RequestBody DocumentCommentRequest request) {
        if (!ALLOWED_TYPES.contains(type)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        Investment investor = getCurrentInvestor();

        PortalDocumentComment comment = PortalDocumentComment.builder()
                .investmentId(investor.getId())
                .documentType(type)
                .clauseRef(request.clauseRef())
                .body(request.body())
                .authorType("PARTNER")
                .resolved(false)
                .createdAt(LocalDateTime.now())
                .build();
        comment = commentRepository.save(comment);

        eventPublisher.publishEvent(new PortalNotificationEvent(
                investor.getId(), PortalNotificationType.CLAUSE_COMMENT_FROM_INVESTOR,
                java.util.Map.of("documentType", type,
                        "clauseRef", request.clauseRef() != null ? request.clauseRef() : "",
                        "body", request.body() != null ? request.body() : "")));

        return ResponseEntity.ok(new DocumentCommentResponse(
                comment.getId(), comment.getClauseRef(), comment.getBody(), comment.getAuthorType(), comment.isResolved(), comment.getCreatedAt()));
    }
}
