package com.moovpark.moovparkbackend.services;

public interface QRCodeService {
    String generateQrCode(String text);
    byte[] generateQrCodeBytes(String text);

}
