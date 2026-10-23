package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.ClassCancellationChoice.Option;
import com.moovpark.moovparkbackend.services.ClassCancellationChoiceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.List;

@RestController @RequiredArgsConstructor
public class ClassCancellationChoiceController {
    private final ClassCancellationChoiceService choices;
    public record ChoiceRequest(@NotNull Option choice,Integer destinationClassId,@NotBlank @Size(min=64,max=64) String quoteHash) {}
    public record RefundRequest(@NotBlank @Size(max=200) String externalRef,@NotNull @DecimalMin("0") BigDecimal amount) {}

    @GetMapping("/api/app/students/{studentId}/class-cancellations")
    @PreAuthorize("hasRole('PARENT')")
    public List<ClassCancellationChoiceService.Decision> list(@PathVariable Integer studentId,@AuthenticationPrincipal User user) {
        return choices.list(studentId,user);
    }
    @GetMapping("/api/app/students/{studentId}/class-cancellations/{classId}/options")
    @PreAuthorize("hasRole('PARENT')")
    public List<ClassCancellationChoiceService.ClassOption> options(@PathVariable Integer studentId,@PathVariable Integer classId,
            @AuthenticationPrincipal User user) {
        return choices.options(studentId,classId,user);
    }
    @GetMapping("/api/app/students/{studentId}/class-cancellations/{classId}/preview")
    @PreAuthorize("hasRole('PARENT')")
    public ClassCancellationChoiceService.Quote preview(@PathVariable Integer studentId,@PathVariable Integer classId,
            @RequestParam Option choice,@RequestParam(required=false) Integer destinationClassId,@AuthenticationPrincipal User user) {
        return choices.preview(studentId,classId,choice,destinationClassId,user);
    }
    @PostMapping("/api/app/students/{studentId}/class-cancellations/{classId}/choice")
    @PreAuthorize("hasRole('PARENT')")
    public ClassCancellationChoiceService.Decision choose(@PathVariable Integer studentId,@PathVariable Integer classId,
            @Valid @RequestBody ChoiceRequest request,@AuthenticationPrincipal User user) {
        return choices.choose(studentId,classId,request.choice(),request.destinationClassId(),request.quoteHash(),user);
    }
    @GetMapping("/api/partner/enrollments/class-cancellations/{classId}/choices")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')")
    public List<ClassCancellationChoiceService.Decision> staffList(@PathVariable Integer classId,@AuthenticationPrincipal User user) {
        return choices.staffList(classId,user);
    }
    @PostMapping("/api/partner/enrollments/class-cancellations/{classId}/students/{studentId}/refund")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    public ClassCancellationChoiceService.Decision refund(@PathVariable Integer studentId,@PathVariable Integer classId,
            @Valid @RequestBody RefundRequest request,@AuthenticationPrincipal User user) {
        return choices.recordRefund(studentId,classId,request.externalRef(),request.amount(),user);
    }
}
