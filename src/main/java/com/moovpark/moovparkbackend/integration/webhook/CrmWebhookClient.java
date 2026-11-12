package com.moovpark.moovparkbackend.integration.webhook;

/** Gửi một tin ngắn tới webhook ngoài (Slack/Teams). Tách interface để test không cần mạng. */
public interface CrmWebhookClient {

    void post(String url, String text);
}
