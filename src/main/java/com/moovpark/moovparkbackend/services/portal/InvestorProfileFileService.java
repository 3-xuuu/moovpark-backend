package com.moovpark.moovparkbackend.services.portal;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.cloud.storage.BlobId;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.storage.StorageUrlSigner;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Tệp nhà đầu tư đính kèm trong hồ sơ: ảnh mặt bằng và xác nhận số dư.
 *
 * <p><b>WHY đường dẫn chứa id nhà đầu tư?</b> Danh sách tệp trong hồ sơ do chính khách gửi lên qua PUT /profile,
 * nên không chứng minh được ai là chủ: khách có thể tự ghi URL của người khác vào hồ sơ mình rồi xoá. Đường dẫn
 * thì do máy chủ đặt lúc tải lên, khách không chọn được.</p>
 */
@Service
@RequiredArgsConstructor
public class InvestorProfileFileService {

    private static final long MAX_PREMISES_IMAGE_BYTES = 10 * 1024 * 1024L;

    private final FileService fileService;
    private final StorageUrlSigner urlSigner;
    private final InvestmentRepository investmentRepository;
    private final ObjectMapper objectMapper;

    public String upload(Investment investor, MultipartFile file, String type) {
        FileKind kind = FileKind.of(type);
        String folder = kind.folder + investor.getId();
        return kind == FileKind.PREMISES
                ? fileService.saveImageFile(file, folder, MAX_PREMISES_IMAGE_BYTES)
                : fileService.saveFile(file, folder);
    }

    /** Xoá tệp của chính nhà đầu tư này, và gỡ nó khỏi hồ sơ để không còn link hỏng. */
    public void remove(Investment investor, String url, String type) {
        FileKind kind = FileKind.of(type);
        // Cùng luật với PUT /profile: hồ sơ đã gửi duyệt thì bằng chứng kèm theo phải giữ nguyên.
        if (!"DRAFT".equalsIgnoreCase(investor.getStatus()) && !"REJECTED".equalsIgnoreCase(investor.getStatus())) {
            throw new BusinessException("Cannot edit profile in current status");
        }
        List<String> listed = parse(kind.read(investor));
        if (!owns(investor, kind, url, listed)) {
            throw new AccessDeniedException("This file does not belong to your profile");
        }
        fileService.deleteFile(url);
        if (listed.contains(url)) {
            kind.write(investor, toJson(listed.stream().filter(item -> !item.equals(url)).toList()));
            investmentRepository.save(investor);
        }
    }

    private boolean owns(Investment investor, FileKind kind, String url, List<String> listed) {
        String name = urlSigner.locate(url).map(BlobId::getName).orElse("");
        if (name.startsWith(kind.folder + investor.getId() + "/")) return true;
        // Tệp tải lên trước khi đường dẫn có id: đúng thư mục, đang nằm trong hồ sơ này và không hồ sơ nào khác dùng.
        boolean oldLayout = name.startsWith(kind.folder) && name.indexOf('/', kind.folder.length()) < 0;
        return oldLayout && listed.contains(url)
                && !investmentRepository.isProfileFileUsedByAnother(investor.getId(), url);
    }

    /** DB có hai kiểu: mảng JSON (mới) và chuỗi ngăn bằng dấu phẩy (cũ). */
    private List<String> parse(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        if (!raw.startsWith("[")) return Arrays.stream(raw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        try {
            return objectMapper.readValue(raw, new TypeReference<List<String>>() {});
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    private String toJson(List<String> urls) {
        try {
            return objectMapper.writeValueAsString(urls);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not store the file list", e);
        }
    }

    private enum FileKind {
        PREMISES("investor/premises/") {
            @Override String read(Investment i) { return i.getPremisesImages(); }
            @Override void write(Investment i, String json) { i.setPremisesImages(json); }
        },
        BANK("investor/bank/") {
            @Override String read(Investment i) { return i.getBankConfirmationFiles(); }
            @Override void write(Investment i, String json) { i.setBankConfirmationFiles(json); }
        };

        private final String folder;

        FileKind(String folder) {
            this.folder = folder;
        }

        abstract String read(Investment investor);

        abstract void write(Investment investor, String json);

        /** `type` từng được ghép thẳng vào đường dẫn lưu trữ; giờ chỉ nhận hai loại đã biết. */
        static FileKind of(String type) {
            try {
                return valueOf(String.valueOf(type).trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new BusinessException("Unknown file type");
            }
        }
    }
}
