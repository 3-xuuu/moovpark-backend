package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.SaveBankAccountRequest;
import com.moovpark.moovparkbackend.dto.response.BankAccountResponses;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * BankAccountService — CRUD on Partner.bankAccounts JSONB array.
 * WHY: .NET used separate PartnerBankInfo table. Java consolidates to JSONB
 * since bank accounts share lifecycle with Partner (max 1-2 records).
 */
public interface BankAccountService {

    List<BankAccountResponses.BankAccountDetail> listBankAccounts(Integer partnerId);

    BankAccountResponses.BankAccountDetail getBankAccount(Integer partnerId, int index);

    void saveBankAccount(SaveBankAccountRequest request, MultipartFile qrImage, Integer partnerId);

    void deleteBankAccount(Integer partnerId, int index);
}
