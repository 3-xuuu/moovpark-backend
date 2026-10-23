package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.TalentCertificate;

public class TalentCertificateResponses {

    /** fileUrl là đường dẫn lưu trữ; FE ghép qua getFileUrl như CV. */
    public record CertificateView(Integer id, String name, String fileUrl, boolean verified) {
        public static CertificateView of(TalentCertificate c) {
            return new CertificateView(c.getId(), c.getName(), c.getFileUrl(), c.getVerifiedAt() != null);
        }
    }
}
