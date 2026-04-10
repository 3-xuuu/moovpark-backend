package com.moovpark.moovparkbackend.services;

public interface PasswordGeneratorService {
    String generate(int length);
    String generate();

}
