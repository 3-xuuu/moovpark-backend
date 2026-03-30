package com.moovpark.moovparkbackend.services;

import org.springframework.stereotype.Service;
import java.security.SecureRandom;

public interface PasswordGeneratorService {
    String generate(int length);
    String generate();

}
