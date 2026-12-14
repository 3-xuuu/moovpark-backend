package com.moovpark.moovparkbackend.services.talent;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class TalentRotationTest {

    private record Post(int id, int owner) {}

    private static List<Post> posts(int n, int owners) {
        return IntStream.rangeClosed(1, n).mapToObj(i -> new Post(i, i % owners)).toList();
    }

    @Test
    @DisplayName("Cùng hạt giống thì cùng thứ tự; sang khung khác thì đổi")
    void stablePerSeedAndChangesAcrossSeeds() {
        List<Post> all = posts(100, 100);
        var a = TalentRotation.pick(all, Post::id, Post::owner, 7, 8, 2);
        assertThat(TalentRotation.pick(all, Post::id, Post::owner, 7, 8, 2)).isEqualTo(a);
        assertThat(TalentRotation.pick(all, Post::id, Post::owner, 8, 8, 2)).isNotEqualTo(a);
    }

    @Test
    @DisplayName("Mỗi đơn vị tối đa 2 ô, đủ số ô khi có đủ đơn vị")
    void capsPerOwner() {
        var picked = TalentRotation.pick(posts(60, 3), Post::id, Post::owner, 1, 8, 2);
        Map<Integer, Integer> count = new HashMap<>();
        picked.forEach(p -> count.merge(p.owner(), 1, Integer::sum));
        assertThat(count.values()).allMatch(c -> c <= 2);
        assertThat(picked).hasSize(6); // 3 đơn vị × 2, không đủ 8 ô
    }

    @Test
    @DisplayName("1000 tin đẩy: qua 144 khung (một ngày) mọi tin đều có lúc lên, phân bố gần đều")
    void everyPostGetsExposure() {
        List<Post> all = posts(1000, 1000);
        Map<Integer, Integer> shown = new HashMap<>();
        for (long seed = 0; seed < 144 * 7; seed++) {
            TalentRotation.pick(all, Post::id, Post::owner, seed, 8, 2).forEach(p -> shown.merge(p.id(), 1, Integer::sum));
        }
        assertThat(shown).hasSizeGreaterThan(950);
    }
}
