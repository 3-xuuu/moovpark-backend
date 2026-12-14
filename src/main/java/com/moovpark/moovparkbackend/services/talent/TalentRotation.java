package com.moovpark.moovparkbackend.services.talent;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Xoay vòng tin đẩy (docs/TALENT_HOT_JOBS_REVIEW.md D2): thứ tự xáo trộn theo hạt giống {@code floor(now / 10 phút)}, nên trong một
 * khung 10 phút mọi khách và bot Google thấy cùng một thứ tự (hợp với ISR, kiểm thử lặp lại được), sang khung sau thì đổi.
 */
public final class TalentRotation {

    public static final long WINDOW_SECONDS = 10 * 60;

    private TalentRotation() {}

    public static long seed(Clock clock) {
        return Math.floorDiv(clock.instant().getEpochSecond(), WINDOW_SECONDS);
    }

    /** Băm ổn định (SplitMix64) của (id, seed): phân bố đều, không phụ thuộc JVM. */
    static long hash(long id, long seed) {
        long z = id * 0x9E3779B97F4A7C15L + seed * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /**
     * Sắp theo băm(id, seed), lấy tối đa {@code slots} phần tử, mỗi nhóm (đơn vị đăng tin) tối đa {@code perGroup} để đa dạng.
     */
    public static <T> List<T> pick(List<T> items, Function<T, Integer> id, Function<T, Integer> group,
                                   long seed, int slots, int perGroup) {
        List<T> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparingLong((T t) -> hash(id.apply(t), seed)));
        Map<Integer, Integer> perGroupCount = new HashMap<>();
        List<T> out = new ArrayList<>();
        for (T t : sorted) {
            if (out.size() >= slots) break;
            if (perGroupCount.merge(group.apply(t), 1, Integer::sum) > perGroup) continue;
            out.add(t);
        }
        return out;
    }
}
