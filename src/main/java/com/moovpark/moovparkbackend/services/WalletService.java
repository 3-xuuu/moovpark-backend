package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.WalletResponses.TransactionSummary;
import com.moovpark.moovparkbackend.dto.response.WalletResponses.WalletStatistics;
import com.moovpark.moovparkbackend.dto.response.WalletResponses.WalletSummary;
import org.springframework.data.domain.Page;

import java.math.BigDecimal;

public interface WalletService {

    WalletSummary getOrCreate(Integer partnerId);

    WalletSummary deposit(Integer partnerId, BigDecimal amount,
                          String description, String referenceId);

    WalletSummary withdraw(Integer partnerId, BigDecimal amount,
                           String description, String referenceId);

    void transfer(Integer senderPartnerId, Integer recipientPartnerId,
                  BigDecimal amount, String description);

    Page<TransactionSummary> getTransactions(Integer partnerId, String filter,
                                             String type, int page, int size);

    WalletStatistics getStatistics(Integer partnerId);
}
