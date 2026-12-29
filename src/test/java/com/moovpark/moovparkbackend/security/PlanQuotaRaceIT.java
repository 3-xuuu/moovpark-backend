package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PlanLimit;
import com.moovpark.moovparkbackend.models.SubscriptionPlan;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PlanLimitRepository;
import com.moovpark.moovparkbackend.repositories.SubscriptionPlanRepository;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** TC-F-03: tạo song song không được vượt hạn mức gói. */
@SpringBootTest
@ActiveProfiles("test")
class PlanQuotaRaceIT {

    @Autowired PlanQuotaValidator validator;
    @Autowired PartnerRepository partnerRepository;
    @Autowired ClassRepository classRepository;
    @Autowired TransactionTemplate transactionTemplate;
    @Autowired SubscriptionPlanRepository planRepository;
    @Autowired PlanLimitRepository planLimitRepository;

    private SubscriptionPlan seededPlan;
    private PlanLimit seededLimit;

    /** DB test không có bảng giá: dựng gói Trial 3 lớp, dọn sau để test khác không bị ảnh hưởng. */
    @BeforeEach
    void seedTrialPlan() {
        seededPlan = planRepository.save(SubscriptionPlan.builder().code("TRIAL").displayName("Trial").build());
        seededLimit = planLimitRepository.save(PlanLimit.builder().planId(seededPlan.getId()).maxClasses(3).build());
    }

    @AfterEach
    void removeTrialPlan() {
        planLimitRepository.delete(seededLimit);
        planRepository.delete(seededPlan);
    }

    @Test
    @DisplayName("Còn đúng 1 suất, 6 lượt tạo cùng lúc → chỉ 1 lượt được")
    void parallelCreatesStopAtTheLimit() throws Exception {
        Partner center = partnerRepository.save(Partner.builder()
                .name("QuotaRace-" + UUID.randomUUID()).type(PartnerType.CENTER)
                .status(PartnerStatus.ACTIVATE).planName("Trial").build());
        int limit = validator.resolve(QuotaResource.CLASS, center.getId()).limit();
        assertThat(limit).isPositive();
        for (int i = 0; i < limit - 1; i++) saveClass(center.getId());

        int threads = 6;
        var pool = Executors.newFixedThreadPool(threads);
        var start = new CountDownLatch(1);
        List<Future<?>> attempts = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                attempts.add(pool.submit(() -> {
                    start.await();
                    transactionTemplate.executeWithoutResult(tx -> {
                        validator.assertCanAdd(QuotaResource.CLASS, center.getId());
                        pause();
                        saveClass(center.getId());
                    });
                    return null;
                }));
            }
            start.countDown();
            int created = 0;
            for (Future<?> attempt : attempts) {
                try {
                    attempt.get(30, TimeUnit.SECONDS);
                    created++;
                } catch (java.util.concurrent.ExecutionException rejected) {
                    assertThat(rejected.getCause()).hasMessageContaining("allows at most");
                }
            }
            assertThat(created).isEqualTo(1);
            assertThat(validator.resolve(QuotaResource.CLASS, center.getId()).current()).isEqualTo(limit);
        } finally {
            pool.shutdownNow();
        }
    }

    private void saveClass(Integer partnerId) {
        ClassEntity clazz = new ClassEntity();
        clazz.setPartnerId(partnerId);
        clazz.setClassName("Class " + UUID.randomUUID());
        clazz.setNumberOfSessions(10);
        classRepository.save(clazz);
    }

    private static void pause() {
        try {
            Thread.sleep(300);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
