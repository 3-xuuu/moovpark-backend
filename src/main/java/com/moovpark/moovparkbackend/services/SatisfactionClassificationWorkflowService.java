package com.moovpark.moovparkbackend.services;

import java.time.LocalDateTime;

public interface SatisfactionClassificationWorkflowService {

    BatchResult runAll(LocalDateTime from);

    BatchResult runRoot(Integer rootTenantId, LocalDateTime from);

    record BatchResult(int candidates, int classified, int skipped, int alerts, int failed) {
        public BatchResult plus(BatchResult other) {
            return new BatchResult(candidates + other.candidates, classified + other.classified,
                    skipped + other.skipped, alerts + other.alerts, failed + other.failed);
        }
    }
}
