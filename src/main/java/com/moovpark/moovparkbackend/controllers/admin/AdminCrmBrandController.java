package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.crm.CrmBrand;
import com.moovpark.moovparkbackend.services.crm.CrmBrandKitService;
import com.moovpark.moovparkbackend.services.crm.CrmBrandPreviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Brand kit của thư CRM. Mọi nhân viên CRM xem được (marketing cần biết thư sẽ trông thế nào); chỉ SYSTEM_ADMIN sửa,
 * vì thay đổi ở đây đổi diện mạo của MỌI thư gửi khách ở nước đó.
 */
@RestController
@RequestMapping("/api/admin/crm/brand-kits")
@RequiredArgsConstructor
@Tag(name = "CRM email", description = "Brand kit của thư")
public class AdminCrmBrandController {

    /** Logo chỉ nhận PNG/JPG: WebP và HEIC hiển thị lỗi trên Outlook và một số hộp thư. */
    private static final Set<String> LOGO_TYPES = Set.of("image/png", "image/jpeg");
    private static final long LOGO_MAX_BYTES = 1024 * 1024;

    public record PreviewRequest(String market, CrmBrandKitService.Input input) {}

    /** Danh sách tuỳ chọn cho trình soạn: font, mạng xã hội, các nước đang có ghi đè. */
    public record Meta(List<String> overriddenMarkets, List<String> fonts, Map<String, String> socialLabels) {}

    private final CrmBrandKitService brandKits;
    private final CrmBrandPreviewService previewService;
    private final FileService fileService;

    @Operation(summary = "[CRM] Tuỳ chọn của brand kit: font, mạng xã hội, các nước có ghi đè")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/meta")
    public ResponseEntity<Meta> meta() {
        return ResponseEntity.ok(new Meta(brandKits.overriddenMarkets(), List.copyOf(CrmBrand.FONTS.keySet()), CrmBrand.SOCIAL_LABELS));
    }

    @Operation(summary = "[CRM] Brand kit của một nước, hoặc \"default\" cho bộ mặc định")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/{market}")
    public ResponseEntity<CrmBrandKitService.KitView> get(@PathVariable String market) {
        return ResponseEntity.ok(brandKits.view(market));
    }

    @Operation(summary = "[CRM] Lưu brand kit (ghi đè toàn bộ; trường trống = kế thừa)")
    @PreAuthorize(CrmAccess.ADMIN)
    @PutMapping("/{market}")
    public ResponseEntity<CrmBrandKitService.KitView> save(@PathVariable String market,
                                                          @RequestBody CrmBrandKitService.Input input,
                                                          @RequestParam(required = false) Integer expectedRevision,
                                                          @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(brandKits.save(market, input, user.getId(), expectedRevision));
    }

    @Operation(summary = "[CRM] Xoá ghi đè của một nước, quay về bộ mặc định")
    @PreAuthorize(CrmAccess.ADMIN)
    @DeleteMapping("/{market}")
    public ResponseEntity<Void> delete(@PathVariable String market, @AuthenticationPrincipal User user) {
        brandKits.deleteOverride(market, user.getId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[CRM] Xem trước thư LETTER và NEWSLETTER với brand kit chưa lưu")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/preview")
    public ResponseEntity<CrmBrandPreviewService.Preview> preview(@RequestBody PreviewRequest request) {
        return ResponseEntity.ok(previewService.preview(request.market(), request.input()));
    }

    @Operation(summary = "[CRM] Tải logo lên (PNG/JPG, tối đa 1MB). Trả về URL công khai để điền vào brand kit")
    @PreAuthorize(CrmAccess.ADMIN)
    @PostMapping(value = "/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadLogo(@RequestPart("file") MultipartFile file) {
        if (!LOGO_TYPES.contains(file.getContentType())) {
            throw new BusinessException("CRM_BRAND_LOGO_TYPE", "Logo chỉ nhận PNG hoặc JPG");
        }
        // Kích thước kiểm lại trong saveImageFile; không tính vào hạn mức lưu trữ của tenant vì đây là tài sản của hệ thống.
        String url = fileService.saveImageFile(file, "crm/brand", LOGO_MAX_BYTES);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("url", url));
    }
}
