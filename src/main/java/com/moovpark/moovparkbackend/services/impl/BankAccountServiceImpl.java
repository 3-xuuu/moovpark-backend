package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.SaveBankAccountRequest;
import com.moovpark.moovparkbackend.dto.response.BankAccountResponses.BankAccountDetail;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.BankAccount;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.BankAccountService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.time.LocalDateTime;

/**
 * BankAccountService — CRUD operations on Partner.bankAccounts JSONB array.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BankAccountServiceImpl implements BankAccountService {

    private final PartnerRepository partnerRepository;
    private final FileService fileService;
    private final PlanQuotaValidator quotaValidator;
    private final DelegationGuard delegationGuard;

    @Override
    @Transactional(readOnly = true)
    public List<BankAccountDetail> listBankAccounts(Integer partnerId) {
        // Delegation gate (P6): zone chua duoc uy quyen → 403, tranh leak UI quan
        // ly. Root no-op. Data von da co lap (moi partner row co cot bankAccounts
        // rieng) nen day chi la chot phong thu, dong nhat voi staff P1/P2.
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_BANK_ACCOUNTS);
        var partner = findPartner(partnerId);
        return toDetailList(workingBankAccounts(partner));
    }

    /**
     * Tai khoan nhan thanh toan cho 1 chi nhanh — fallback zone → root (P6).
     *
     * <p>WHY fallback (mirror cert/report branch_id): khi zone duoc uy quyen va da
     * khai bao STK active cua RIENG minh → phu huynh dong tien lop zone thay STK
     * zone (tien chay dung ve zone thu, hop revenue split). Zone chua khai bao →
     * roi ve STK trung tam (root) de luong thanh toan khong bao gio rong.</p>
     *
     * <p>WHY KHONG gate delegation o day: day la READ cho luong THANH TOAN (le tan/
     * phu huynh chon STK), khong phai man quan ly CRUD. Gate se vo tinh chan thu
     * tien. Quyen "tu quan STK" chi anh huong CRUD (list/save/delete).</p>
     */
    @Override
    @Transactional(readOnly = true)
    public List<BankAccountDetail> listActiveForPayment(Integer partnerId) {
        // Chu STK va danh sach STK PHAI resolve bang cung 1 quy tac — xem
        // resolvePaymentBankOwnerId. Index giu nguyen vi tri trong list goc
        // (toDetailList gan i truoc khi loc) de snapshot theo index khop.
        var owner = findPartner(resolvePaymentBankOwnerId(partnerId));
        return toDetailList(owner.getBankAccounts()).stream()
                .filter(BankAccountDetail::active)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Integer resolvePaymentBankOwnerId(Integer partnerId) {
        var own = findPartner(partnerId);
        boolean hasOwnActive = own.getBankAccounts() != null
                && own.getBankAccounts().stream().anyMatch(BankAccount::active);
        if (hasOwnActive) {
            return partnerId; // zone tu thu bang STK rieng
        }
        // Zone chua co STK rieng → tien ve STK root. Root khong co parentId → chinh no.
        return own.getParentId() != null ? own.getParentId() : partnerId;
    }

    @Override
    @Transactional(readOnly = true)
    public BankAccountDetail getBankAccount(Integer partnerId, int index) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_BANK_ACCOUNTS);
        var partner = findPartner(partnerId);
        var banks = workingBankAccounts(partner);
        guardIndex(banks, index);
        return toDetail(banks.get(index), index);
    }

    /**
     * Story:
     * 1. Upload QR image (if provided)
     * 2. Build BankAccount value object
     * 3. Insert or replace at index in JSONB array
     * 4. Delete old QR image if replacing
     */
    @Override
    @Transactional
    public void saveBankAccount(SaveBankAccountRequest request, MultipartFile qrImage, Integer partnerId) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_BANK_ACCOUNTS);
        var partner = findPartner(partnerId);
        boolean requiresApproval = partner.getParentId() != null;
        var base = requiresApproval && partner.getPendingBankAccounts() != null
                && partner.getPendingBankAccountsSubmittedAt() != null
                ? partner.getPendingBankAccounts() : partner.getBankAccounts();
        var banks = new ArrayList<>(base == null ? List.<BankAccount>of() : base);

        String qrUrl = uploadQrImage(qrImage);
        boolean isUpdate = request.index() != null && request.index() >= 0 && request.index() < banks.size();

        // Quota gate (plan_limits): chi chan khi THEM moi tai khoan (sua/replace khong tinh).
        // Trial maxBankAccounts=0 -> chan moi tao; Pro=1; Plus/Enterprise unlimited.
        if (!isUpdate && !requiresApproval) {
            quotaValidator.assertCanAdd(QuotaResource.BANK_ACCOUNT, partnerId);
        }

        if (isUpdate) {
            var old = banks.get(request.index());
            // WHY: Delete old QR file if a new one is uploaded
            if (!requiresApproval && qrUrl != null && old.qrCodeUrl() != null) {
                fileService.deleteFile(old.qrCodeUrl());
            }
            if (requiresApproval && qrUrl != null && old.qrCodeUrl() != null
                    && !containsQrUrl(partner.getBankAccounts(), old.qrCodeUrl())) {
                fileService.deleteFile(old.qrCodeUrl());
            }
            // Keep old QR if no new upload
            if (qrUrl == null) qrUrl = old.qrCodeUrl();
        }

        var bankAccount = new BankAccount(
                request.bankAccountNumber(),
                request.bankName(),
                request.accountHolder(),
                qrUrl,
                request.active(),
                request.bankBin()
        );

        if (isUpdate) {
            banks.set(request.index(), bankAccount);
        } else {
            banks.add(bankAccount);
        }

        // A branch can submit several changes before root approval. The normal
        // current-usage check only sees active accounts, so also validate the
        // complete proposed list to prevent bypassing the plan limit.
        if (requiresApproval) {
            assertProjectedQuota(partner, banks);
        }

        if (requiresApproval) {
            partner.setPendingBankAccounts(banks);
            partner.setPendingBankAccountsSubmittedAt(LocalDateTime.now());
        } else {
            partner.setBankAccounts(banks);
        }
        partnerRepository.save(partner);

        log.info("Bank account saved for partner={}, isUpdate={}", partnerId, isUpdate);
    }

    @Override
    @Transactional
    public void deleteBankAccount(Integer partnerId, int index) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_BANK_ACCOUNTS);
        var partner = findPartner(partnerId);
        boolean requiresApproval = partner.getParentId() != null;
        var base = requiresApproval && partner.getPendingBankAccounts() != null
                && partner.getPendingBankAccountsSubmittedAt() != null
                ? partner.getPendingBankAccounts() : partner.getBankAccounts();
        var banks = new ArrayList<>(base == null ? List.<BankAccount>of() : base);
        guardIndex(banks, index);

        var removed = banks.remove(index);

        // WHY: Delete physical QR file to avoid orphan files
        if (!requiresApproval && removed.qrCodeUrl() != null) {
            fileService.deleteFile(removed.qrCodeUrl());
        }

        if (requiresApproval) {
            partner.setPendingBankAccounts(banks);
            partner.setPendingBankAccountsSubmittedAt(LocalDateTime.now());
        } else {
            partner.setBankAccounts(banks);
        }
        partnerRepository.save(partner);

        log.info("Bank account deleted: partner={}, index={}", partnerId, index);
    }

    @Override
    @Transactional(readOnly = true)
    public List<com.moovpark.moovparkbackend.dto.response.BankAccountResponses.PendingBankAccountChange> listPendingChanges(Integer rootPartnerId) {
        Partner root = findPartner(rootPartnerId);
        if (root.getParentId() != null) throw new BusinessException("Only the root tenant can review bank account changes.");
        return partnerRepository.findByParentId(rootPartnerId).stream()
                .filter(p -> p.getPendingBankAccountsSubmittedAt() != null)
                .map(p -> new com.moovpark.moovparkbackend.dto.response.BankAccountResponses.PendingBankAccountChange(
                        p.getId(), p.getName(), toDetailList(p.getPendingBankAccounts()),
                        p.getPendingBankAccountsSubmittedAt()))
                .toList();
    }

    @Override
    @Transactional
    public void approvePendingChange(Integer rootPartnerId, Integer branchId) {
        Partner branch = findChild(rootPartnerId, branchId);
        if (branch.getPendingBankAccountsSubmittedAt() == null) throw new BusinessException("No pending bank account change.");
        assertProjectedQuota(branch, branch.getPendingBankAccounts());
        deleteQrFilesMissingFrom(branch.getBankAccounts(), branch.getPendingBankAccounts());
        branch.setBankAccounts(new ArrayList<>(branch.getPendingBankAccounts()));
        clearPending(branch);
        partnerRepository.save(branch);
    }

    @Override
    @Transactional
    public void rejectPendingChange(Integer rootPartnerId, Integer branchId) {
        Partner branch = findChild(rootPartnerId, branchId);
        if (branch.getPendingBankAccountsSubmittedAt() == null) throw new BusinessException("No pending bank account change.");
        deleteQrFilesMissingFrom(branch.getPendingBankAccounts(), branch.getBankAccounts());
        clearPending(branch);
        partnerRepository.save(branch);
    }

    // ──────────────────── Private helpers ────────────────────

    private Partner findPartner(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found."));
    }

    private Partner findChild(Integer rootPartnerId, Integer branchId) {
        Partner root = findPartner(rootPartnerId);
        if (root.getParentId() != null) throw new BusinessException("Only the root tenant can review bank account changes.");
        Partner branch = findPartner(branchId);
        if (!rootPartnerId.equals(branch.getParentId())) throw new BusinessException("Branch does not belong to this root tenant.");
        return branch;
    }

    private void clearPending(Partner branch) {
        branch.setPendingBankAccounts(new ArrayList<>());
        branch.setPendingBankAccountsSubmittedAt(null);
    }

    /** Delete QR files owned only by the discarded/replaced list. */
    private void deleteQrFilesMissingFrom(List<BankAccount> source, List<BankAccount> retained) {
        Set<String> retainedUrls = (retained == null ? List.<BankAccount>of() : retained).stream()
                .map(BankAccount::qrCodeUrl)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        (source == null ? List.<BankAccount>of() : source).stream()
                .map(BankAccount::qrCodeUrl)
                .filter(Objects::nonNull)
                .filter(url -> !retainedUrls.contains(url))
                .distinct()
                .forEach(fileService::deleteFile);
    }

    private boolean containsQrUrl(List<BankAccount> banks, String url) {
        return banks != null && banks.stream().anyMatch(bank -> Objects.equals(bank.qrCodeUrl(), url));
    }

    /** Management UI of a branch edits its latest proposal; payment reads active accounts separately. */
    private List<BankAccount> workingBankAccounts(Partner partner) {
        if (partner.getParentId() != null && partner.getPendingBankAccountsSubmittedAt() != null) {
            return partner.getPendingBankAccounts() == null ? List.of() : partner.getPendingBankAccounts();
        }
        return partner.getBankAccounts() == null ? List.of() : partner.getBankAccounts();
    }

    private void assertProjectedQuota(Partner branch, List<BankAccount> proposed) {
        var quota = quotaValidator.resolve(QuotaResource.BANK_ACCOUNT, branch.getId());
        if (quota.unlimited()) return;
        int activeBranchCount = branch.getBankAccounts() == null ? 0 : branch.getBankAccounts().size();
        int proposedCount = proposed == null ? 0 : proposed.size();
        long projected = quota.current() - activeBranchCount + proposedCount;
        if (projected > quota.limit()) {
            throw new BusinessException(quota.buildMessage());
        }
    }

    private void guardIndex(List<BankAccount> banks, int index) {
        if (index < 0 || index >= banks.size()) {
            throw new BusinessException("Bank account at index %d not found.".formatted(index));
        }
    }

    private String uploadQrImage(MultipartFile qrImage) {
        if (qrImage == null || qrImage.isEmpty()) return null;
        return fileService.saveFile(qrImage, "partner/ImgBank");
    }

    private List<BankAccountDetail> toDetailList(List<BankAccount> banks) {
        if (banks == null) return List.of();
        return IntStream.range(0, banks.size())
                .mapToObj(i -> toDetail(banks.get(i), i))
                .toList();
    }

    private BankAccountDetail toDetail(BankAccount b, int index) {
        return new BankAccountDetail(
                index,
                b.bankAccountNumber(),
                b.bankName(),
                b.accountHolder(),
                b.qrCodeUrl(),
                b.active(),
                b.bankBin()
        );
    }
}
