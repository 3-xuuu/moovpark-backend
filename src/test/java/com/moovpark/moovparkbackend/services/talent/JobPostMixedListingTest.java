package com.moovpark.moovparkbackend.services.talent;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JobPostMixedListingTest {

    @Test
    @DisplayName("Mỗi trang 10 dòng có 3 tin đẩy, đặt ở vị trí 0, 3, 6")
    void spreadsBoostedPosts() {
        assertThat(JobPostMixedListing.boostedPerPage(10)).isEqualTo(3);
        List<String> out = JobPostMixedListing.interleave(List.of("B1", "B2", "B3"),
                List.of("o1", "o2", "o3", "o4", "o5", "o6", "o7"), 10);
        assertThat(out).containsExactly("B1", "o1", "o2", "B2", "o3", "o4", "B3", "o5", "o6", "o7");
    }

    @Test
    @DisplayName("Hết tin tự nhiên thì tin đẩy lấp chỗ còn lại; không có tin đẩy thì giữ nguyên thứ tự")
    void handlesEdges() {
        assertThat(JobPostMixedListing.interleave(List.of("B1", "B2"), List.of("o1"), 10)).containsExactly("B1", "o1", "B2");
        assertThat(JobPostMixedListing.interleave(List.<String>of(), List.of("o1", "o2"), 10)).containsExactly("o1", "o2");
        assertThat(JobPostMixedListing.boostedPerPage(2)).isZero();
    }

    @Test
    @DisplayName("Tin đẩy nhiều hơn tin tự nhiên: tổng báo đủ lớn để totalPages đúng (30 đẩy + 2 tự nhiên, trang 10 => 10 trang)")
    void reportedTotalCoversBoostedHeavyLists() {
        long total = JobPostMixedListing.reportedTotal(30, 2, 10, 3);
        assertThat((total + 9) / 10).isEqualTo(10);
        assertThat(JobPostMixedListing.reportedTotal(5, 12, 10, 3)).isEqualTo(17);
        assertThat(JobPostMixedListing.reportedTotal(0, 25, 10, 3)).isEqualTo(25);
    }

    @Test
    @DisplayName("Chia trang: mọi trang đủ dòng tới trang cuối, các khoảng nối liền nhau, tối đa K tin đẩy khi còn tin tự nhiên")
    void slicesCoverEverythingOnce() {
        for (int boosted : new int[]{0, 1, 5, 12, 40}) {
            for (int organic : new int[]{0, 2, 9, 60}) {
                for (int n : new int[]{3, 10, 20}) {
                    int total = boosted + organic, b = 0;
                    long o = 0;
                    for (int p = 0; p * n < total; p++) {
                        var s = JobPostMixedListing.slice(boosted, organic, p, n);
                        assertThat(s.boostedFrom()).isEqualTo(b);
                        assertThat(s.organicFrom()).isEqualTo(o);
                        long rows = s.boostedTo() - b + s.organicTo() - o;
                        assertThat(rows).isEqualTo(Math.min(n, total - p * n));
                        if (s.organicTo() < organic) assertThat(s.boostedTo() - b).isLessThanOrEqualTo(JobPostMixedListing.boostedPerPage(n));
                        b = s.boostedTo();
                        o = s.organicTo();
                    }
                    assertThat(b).isEqualTo(boosted);
                    assertThat(o).isEqualTo(organic);
                }
            }
        }
    }
}
