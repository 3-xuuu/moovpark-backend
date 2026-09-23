package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.response.MoovPassResponses;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.services.MoovPassService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * ROLE-AUDIT P1-13 (Đợt E MỤC 4, 23/09/2026) — {@code GET /api/moovpass/scan-dashboard}
 * trước đây chỉ chặn CROSS-TENANT (đúng tenant thì qua), không giới hạn "GATE_SCANNER
 * chỉ thấy scan CỦA CHÍNH MÌNH" trong CÙNG tenant. Response trả cả danh sách vé quét gần
 * đây kèm TÊN nhân viên đã quét ({@code ScannedTicketDto.staffName}) — GATE_SCANNER bỏ
 * trống {@code staffId} (hoặc cố tình truyền {@code staffId} của đồng nghiệp) thấy được
 * hoạt động quét của NGƯỜI KHÁC tại cùng trung tâm.
 *
 * <p>Test qua {@code @MockBean MoovPassService} — xác nhận CONTROLLER truyền đúng
 * {@code staffId} xuống service, không cần dựng dữ liệu scan log thật (aggregate
 * business logic không phải phạm vi test này, chỉ kiểm tầng ép phạm vi).</p>
 */
class P113GateScannerDashboardScopeIT extends RoleAuditTestSupport {

    @MockBean MoovPassService moovPassService;
    @org.springframework.beans.factory.annotation.Autowired StaffRepository staffRepositoryBean;

    private static final MoovPassResponses.ScanDashboardResponse EMPTY =
            new MoovPassResponses.ScanDashboardResponse(List.of(), 0L, 0L, 0.0, List.of(), List.of());

    @Test
    @DisplayName("GATE_SCANNER bỏ trống staffId -> service nhận staffId = CHÍNH MÌNH, không phải null (không thấy đồng nghiệp)")
    void gateScannerOmittingStaffId_forcedToOwnStaffId() throws Exception {
        Partner root = rootCenter("P113A");
        User scanner = staffOf(root, StaffRole.GATE_SCANNER);
        Integer scannerStaffId = staffRepositoryBean.findByUserId(scanner.getId()).orElseThrow().getId();

        when(moovPassService.getScanDashboard(eq(root.getId()), any(), any(), eq(scannerStaffId)))
                .thenReturn(EMPTY);

        MvcResult r = mockMvc.perform(get("/api/moovpass/scan-dashboard")
                        .param("partnerId", root.getId().toString())
                        .header("Authorization", bearer(scanner)))
                .andReturn();

        System.out.println("[P1-13] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(200, r.getResponse().getStatus());
        verify(moovPassService).getScanDashboard(eq(root.getId()), any(), any(), eq(scannerStaffId));
    }

    @Test
    @DisplayName("GATE_SCANNER truyền staffId của ĐỒNG NGHIỆP -> service vẫn nhận staffId = CHÍNH MÌNH (tham số bị bỏ qua, không cho xem người khác)")
    void gateScannerRequestingColleagueStaffId_stillForcedToOwn() throws Exception {
        Partner root = rootCenter("P113B");
        User scanner = staffOf(root, StaffRole.GATE_SCANNER);
        User colleague = staffOf(root, StaffRole.GATE_SCANNER);
        Integer scannerStaffId = staffRepositoryBean.findByUserId(scanner.getId()).orElseThrow().getId();
        Integer colleagueStaffId = staffRepositoryBean.findByUserId(colleague.getId()).orElseThrow().getId();

        when(moovPassService.getScanDashboard(eq(root.getId()), any(), any(), anyInt()))
                .thenReturn(EMPTY);

        mockMvc.perform(get("/api/moovpass/scan-dashboard")
                        .param("partnerId", root.getId().toString())
                        .param("staffId", colleagueStaffId.toString())
                        .header("Authorization", bearer(scanner)))
                .andReturn();

        verify(moovPassService).getScanDashboard(eq(root.getId()), any(), any(), eq(scannerStaffId));
    }

    @Test
    @DisplayName("RECEPTION (không phải GATE_SCANNER) vẫn xem được dashboard tổng (không ép staffId) -> không đổi hành vi")
    void receptionStillSeesAggregateDashboard() throws Exception {
        Partner root = rootCenter("P113C");
        User reception = staffOf(root, StaffRole.RECEPTION);

        when(moovPassService.getScanDashboard(eq(root.getId()), any(), any(), eq(null)))
                .thenReturn(EMPTY);

        MvcResult r = mockMvc.perform(get("/api/moovpass/scan-dashboard")
                        .param("partnerId", root.getId().toString())
                        .header("Authorization", bearer(reception)))
                .andReturn();

        assertEquals(200, r.getResponse().getStatus());
        verify(moovPassService).getScanDashboard(eq(root.getId()), any(), any(), eq(null));
    }
}
