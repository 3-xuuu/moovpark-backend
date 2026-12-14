package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.TalentField;
import com.moovpark.moovparkbackend.models.enums.JobLevel;
import com.moovpark.moovparkbackend.repositories.TalentFieldRepository;
import com.moovpark.moovparkbackend.services.crm.CrmSubdivisions;
import com.moovpark.moovparkbackend.services.crm.CrmText;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Chuẩn hoá các trường lọc của tin tuyển dụng: mã ngành, mã tỉnh, chứng chỉ, cột tìm từ khóa.
 * Dùng chung cho tạo / sửa tin và cho TalentJobBackfillRunner để một tin cũ và một tin mới ra cùng kết quả.
 */
@Component
@RequiredArgsConstructor
public class TalentJobTaxonomy {

    /** Tối đa số ngành trên một tin (khớp form E03: 1–5). */
    public static final int MAX_FIELDS = 5;

    private final TalentFieldRepository fieldRepository;
    private final CrmSubdivisions subdivisions;

    /**
     * Mã ngành của tin. Có danh sách gửi lên thì kiểm từng mã (mã lạ → 400); không có thì suy từ môn gia sư
     * ({@code subjects}, bỏ các mục "OTHER:...") để tin cũ và tin tạo qua luồng khác vẫn có ngành.
     */
    public String[] resolveFields(List<String> requested, List<String> subjects) {
        Map<String, TalentField> active = fieldRepository.findByActiveTrueOrderBySortOrderAscCodeAsc().stream()
                .collect(Collectors.toMap(TalentField::getCode, Function.identity()));
        Set<String> out = new LinkedHashSet<>();
        if (requested != null) {
            for (String raw : requested) {
                if (raw == null || raw.isBlank()) continue;
                String code = raw.trim().toUpperCase();
                if (!active.containsKey(code)) throw new BusinessException("Unknown job field: " + raw);
                out.add(code);
            }
        } else if (subjects != null) {
            for (String code : subjects) {
                if (code != null && active.containsKey(code)) out.add(code);
            }
        }
        if (out.size() > MAX_FIELDS) throw new BusinessException("A job post can have at most " + MAX_FIELDS + " fields.");
        return out.toArray(new String[0]);
    }

    /** Mã tỉnh (crm_subdivisions.code): ưu tiên mã gửi lên (phải tồn tại), không thì đoán từ chữ tỉnh tự do. */
    public String resolveProvinceCode(String country, String requestedCode, String provinceText) {
        if (requestedCode != null && !requestedCode.isBlank()) {
            String code = requestedCode.trim().toUpperCase();
            if (!subdivisions.exists(country, code)) throw new BusinessException("Unknown province: " + requestedCode);
            return code;
        }
        return subdivisions.resolve(country, provinceText);
    }

    public String provinceName(String country, String code) {
        return code == null ? null : subdivisions.nameOf(country, code);
    }

    public String[] certificateCodes(List<String> raw) {
        if (raw == null) return new String[0];
        return raw.stream().filter(s -> s != null && !s.isBlank())
                .map(s -> s.trim().toUpperCase())
                .peek(s -> {
                    if (!s.matches("[A-Z0-9_-]{1,40}")) throw new BusinessException("Invalid certificate code: " + s);
                })
                .distinct().limit(10).toArray(String[]::new);
    }

    /** Cột search_text: tiêu đề + trung tâm + tên ngành + tên tỉnh, bỏ dấu, thường. Khớp cách TalentJobSearchService gấp từ khóa. */
    public String searchText(JobPost jp, String centerName) {
        StringBuilder sb = new StringBuilder(CrmText.fold(jp.getTitle()));
        append(sb, CrmText.fold(centerName));
        if (jp.getFieldCodes() != null && jp.getFieldCodes().length > 0) {
            Map<String, TalentField> byCode = fieldRepository.findAll().stream()
                    .collect(Collectors.toMap(TalentField::getCode, Function.identity()));
            for (String code : jp.getFieldCodes()) {
                TalentField f = byCode.get(code);
                if (f != null) {
                    append(sb, CrmText.fold(f.resolveName("vi")));
                    append(sb, CrmText.fold(f.resolveName("en")));
                }
            }
        }
        append(sb, CrmText.fold(jp.getProvince()));
        return sb.toString();
    }

    private static void append(StringBuilder sb, String part) {
        if (part != null && !part.isEmpty()) sb.append(' ').append(part);
    }

    /** Gợi ý cấp bậc từ slug chức danh (job_categories.slug) cho tin cũ chưa có job_level. null = không đoán được. */
    public static JobLevel levelFromCategory(String categorySlug, boolean staffTrack) {
        if (categorySlug == null) return null;
        String s = categorySlug.toLowerCase();
        if (s.contains("tro-giang")) return JobLevel.TEACHING_ASSISTANT;
        if (s.contains("to-truong") || s.contains("truong-bo-mon") || s.contains("truong-khoi")) return JobLevel.HEAD_OF_DEPARTMENT;
        if (s.contains("giam-doc") || s.contains("quan-ly")) return JobLevel.CENTER_MANAGER;
        if (s.contains("giao-vien-chinh") || s.contains("senior")) return JobLevel.SENIOR_TEACHER;
        if (s.contains("giao-vien") || s.contains("gia-su") || s.contains("huan-luyen")) return JobLevel.TEACHER;
        return staffTrack ? JobLevel.STAFF : null;
    }
}
