package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;

public interface AuthService {
    LoginResult loginForApp(String username, String rawPassword, String clientType);
    LoginResult loginForWeb(String username, String rawPassword);
    void resetParentPasswordByEmail(String email);
    Optional<String> resetPasswordWithLink(String email, String baseUrl);

}
