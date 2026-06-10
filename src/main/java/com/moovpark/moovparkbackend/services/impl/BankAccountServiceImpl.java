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
import java.util.stream.IntStream;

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
        return toDetailList(partner.getBankAccounts());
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
        // 1) Thu STK active cua chinh caller truoc (zone tu thu). Index giu nguyen
        //    vi tri trong list goc (toDetailList gan i) de snapshot khop, chi loc active.
        var own = findPartner(partnerId);
        var ownActive = toDetailList(own.getBankAccounts()).stream()
                .filter(BankAccountDetail::active)
                .toList();
        if (!ownActive.isEmpty()) {
            return ownActive;
        }

        // 2) Fallback: zone chua co STK rieng → dung STK root. Root caller khong co
        //    parentId → rootId = chinh no → khong lap vo ich.
        Integer rootId = own.getParentId() != null ? own.getParentId() : own.getId();
        if (rootId.equals(partnerId)) {
            return ownActive; // da la root, khong con cap tren → tra rong
        }
        var root = findPartner(rootId);
        return toDetailList(root.getBankAccounts()).stream()
                .filter(BankAccountDetail::active)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BankAccountDetail getBankAccount(Integer partnerId, int index) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_BANK_ACCOUNTS);
        var partner = findPartner(partnerId);
        guardIndex(partner.getBankAccounts(), index);
        return toDetail(partner.getBankAccounts().get(index), index);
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
        var banks = new ArrayList<>(partner.getBankAccounts());

        String qrUrl = uploadQrImage(qrImage);
        boolean isUpdate = request.index() != null && request.index() >= 0 && request.index() < banks.size();

        // Quota gate (plan_limits): chi chan khi THEM moi tai khoan (sua/replace khong tinh).
        // Trial maxBankAccounts=0 -> chan moi tao; Pro=1; Plus/Enterprise unlimited.
        if (!isUpdate) {
            quotaValidator.assertCanAdd(QuotaResource.BANK_ACCOUNT, partnerId);
        }

        if (isUpdate) {
            var old = banks.get(request.index());
            // WHY: Delete old QR file if a new one is uploaded
            if (qrUrl != null && old.qrCodeUrl() != null) {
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
                request.active()
        );

        if (isUpdate) {
            banks.set(request.index(), bankAccount);
        } else {
            banks.add(bankAccount);
        }

        partner.setBankAccounts(banks);
        partnerRepository.save(partner);

        log.info("Bank account saved for partner={}, isUpdate={}", partnerId, isUpdate);
    }

    @Override
    @Transactional
    public void deleteBankAccount(Integer partnerId, int index) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_BANK_ACCOUNTS);
        var partner = findPartner(partnerId);
        var banks = new ArrayList<>(partner.getBankAccounts());
        guardIndex(banks, index);

        var removed = banks.remove(index);

        // WHY: Delete physical QR file to avoid orphan files
        if (removed.qrCodeUrl() != null) {
            fileService.deleteFile(removed.qrCodeUrl());
        }

        partner.setBankAccounts(banks);
        partnerRepository.save(partner);

        log.info("Bank account deleted: partner={}, index={}", partnerId, index);
    }

    // ──────────────────── Private helpers ────────────────────

    private Partner findPartner(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found."));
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
                b.active()
        );
    }
}
