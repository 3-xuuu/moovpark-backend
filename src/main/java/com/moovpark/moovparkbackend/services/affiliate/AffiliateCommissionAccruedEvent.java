package com.moovpark.moovparkbackend.services.affiliate;

/**
 * 1 dòng hoa hồng vừa PHÁT SINH (trạng thái HOLD) — khách đã trả tiền thật,
 * nhưng admin chưa duyệt.
 *
 * <p>WHY cần event riêng, khác {@link AffiliateCommissionApprovedEvent}? -> Hai
 * thời điểm này có thể cách nhau rất xa (duyệt là thao tác tay của admin). Trước
 * đây lúc khách mua gói hệ thống im lặng cả 2 phía: KOL không biết khách của mình
 * đã trả tiền, admin không biết có việc cần duyệt. Event này lấp đúng khoảng đó.</p>
 */
public record AffiliateCommissionAccruedEvent(Long commissionId) {}
