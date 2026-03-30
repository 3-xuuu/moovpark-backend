package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.dto.*;

import com.moovpark.moovparkbackend.models.Wallet;
import com.moovpark.moovparkbackend.models.WalletTransaction;
import com.moovpark.moovparkbackend.repositories.WalletRepository;
import com.moovpark.moovparkbackend.repositories.WalletTransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

public interface WalletService {
    Wallet deposit(Integer partnerId, BigDecimal amount,
                          String description, String referenceId);
    Wallet withdraw(Integer partnerId, BigDecimal amount,
                           String description, String referenceId);
    void transfer(Integer senderPartnerId, Integer recipientPartnerId,
                         BigDecimal amount, String description);
    Page<WalletTransaction> getTransactions(Integer partnerId, String filter,
                                                    String type, int page, int size);
    Map<String, Object> getStatistics(Integer partnerId);
    Wallet getOrCreate(Integer partnerId);

}
