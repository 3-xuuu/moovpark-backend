package com.moovpark.moovparkbackend.dto.request;

import java.util.List;

/**
 * Payload sắp xếp lại chương hoặc bài học.
 *
 * <p>WHY gửi CẢ danh sách trong 1 request thay vì PATCH từng phần tử?
 * → Kéo-thả một phần tử làm đổi sortOrder của mọi phần tử phía sau. N request
 * riêng lẻ sẽ để lại thứ tự sai giữa chừng nếu một request rớt; 1 request =
 * 1 transaction = thứ tự luôn nhất quán.</p>
 */
public record AcademyReorderRequest(List<Item> items) {

    public record Item(Integer id, Integer sortOrder) {
    }
}
