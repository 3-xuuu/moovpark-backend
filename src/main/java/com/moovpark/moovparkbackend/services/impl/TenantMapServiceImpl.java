package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.TenantMapRequests.*;
import com.moovpark.moovparkbackend.dto.response.TenantMapResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TenantMap;
import com.moovpark.moovparkbackend.models.TenantMapPin;
import com.moovpark.moovparkbackend.models.enums.MapRenderMode;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TenantMapRepository;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.RevalidationService;
import com.moovpark.moovparkbackend.services.TenantMapService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * TenantMapServiceImpl — manage map asset + pins cua partner.
 *
 * Trust boundary:
 *   - Caller (controller) phai resolve partnerId tu Authentication principal
 *     (PartnerService.findByUserId). Service layer KHONG re-check authentication,
 *     chi check business rules (partner ton tai, partner la COMPLEX, zone thuoc
 *     ve partner do).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TenantMapServiceImpl implements TenantMapService {

    /** WHY 8MB? Map png cao res ~5-6MB, them buffer cho file SVG to. */
    private static final long MAX_MAP_IMAGE_SIZE = 8L * 1024 * 1024;
    private static final String MAP_FOLDER = "tenant-maps";

    private final TenantMapRepository mapRepository;
    private final PartnerRepository partnerRepository;
    private final FileService fileService;
    private final RevalidationService revalidationService;
    private final ApplicationEventPublisher eventPublisher;

    // ==========================================
    // PUBLIC READ — embed vao landing
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public TenantMapBrief getBriefByPartnerId(Integer partnerId, String lang) {
        TenantMap map = mapRepository.findByPartnerId(partnerId).orElse(null);
        if (map == null) return null;
        // mode = NONE: partner chu dong khong muon hien map -> tra null cho FE
        // skip section.
        if (map.getMode() == MapRenderMode.NONE) return null;

        String targetLang = (lang == null || lang.isBlank()) ? LocalizationHelper.DEFAULT_LANG : lang;
        String sourceLang = partnerRepository.findById(partnerId).map(Partner::getSourceLang).orElse(null);
        List<MapPinBrief> pins = map.getPins().stream()
                .sorted(Comparator.comparing(TenantMapPin::getDisplayOrder))
                .map(p -> new MapPinBrief(
                        p.getId(),
                        p.getZonePartnerId(),
                        p.getXPercent().doubleValue(),
                        p.getYPercent().doubleValue(),
                        LocalizationHelper.pick(p.getCustomLabelI18n(), p.getCustomLabel(), targetLang, sourceLang),
                        p.getIconKey(),
                        p.getDisplayOrder() == null ? 0 : p.getDisplayOrder()
                ))
                .toList();

        return new TenantMapBrief(
                map.getMode().name(),
                map.getImageUrl(),
                map.getNaturalWidth(),
                map.getNaturalHeight(),
                pins
        );
    }

    // ==========================================
    // ADMIN
    // ==========================================

    @Override
    @Transactional
    public TenantMapResponse getAdminMap(Integer partnerId) {
        TenantMap map = findOrCreate(partnerId);
        return toAdminResponse(map);
    }

    @Override
    @Transactional
    public TenantMapResponse uploadImage(Integer partnerId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Map image file is required.");
        }
        validateMapEditable(partnerId);

        TenantMap map = findOrCreate(partnerId);

        // Probe kich thuoc anh truoc khi luu storage. WHY truoc?
        //   -> Neu probe sau khi save, file da nam tren disk/Cloudinary nhung
        //      record DB chua update -> phai cleanup neu dimensions probe fail.
        //      Probe truoc, fail som -> ko ton storage.
        Dimensions dim = probeDimensions(file);

        // Replace anh cu (neu co) - xoa file cu de tranh leak storage.
        String oldUrl = map.getImageUrl();
        String newUrl = fileService.saveImageFile(file, MAP_FOLDER, MAX_MAP_IMAGE_SIZE);

        map.setImageUrl(newUrl);
        map.setNaturalWidth(dim.width());
        map.setNaturalHeight(dim.height());
        // Auto-switch ve IMAGE_2D sau khi upload thanh cong - FE render map ngay.
        // Neu partner muon giu mode hien tai (vd NONE de an), ho phai goi
        // updateMode rieng sau do.
        map.setMode(MapRenderMode.IMAGE_2D);

        TenantMap saved = mapRepository.save(map);

        if (oldUrl != null && !oldUrl.equals(newUrl)) {
            try {
                fileService.deleteFile(oldUrl);
            } catch (Exception e) {
                // Khong fail request neu cleanup loi - log de cleanup batch sau.
                log.warn("Failed to delete old map image {} for partnerId={}", oldUrl, partnerId, e);
            }
        }

        // Map hien tren PublicTenantResponse.mapBrief (chi COMPLEX) → invalidate.
        revalidationService.invalidateByPartnerId(partnerId);
        return toAdminResponse(saved);
    }

    @Override
    @Transactional
    public TenantMapResponse updateMode(Integer partnerId, UpdateMapModeRequest req) {
        validateMapEditable(partnerId);
        TenantMap map = findOrCreate(partnerId);
        MapRenderMode mode = MapRenderMode.valueOf(req.mode());

        // WHY guard: chuyen ve IMAGE_2D nhung chua co anh -> nonsense.
        if (mode == MapRenderMode.IMAGE_2D && map.getImageUrl() == null) {
            throw new BusinessException(
                    "Cannot switch to IMAGE_2D mode: please upload a map image first.");
        }

        map.setMode(mode);
        TenantMap saved = mapRepository.save(map);
        String sourceLang = partnerRepository.findById(partnerId).map(Partner::getSourceLang).orElse(null);
        saved.getPins().forEach(pin -> eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                "tenant_map_pin", pin.getId(), "customLabel", pin.getCustomLabel(), sourceLang, partnerId)));
        revalidationService.invalidateByPartnerId(partnerId);
        return toAdminResponse(saved);
    }

    @Override
    @Transactional
    public TenantMapResponse replacePins(Integer partnerId, ReplaceMapPinsRequest req) {
        validateMapEditable(partnerId);
        TenantMap map = findOrCreate(partnerId);

        // Validate moi zoneId la sub-partner (parent_id == partnerId).
        // WHY?
        //   -> Partner X khong duoc dat pin tro toi zone cua Partner Y. Defense
        //      in depth: FE editor chi list zones cua partner, nhung BE phai
        //      verify de chong tampering.
        Set<Integer> zoneIds = req.pins().stream()
                .map(MapPinInput::zoneId)
                .collect(Collectors.toSet());

        if (!zoneIds.isEmpty()) {
            List<Partner> zones = partnerRepository.findAllById(zoneIds);
            Map<Integer, Partner> zoneMap = zones.stream()
                    .collect(Collectors.toMap(Partner::getId, p -> p));

            for (Integer zoneId : zoneIds) {
                Partner zone = zoneMap.get(zoneId);
                if (zone == null) {
                    throw new BusinessException("Zone not found: id=" + zoneId);
                }
                if (zone.getType() != PartnerType.PARTNER
                        || zone.getParentId() == null
                        || !zone.getParentId().equals(partnerId)) {
                    throw new BusinessException(
                            "Zone id=" + zoneId + " does not belong to this complex.");
                }
            }
        }

        // Replace strategy: clear() + addAll() voi orphanRemoval = true →
        // Hibernate tu xoa cac pin khong con nam trong list.
        map.getPins().clear();

        int idx = 0;
        for (MapPinInput in : req.pins()) {
            TenantMapPin pin = TenantMapPin.builder()
                    .map(map)
                    .zonePartnerId(in.zoneId())
                    .xPercent(BigDecimal.valueOf(in.xPercent()).setScale(3, RoundingMode.HALF_UP))
                    .yPercent(BigDecimal.valueOf(in.yPercent()).setScale(3, RoundingMode.HALF_UP))
                    .customLabel(emptyToNull(in.customLabel()))
                    .iconKey(emptyToNull(in.iconKey()))
                    .displayOrder(in.displayOrder() != null ? in.displayOrder() : idx)
                    .build();
            map.getPins().add(pin);
            idx++;
        }

        TenantMap saved = mapRepository.save(map);
        revalidationService.invalidateByPartnerId(partnerId);
        return toAdminResponse(saved);
    }

    @Override
    @Transactional
    public void deleteMap(Integer partnerId) {
        validateMapEditable(partnerId);
        TenantMap map = mapRepository.findByPartnerId(partnerId).orElse(null);
        if (map == null) return;

        String oldUrl = map.getImageUrl();
        mapRepository.delete(map);

        if (oldUrl != null) {
            try {
                fileService.deleteFile(oldUrl);
            } catch (Exception e) {
                log.warn("Failed to delete map image {} for partnerId={}", oldUrl, partnerId, e);
            }
        }
        revalidationService.invalidateByPartnerId(partnerId);
    }

    // ==========================================
    // HELPERS
    // ==========================================

    /**
     * Lazy-create map record cho partner. Goi luc admin GET dau tien hoac
     * trong cac mutation -> tranh phai tao bang lenh rieng.
     */
    private TenantMap findOrCreate(Integer partnerId) {
        return mapRepository.findByPartnerId(partnerId)
                .orElseGet(() -> {
                    TenantMap fresh = TenantMap.builder()
                            .partnerId(partnerId)
                            .mode(MapRenderMode.SCENE_3D_AUTO)
                            .build();
                    return mapRepository.save(fresh);
                });
    }

    /**
     * Chi cho phep COMPLEX cau hinh map. CENTER/PARTNER khong co man hinh map
     * trong template -> fail som de tranh tao record vo nghia.
     */
    private void validateMapEditable(Integer partnerId) {
        Partner partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Partner not found: " + partnerId));
        if (partner.getType() != PartnerType.COMPLEX) {
            throw new BusinessException(
                    "Only COMPLEX partners can configure a tenant map.");
        }
    }

    private TenantMapResponse toAdminResponse(TenantMap map) {
        // Bulk fetch zones de tranh N+1 khi build response.
        List<Integer> zoneIds = map.getPins().stream()
                .map(TenantMapPin::getZonePartnerId)
                .toList();
        Map<Integer, Partner> zoneMap = zoneIds.isEmpty()
                ? Map.of()
                : partnerRepository.findAllById(zoneIds).stream()
                        .collect(Collectors.toMap(Partner::getId, p -> p));

        List<MapPinResponse> pins = map.getPins().stream()
                .sorted(Comparator.comparing(p -> p.getDisplayOrder() == null ? 0 : p.getDisplayOrder()))
                .map(p -> {
                    Partner zone = zoneMap.get(p.getZonePartnerId());
                    return new MapPinResponse(
                            p.getId(),
                            p.getZonePartnerId(),
                            zone != null ? zone.getName() : null,
                            zone != null ? zone.getAvatarUrl() : null,
                            p.getXPercent().doubleValue(),
                            p.getYPercent().doubleValue(),
                            p.getCustomLabel(),
                            p.getIconKey(),
                            p.getDisplayOrder() == null ? 0 : p.getDisplayOrder()
                    );
                })
                .toList();

        return new TenantMapResponse(
                map.getId(),
                map.getPartnerId(),
                map.getMode().name(),
                map.getImageUrl(),
                map.getNaturalWidth(),
                map.getNaturalHeight(),
                pins
        );
    }

    /**
     * Probe width/height tu MultipartFile (best-effort).
     *
     * WHY swallow exception thay vi throw?
     *   -> SVG va 1 so format khac ImageIO ko parse duoc. Khong fail upload
     *      chi vi probe loi - FE co fallback (anh cua se tu compute aspect khi
     *      load). Tra null -> DB luu null -> FE biet phai do client-side.
     */
    private Dimensions probeDimensions(MultipartFile file) {
        try (InputStream is = file.getInputStream()) {
            BufferedImage img = ImageIO.read(is);
            if (img == null) return new Dimensions(null, null);
            return new Dimensions(img.getWidth(), img.getHeight());
        } catch (IOException e) {
            log.warn("Failed to probe map image dimensions: {}", e.getMessage());
            return new Dimensions(null, null);
        }
    }

    private static String emptyToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    private record Dimensions(Integer width, Integer height) {}
}
