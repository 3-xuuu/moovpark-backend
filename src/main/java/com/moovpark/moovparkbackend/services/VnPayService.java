package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.dto.*;

import com.moovpark.moovparkbackend.utils.VnPayLibrary;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

public interface VnPayService {
    String createPaymentUrl(HttpServletRequest request, String orderId, long amountInVnd);
    boolean validateSignature(Map<String, String> responseData, String secureHash);

}
