package com.moovpark.moovparkbackend.integration.whatsapp;

/** Cổng gửi tin WhatsApp Cloud API. */
public interface WhatsAppGateway {

    record SendResult(String messageId) {}

    /** Gửi tin chữ tới số WhatsApp (wa_id) của khách. */
    SendResult sendText(String waUserId, String text);
}
