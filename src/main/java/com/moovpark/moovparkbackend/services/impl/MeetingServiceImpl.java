package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.dto.*;

import com.moovpark.moovparkbackend.services.MeetingService;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Map;

/**
 * MeetingService - Zoom API integration.
 * Tương đương với MeetingService trong C#
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MeetingServiceImpl implements MeetingService {

    @Value("${app.zoom.client-id}")
    private String clientId;

    @Value("${app.zoom.client-secret}")
    private String clientSecret;

    @Value("${app.zoom.account-id}")
    private String accountId;

    private final RestTemplate restTemplate;

    private String accessToken = null;
    private long tokenExpiresAt = 0; // Epoch in seconds

    /**
     * Lấy Zoom Server-to-Server OAuth Token (Account Credentials Request)
     */
    private synchronized void refreshTokenIfNeeded() {
        if (accessToken != null && System.currentTimeMillis() / 1000 < tokenExpiresAt - 60) {
            return; // Token is valid for at least another 60 secs
        }

        try {
            String credentials = clientId + ":" + clientSecret;
            String base64Credentials = Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            headers.set("Authorization", "Basic " + base64Credentials);

            MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
            body.add("grant_type", "account_credentials");
            body.add("account_id", accountId);

            HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.postForEntity("https://zoom.us/oauth/token", request, Map.class);
            Map<String, Object> respBody = response.getBody();

            if (respBody != null && respBody.containsKey("access_token")) {
                this.accessToken = (String) respBody.get("access_token");
                Integer expiresIn = (Integer) respBody.get("expires_in");
                this.tokenExpiresAt = (System.currentTimeMillis() / 1000) + expiresIn;
                log.info("Zoom token refreshed successfully.");
            } else {
                log.error("Failed to extract token from Zoom OAuth response.");
            }
        } catch (Exception ex) {
            log.error("Error asking for Zoom token: ", ex);
            throw new RuntimeException("Zoom Token error", ex);
        }
    }

    /**
     * Schedule a meeting in Zoom
     *
     * @param topic            Topic name
     * @param startTime        LocalDateTime of the start
     * @param durationMinutes  Duration in minutes
     * @param hostVideo        Host video on
     * @param participantVideo Participant video on
     * @return Output string with Meeting ID and Joining Link, like in C# implementation
     */
    public String scheduleMeeting(String topic, LocalDateTime startTime, int durationMinutes,
                                  boolean hostVideo, boolean participantVideo) {
        refreshTokenIfNeeded();

        String url = "https://api.zoom.us/v2/users/me/meetings";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + accessToken);

        // Zoom expects UTC time formatted like "yyyy-MM-dd'T'HH:mm:ss'Z'"
        // Using +7 timezone as "Asia/Ho_Chi_Minh" is passed.
        String formattedStart = startTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));

        Map<String, Object> settings = Map.of(
            "host_video", hostVideo,
            "participant_video", participantVideo,
            "join_before_host", false,
            "mute_upon_entry", true,
            "waiting_room", true
        );

        Map<String, Object> payload = Map.of(
            "topic", topic,
            "type", 2, // 2 = Scheduled meeting
            "start_time", formattedStart,
            "duration", durationMinutes,
            "timezone", "Asia/Ho_Chi_Minh",
            "settings", settings
        );

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(payload, headers);

        try {
            ResponseEntity<ZoomMeetingResponse> response = restTemplate.postForEntity(url, request, ZoomMeetingResponse.class);
            ZoomMeetingResponse resBody = response.getBody();

            if (resBody != null && resBody.id != null) {
                return String.format("Meeting created!\nID: %s\nJoin URL: %s\nHost Start URL: %s",
                                     resBody.id, resBody.joinUrl, resBody.startUrl);
            }
        } catch (Exception ex) {
            log.error("Zoom API Error: ", ex);
            throw new RuntimeException("Zoom API error", ex);
        }
        return "Meeting scheduling failed.";
    }

    private static class ZoomMeetingResponse {
        @JsonProperty("id")
        public Long id;

        @JsonProperty("join_url")
        public String joinUrl;

        @JsonProperty("start_url")
        public String startUrl;
    }
}
