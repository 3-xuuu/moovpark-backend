package com.moovpark.moovparkbackend.services.impl;

import static org.assertj.core.api.Assertions.assertThat;

import com.moovpark.moovparkbackend.assessment.LayoutDocument.Signer;
import com.moovpark.moovparkbackend.assessment.ReportSignature;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Ô ký trên PDF nhận đúng chữ ký điện tử: giáo viên ← chữ ký nộp, học vụ/giám đốc ← chữ ký duyệt cuối, phụ huynh ← trống. */
class ReportLayoutSignerRoleTest {

    private static final LocalDateTime AT = LocalDateTime.of(2026, 10, 17, 15, 0);
    private static final ReportSignature TEACHER = new ReportSignature(1, "Cô Hoa", "TEACHER", "SUBMIT", 0, AT, null);
    private static final ReportSignature STEP1 = new ReportSignature(2, "Học vụ A", "ACADEMIC", "APPROVE", 1, AT.plusHours(1), null);
    private static final ReportSignature STEP2 = new ReportSignature(3, "Giám đốc B", "OWNER", "APPROVE", 2, AT.plusHours(2), null);
    private static final List<ReportSignature> CHAIN = List.of(TEACHER, STEP1, STEP2);

    private static Signer signer(String viTitle, String role) {
        return new Signer(Map.of("vi", viTitle), null, null, role);
    }

    @Test
    void explicitRoleWinsOverTitle() {
        assertThat(ReportLayoutPdfService.electronicSignatureFor(signer("Phụ huynh", "TEACHER"), CHAIN)).isEqualTo(TEACHER);
        assertThat(ReportLayoutPdfService.electronicSignatureFor(signer("Giáo viên", "NONE"), CHAIN)).isNull();
    }

    @Test
    void roleIsInferredFromTitleForLegacyLayouts() {
        assertThat(ReportLayoutPdfService.electronicSignatureFor(signer("Giáo viên", null), CHAIN)).isEqualTo(TEACHER);
        assertThat(ReportLayoutPdfService.electronicSignatureFor(signer("Học vụ", null), CHAIN)).isEqualTo(STEP2);
        assertThat(ReportLayoutPdfService.electronicSignatureFor(signer("Giám đốc", null), CHAIN)).isEqualTo(STEP2);
        assertThat(ReportLayoutPdfService.electronicSignatureFor(signer("Phụ huynh", null), CHAIN)).isNull();
        assertThat(ReportLayoutPdfService.electronicSignatureFor(signer("Ghi chú", null), CHAIN)).isNull();
    }

    @Test
    void untitledBoxIsTheApproverBox() {
        assertThat(ReportLayoutPdfService.electronicSignatureFor(new Signer(null, null), CHAIN)).isEqualTo(STEP2);
        assertThat(ReportLayoutPdfService.electronicSignatureFor(new Signer(Map.of("vi", " "), null), CHAIN)).isEqualTo(STEP2);
    }

    @Test
    void unsignedStepLeavesTheBoxEmpty() {
        assertThat(ReportLayoutPdfService.electronicSignatureFor(signer("Giáo viên", null), List.of())).isNull();
        assertThat(ReportLayoutPdfService.electronicSignatureFor(signer("Giám đốc", null), List.of(TEACHER))).isNull();
    }
}
