package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.repositories.JobCategoryRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Điền bộ lọc kiểu JobsGo cho tin có trước V212: mã tỉnh (khớp chữ tỉnh với crm_subdivisions + alias tên cũ), cấp bậc suy từ chức
 * danh, ngành từ môn gia sư nếu SQL chưa suy ra, và search_text (cột tìm từ khóa bỏ dấu).
 *
 * <p>Idempotent: chỉ đụng tin có {@code search_text IS NULL}; xử lý xong dòng nào là search_text khác NULL nên chạy lại không làm gì.
 * Phần suy được bằng SQL thuần (work_mode, experience_req, salary_negotiable, field_codes từ subjects) nằm trong V212.
 */
@Component
@Order(200)
@RequiredArgsConstructor
@Slf4j
public class TalentJobBackfillRunner implements ApplicationRunner {

    private static final int BATCH = 200;

    private final JobPostRepository jobPostRepository;
    private final JobCategoryRepository categoryRepository;
    private final PartnerRepository partnerRepository;
    private final TalentJobTaxonomy taxonomy;
    private final org.springframework.transaction.PlatformTransactionManager transactionManager;

    @Value("${app.talent.job-backfill-enabled:true}")
    private boolean enabled;

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) return;
        try {
            int done = backfill();
            if (done > 0) log.info("Talent job filter backfill: {} job posts updated", done);
        } catch (RuntimeException e) {
            // Không chặn khởi động: bộ lọc thiếu dữ liệu chỉ làm tin cũ không hiện trong facet, lần khởi động sau chạy lại.
            log.error("Talent job filter backfill failed", e);
        }
    }

    /** @return số tin đã cập nhật */
    public int backfill() {
        Map<Integer, JobCategory> categories = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(JobCategory::getId, Function.identity()));
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        int total = 0;
        while (true) {
            Integer processed = tx.execute(status -> {
                List<JobPost> batch = jobPostRepository.findBySearchTextIsNullOrderByIdAsc(PageRequest.of(0, BATCH));
                if (batch.isEmpty()) return 0;
                Map<Integer, String> centerNames = partnerRepository.findAllById(
                                batch.stream().map(JobPost::getPartnerId).distinct().toList()).stream()
                        .collect(Collectors.toMap(Partner::getId, Partner::getName));
                for (JobPost jp : batch) {
                    if (jp.getProvinceCode() == null) {
                        jp.setProvinceCode(taxonomy.resolveProvinceCode(jp.getCountry(), null, jp.getProvince()));
                    }
                    if (jp.getJobLevel() == null && jp.getJobCategoryId() != null) {
                        JobCategory c = categories.get(jp.getJobCategoryId());
                        if (c != null) {
                            var level = TalentJobTaxonomy.levelFromCategory(c.getSlug(), c.getTrack() == JobCategoryTrack.STAFF);
                            // Slug lạ nhưng danh mục thuộc khối giảng dạy: mặc định "Giáo viên" thay vì để trống.
                            if (level == null && c.getTrack() == JobCategoryTrack.TEACHER) level = com.moovpark.moovparkbackend.models.enums.JobLevel.TEACHER;
                            jp.setJobLevel(level);
                        }
                    }
                    if (jp.getEducationReq() == null) jp.setEducationReq(com.moovpark.moovparkbackend.models.enums.EducationReq.NONE);
                    jp.setSearchText(taxonomy.searchText(jp, centerNames.getOrDefault(jp.getPartnerId(), "")));
                }
                jobPostRepository.saveAll(batch);
                return batch.size();
            });
            if (processed == null || processed == 0) break;
            total += processed;
        }
        return total;
    }
}
