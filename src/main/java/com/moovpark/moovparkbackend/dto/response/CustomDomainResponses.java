package com.moovpark.moovparkbackend.dto.response;

import java.util.List;

/**
 * DTO cho luong Custom Domain. Gom request + response trong 1 container record
 * — mirror style TenantResponses (cac record nho cung domain de chung 1 file).
 */
public final class CustomDomainResponses {

    private CustomDomainResponses() { /* DTO holder */ }

    /** Body khi admin gan / doi domain. */
    public record ConnectDomainRequest(String domain) {}

    /**
     * 1 buoc huong dan DNS hien o UI — user copy dan vao nha cung cap domain.
     *
     * @param type  loai record: "TXT" | "A" | "CNAME".
     * @param host  ten record (vd "_moovpark-verify", "@", "www").
     * @param value gia tri (token, IP edge, hoac cname.vercel-dns.com).
     * @param hint  giai thich ngan cho user biet record nay de lam gi.
     */
    public record DnsRecordInstruction(String type, String host, String value, String hint) {}

    /**
     * Trang thai day du cua custom domain — UI dung de render dung "buoc" hien tai.
     *
     * @param domain        domain da normalize (null neu chua gan).
     * @param status        NONE|PENDING_VERIFICATION|VERIFYING_DNS|ACTIVE|FAILED.
     * @param dnsRecords    danh sach record user can dat (rong khi ACTIVE/NONE).
     * @param liveUrl       https://<domain> khi ACTIVE, nguoc lai null.
     * @param message       thong bao ngu canh cho user (vd ly do FAILED).
     */
    public record CustomDomainInfo(
            String domain,
            String status,
            List<DnsRecordInstruction> dnsRecords,
            String liveUrl,
            String message
    ) {}
}
