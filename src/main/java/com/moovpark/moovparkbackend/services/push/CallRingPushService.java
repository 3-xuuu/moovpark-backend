package com.moovpark.moovparkbackend.services.push;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.DeviceToken;
import com.moovpark.moovparkbackend.repositories.DeviceTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * CallRingPushService — đẩy "chuông gọi" killed-state tới thiết bị callee qua
 * FCM data (Android) + APNs VoIP/PushKit (iOS). Thay cho OneSignal banner ở luồng
 * cuộc gọi (OneSignal KHÔNG gửi được VoIP).
 *
 * <h3>WHY tự ký token thay vì SDK Firebase/APNs:</h3>
 * Tránh thêm dependency nặng (firebase-admin) — chỉ dùng {@link HttpClient}
 * (HTTP/2 sẵn trong JDK) + tự build JWT:
 * <ul>
 *   <li><b>FCM HTTP v1</b>: OAuth2 access token ký RS256 bằng private key của
 *       service account → gọi {@code fcm.googleapis.com/v1/.../messages:send}.</li>
 *   <li><b>APNs VoIP</b>: JWT ES256 (key .p8) → POST HTTP/2 tới
 *       {@code api.push.apple.com/3/device/{voipToken}} với
 *       {@code apns-push-type: voip}.</li>
 * </ul>
 *
 * <p>Toàn bộ no-op khi chưa cấu hình (giống pattern OneSignal) → an toàn ở dev.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CallRingPushService {

    private final DeviceTokenRepository deviceTokenRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_2)
            .connectTimeout(java.time.Duration.ofSeconds(10))
            .build();

    // ── FCM config ──
    // 2 project Firebase RIÊNG cho family/teacher (2 package name khác nhau:
    // com.moovpark.family / com.moovpark.teacher) — 1 service-account JSON không
    // gửi chéo được, FCM trả lỗi mismatched-credential/SenderId cho app không
    // thuộc project đó. Chọn cặp field theo calleeIsTeacher ở mỗi lần gửi.
    @Value("${push.fcm.project-id-family:${push.fcm.project-id:}}")
    private String fcmProjectIdFamily;
    @Value("${push.fcm.service-account-json-family:${push.fcm.service-account-json:}}")
    private String fcmServiceAccountJsonFamily;
    @Value("${push.fcm.project-id-teacher:}")
    private String fcmProjectIdTeacher;
    @Value("${push.fcm.service-account-json-teacher:}")
    private String fcmServiceAccountJsonTeacher;

    // ── APNs config ──
    @Value("${push.apns.key-id:}")
    private String apnsKeyId;
    @Value("${push.apns.team-id:}")
    private String apnsTeamId;
    @Value("${push.apns.private-key:}")
    private String apnsPrivateKeyPem;
    @Value("${push.apns.production:false}")
    private boolean apnsProduction;
    @Value("${push.apns.bundle-id-teacher:}")
    private String apnsBundleTeacher;
    @Value("${push.apns.bundle-id-parent:}")
    private String apnsBundleParent;

    // Cache token ngắn hạn (tránh ký lại mỗi push) — 1 cache RIÊNG mỗi project,
    // trộn chung sẽ ký nhầm OAuth2 access token của app này đem gọi app kia.
    private volatile String fcmAccessTokenFamily;
    private volatile Instant fcmAccessExpiryFamily = Instant.EPOCH;
    private volatile String fcmAccessTokenTeacher;
    private volatile Instant fcmAccessExpiryTeacher = Instant.EPOCH;
    private volatile String apnsJwt;
    private volatile Instant apnsJwtIssuedAt = Instant.EPOCH;

    /**
     * Đẩy chuông gọi tới mọi thiết bị của callee. Fire-and-forget: lỗi 1 thiết bị
     * không chặn thiết bị khác / luồng caller.
     *
     * @return số thiết bị gửi thành công (để caller quyết có cần fallback OneSignal).
     */
    public int sendCallRing(String calleeUserId, boolean calleeIsTeacher,
                            String callerName, String callId, String roomName) {
        Integer uid;
        try {
            uid = Integer.valueOf(calleeUserId.trim());
        } catch (Exception e) {
            return 0;
        }
        List<DeviceToken> tokens = deviceTokenRepository.findByUserId(uid);
        if (tokens.isEmpty()) return 0;

        String caller = (callerName == null || callerName.isBlank()) ? "MoovPark" : callerName;
        int ok = 0;
        for (DeviceToken t : tokens) {
            try {
                if ("VOIP".equalsIgnoreCase(t.getTokenType())) {
                    if (sendApnsVoip(t.getToken(), calleeIsTeacher, caller, callId, roomName)) ok++;
                } else { // FCM
                    if (sendFcm(t.getToken(), calleeIsTeacher, caller, callId, roomName)) ok++;
                }
            } catch (Exception ex) {
                log.warn("CallRing push fail (type={} userId={}): {}", t.getTokenType(), uid, ex.getMessage());
            }
        }
        return ok;
    }

    /**
     * Đẩy "huỷ chuông / cuộc gọi nhỡ" tới callee khi caller cúp.
     *
     * <p>Gửi FCM với 2 lớp:
     * <ul>
     *   <li><b>data</b>: {@code type=call_cancelled} → app đang chạy tự tắt CallKit.</li>
     *   <li><b>notification</b>: "Cuộc gọi nhỡ từ callerName" → Android hiện trong
     *       notification tray khi máy tắt; iOS FCM token cũng nhận (không phải VoIP).</li>
     * </ul>
     * KHÔNG gửi VoIP iOS: 1 VoIP push BẮT BUỘC report call mới → sẽ ring thay vì tắt.
     * </p>
     */
    public void sendCallEnd(String calleeUserId, boolean calleeIsTeacher, String callId, String callerName) {
        Integer uid;
        try {
            uid = Integer.valueOf(calleeUserId.trim());
        } catch (Exception e) {
            return;
        }
        String caller = (callerName == null || callerName.isBlank()) ? "MoovPark" : callerName;
        for (DeviceToken t : deviceTokenRepository.findByUserId(uid)) {
            if ("VOIP".equalsIgnoreCase(t.getTokenType())) continue;
            try {
                sendFcmMissedCall(t.getToken(), calleeIsTeacher, caller, callId);
            } catch (Exception ex) {
                log.warn("CallEnd push fail (userId={}): {}", uid, ex.getMessage());
            }
        }
    }

    // ──────────────────── FCM HTTP v1 (Android) ────────────────────
    private boolean sendFcm(String deviceToken, boolean isTeacher, String caller, String callId, String roomName) throws Exception {
        // Data-only (KHÔNG notification) để background handler chạy & tự bật CallKit.
        return sendFcmData(deviceToken, isTeacher, Map.of(
                "type", "incoming_call",
                "callId", nz(callId),
                "roomName", nz(roomName),
                "callerName", caller));
    }

    /**
     * FCM "missed call" — notification block (hiện trong tray khi offline) + data block
     * (app đang chạy tự xử lý endCall). Dùng cho call_cancelled thay data-only.
     */
    private boolean sendFcmMissedCall(String deviceToken, boolean isTeacher, String callerName, String callId) throws Exception {
        String accessToken = fcmAccessToken(isTeacher);
        String projectId = fcmProjectId(isTeacher);
        if (accessToken == null || projectId == null || projectId.isBlank()) return false;

        Map<String, Object> message = Map.of(
                "message", Map.of(
                        "token", deviceToken,
                        "android", Map.of("priority", "high"),
                        "notification", Map.of(
                                "title", "Missed call",
                                "body", callerName + " called you"),
                        "apns", Map.of(
                                "payload", Map.of(
                                        "aps", Map.of(
                                                "alert", Map.of(
                                                        "title", "Missed call",
                                                        "body", callerName + " called you"),
                                                "sound", "default"))),
                        "data", Map.of(
                                "type", "call_cancelled",
                                "callId", nz(callId),
                                "callerName", callerName)));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("https://fcm.googleapis.com/v1/projects/" + projectId + "/messages:send"))
                .header("Authorization", "Bearer " + accessToken)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(message), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() / 100 == 2) return true;
        if (res.statusCode() == 404 || res.body() != null && res.body().contains("UNREGISTERED")) {
            deviceTokenRepository.findAllByToken(deviceToken).forEach(deviceTokenRepository::delete);
        }
        log.warn("FCM missed-call non-2xx ({}): {}", res.statusCode(), res.body());
        return false;
    }

    /** Gửi 1 FCM data message (priority=high) tới 1 device token, đúng project của app callee. */
    private boolean sendFcmData(String deviceToken, boolean isTeacher, Map<String, Object> data) throws Exception {
        String accessToken = fcmAccessToken(isTeacher);
        String projectId = fcmProjectId(isTeacher);
        if (accessToken == null || projectId == null || projectId.isBlank()) return false;

        Map<String, Object> message = Map.of(
                "message", Map.of(
                        "token", deviceToken,
                        "android", Map.of("priority", "high"),
                        "data", data));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("https://fcm.googleapis.com/v1/projects/" + projectId + "/messages:send"))
                .header("Authorization", "Bearer " + accessToken)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(message), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() / 100 == 2) return true;
        // 404/400 UNREGISTERED → token chết: dọn để không gửi lại.
        if (res.statusCode() == 404 || res.body() != null && res.body().contains("UNREGISTERED")) {
            deviceTokenRepository.findAllByToken(deviceToken).forEach(deviceTokenRepository::delete);
        }
        log.warn("FCM send non-2xx ({}): {}", res.statusCode(), res.body());
        return false;
    }

    private String fcmProjectId(boolean isTeacher) {
        return isTeacher ? fcmProjectIdTeacher : fcmProjectIdFamily;
    }

    private String fcmServiceAccountJson(boolean isTeacher) {
        return isTeacher ? fcmServiceAccountJsonTeacher : fcmServiceAccountJsonFamily;
    }

    /**
     * OAuth2 access token cho FCM v1 (cache ~55'), RIÊNG mỗi project family/teacher.
     * 2 app Android khác package name (com.moovpark.family / com.moovpark.teacher)
     * đăng ký ở 2 Firebase project khác nhau — ký access token bằng service
     * account của project sai sẽ gửi tới sai audience/mismatched-credential.
     */
    private String fcmAccessToken(boolean isTeacher) throws Exception {
        return isTeacher ? fcmAccessTokenTeacher() : fcmAccessTokenFamily();
    }

    private synchronized String fcmAccessTokenFamily() throws Exception {
        if (fcmAccessTokenFamily != null && Instant.now().isBefore(fcmAccessExpiryFamily.minusSeconds(60))) {
            return fcmAccessTokenFamily;
        }
        String[] tok = mintFcmAccessToken(fcmServiceAccountJson(false));
        if (tok == null) return null;
        fcmAccessTokenFamily = tok[0];
        fcmAccessExpiryFamily = Instant.now().plusSeconds(Long.parseLong(tok[1]));
        return fcmAccessTokenFamily;
    }

    private synchronized String fcmAccessTokenTeacher() throws Exception {
        if (fcmAccessTokenTeacher != null && Instant.now().isBefore(fcmAccessExpiryTeacher.minusSeconds(60))) {
            return fcmAccessTokenTeacher;
        }
        String[] tok = mintFcmAccessToken(fcmServiceAccountJson(true));
        if (tok == null) return null;
        fcmAccessTokenTeacher = tok[0];
        fcmAccessExpiryTeacher = Instant.now().plusSeconds(Long.parseLong(tok[1]));
        return fcmAccessTokenTeacher;
    }

    /** @return {accessToken, expiresInSeconds} hoặc null nếu chưa cấu hình / lỗi. */
    private String[] mintFcmAccessToken(String serviceAccountJson) throws Exception {
        if (serviceAccountJson == null || serviceAccountJson.isBlank()) return null;
        String json = serviceAccountJson.trim();
        if (json.startsWith("'") && json.endsWith("'")) {
            json = json.substring(1, json.length() - 1);
        } else if (json.startsWith("\"") && json.endsWith("\"")) {
            json = json.substring(1, json.length() - 1);
        }
        JsonNode sa = objectMapper.readTree(json);
        String clientEmail = sa.get("client_email").asText();
        String tokenUri = sa.has("token_uri") ? sa.get("token_uri").asText() : "https://oauth2.googleapis.com/token";
        PrivateKey rsaKey = loadPrivateKey(sa.get("private_key").asText(), "RSA");

        long now = Instant.now().getEpochSecond();
        String header = b64(objectMapper.writeValueAsBytes(Map.of("alg", "RS256", "typ", "JWT")));
        String claims = b64(objectMapper.writeValueAsBytes(Map.of(
                "iss", clientEmail,
                "scope", "https://www.googleapis.com/auth/firebase.messaging",
                "aud", tokenUri,
                "iat", now,
                "exp", now + 3600)));
        String signingInput = header + "." + claims;
        String jwt = signingInput + "." + b64(signRsa(rsaKey, signingInput));

        String form = "grant_type=urn:ietf:params:oauth:grant-type:jwt-bearer&assertion=" + jwt;
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(tokenUri))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() / 100 != 2) {
            log.warn("FCM OAuth2 token non-2xx ({}): {}", res.statusCode(), res.body());
            return null;
        }
        JsonNode tok = objectMapper.readTree(res.body());
        String accessToken = tok.get("access_token").asText();
        long expiresIn = tok.has("expires_in") ? tok.get("expires_in").asLong() : 3600;
        return new String[]{accessToken, String.valueOf(expiresIn)};
    }

    // ──────────────────── APNs VoIP (iOS PushKit) ────────────────────
    private boolean sendApnsVoip(String voipToken, boolean calleeIsTeacher,
                                 String caller, String callId, String roomName) throws Exception {
        String jwt = apnsJwt();
        if (jwt == null) return false;
        String bundle = calleeIsTeacher ? apnsBundleTeacher : apnsBundleParent;
        if (bundle == null || bundle.isBlank()) return false;

        String host = apnsProduction ? "https://api.push.apple.com" : "https://api.sandbox.push.apple.com";
        Map<String, Object> payload = Map.of(
                "aps", Map.of(),
                "type", "incoming_call",
                "callId", nz(callId),
                "roomName", nz(roomName),
                "callerName", caller);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(host + "/3/device/" + voipToken))
                .header("authorization", "bearer " + jwt)
                .header("apns-topic", bundle + ".voip")
                .header("apns-push-type", "voip")
                .header("apns-priority", "10")
                .header("apns-expiration", "0")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() / 100 == 2) return true;
        // 410 BadDeviceToken/Unregistered → dọn token chết.
        if (res.statusCode() == 410 || res.body() != null && res.body().contains("BadDeviceToken")) {
            deviceTokenRepository.findAllByToken(voipToken).forEach(deviceTokenRepository::delete);
        }
        log.warn("APNs VoIP non-2xx ({}): {}", res.statusCode(), res.body());
        return false;
    }

    /** JWT ES256 cho APNs (cache ~50', Apple yêu cầu ≤ 1h). */
    private synchronized String apnsJwt() throws Exception {
        if (apnsKeyId == null || apnsKeyId.isBlank() || apnsTeamId == null || apnsTeamId.isBlank()
                || apnsPrivateKeyPem == null || apnsPrivateKeyPem.isBlank()) {
            return null;
        }
        if (apnsJwt != null && Instant.now().isBefore(apnsJwtIssuedAt.plusSeconds(3000))) {
            return apnsJwt;
        }
        PrivateKey ecKey = loadPrivateKey(apnsPrivateKeyPem, "EC");
        long now = Instant.now().getEpochSecond();
        String header = b64(objectMapper.writeValueAsBytes(Map.of("alg", "ES256", "kid", apnsKeyId)));
        String claims = b64(objectMapper.writeValueAsBytes(Map.of("iss", apnsTeamId, "iat", now)));
        String signingInput = header + "." + claims;
        apnsJwt = signingInput + "." + b64(es256ToJose(signEcdsa(ecKey, signingInput)));
        apnsJwtIssuedAt = Instant.now();
        return apnsJwt;
    }

    // ──────────────────── Crypto helpers ────────────────────
    private static PrivateKey loadPrivateKey(String pem, String algo) throws Exception {
        String clean = pem
                .replaceAll("-+BEGIN[^-]+-+", "")
                .replaceAll("-+END[^-]+-+", "")
                .replace("'", "")
                .replace("\"", "")
                .replaceAll("\\s", "");
        byte[] der = Base64.getDecoder().decode(clean);
        return KeyFactory.getInstance(algo).generatePrivate(new PKCS8EncodedKeySpec(der));
    }

    private static byte[] signRsa(PrivateKey key, String data) throws Exception {
        Signature s = Signature.getInstance("SHA256withRSA");
        s.initSign(key);
        s.update(data.getBytes(StandardCharsets.UTF_8));
        return s.sign();
    }

    private static byte[] signEcdsa(PrivateKey key, String data) throws Exception {
        Signature s = Signature.getInstance("SHA256withECDSA");
        s.initSign(key);
        s.update(data.getBytes(StandardCharsets.UTF_8));
        return s.sign();
    }

    /**
     * JDK trả ECDSA signature dạng DER (ASN.1 SEQUENCE{r,s}); JWT ES256 cần raw
     * R||S mỗi phần 32 byte. Chuyển đổi tại đây.
     */
    private static byte[] es256ToJose(byte[] der) {
        // DER: 0x30 len 0x02 rlen r 0x02 slen s
        int rLen = der[3];
        int rStart = 4;
        int sLen = der[4 + rLen + 1];
        int sStart = 4 + rLen + 2;
        byte[] out = new byte[64];
        copyFixed(der, rStart, rLen, out, 0);
        copyFixed(der, sStart, sLen, out, 32);
        return out;
    }

    /** Chép r/s (có thể có byte 0x00 dẫn đầu hoặc ngắn hơn 32) canh phải về 32 byte. */
    private static void copyFixed(byte[] src, int srcPos, int len, byte[] dst, int dstOffset) {
        if (len > 32) { // bỏ byte 0x00 dẫn đầu của số dương
            srcPos += (len - 32);
            len = 32;
        }
        System.arraycopy(src, srcPos, dst, dstOffset + (32 - len), len);
    }

    private static String b64(byte[] data) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(data);
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
