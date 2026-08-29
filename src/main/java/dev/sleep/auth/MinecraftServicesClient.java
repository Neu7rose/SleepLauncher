package dev.sleep.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.sleep.BuildInfo;
import dev.sleep.storage.JsonSupport;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public final class MinecraftServicesClient {
    private static final URI LOGIN = URI.create("https://api.minecraftservices.com/launcher/login");
    private static final String ENTITLEMENTS_BASE = "https://api.minecraftservices.com/entitlements/license?requestId=";
    private static final URI PROFILE = URI.create("https://api.minecraftservices.com/minecraft/profile");
    private static final int MAX_ERROR_BODY = 1200;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private final ObjectMapper mapper = JsonSupport.mapper();

    public MinecraftAccessToken login(XstsToken xsts) throws IOException, InterruptedException {
        ObjectNode body = mapper.createObjectNode();
        body.put("xtoken", "XBL3.0 x=" + xsts.userHash() + ";" + xsts.token());
        body.put("platform", "PC_LAUNCHER");

        HttpRequest request = HttpRequest.newBuilder(LOGIN)
                .timeout(Duration.ofSeconds(30))
                .header("User-Agent", userAgent())
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> raw = send(request);

        if (raw.statusCode() != 200) {
            String safeBody = sanitizeErrorBody(raw.body());
            if (raw.statusCode() == 403 && safeBody.toLowerCase().contains("invalid app registration")) {
                throw new MinecraftAppRegistrationException(raw.statusCode(), safeBody);
            }
            throw new MinecraftServicesLoginException(raw.statusCode(), safeBody);
        }

        JsonNode root = mapper.readTree(raw.body());
        String token = required(root, "access_token");
        long expires = root.path("expires_in").asLong(86400);
        return new MinecraftAccessToken(token, Instant.now().plusSeconds(expires));
    }

    public boolean ownsMinecraft(MinecraftAccessToken token) throws IOException, InterruptedException {
        URI entitlements = URI.create(ENTITLEMENTS_BASE + UUID.randomUUID());
        HttpResponse<String> raw = authorized(entitlements, token);
        if (raw.statusCode() != 200) {
            throw new IOException("Minecraft entitlements HTTP " + raw.statusCode() + responseDetail(raw.body()));
        }
        JsonNode root = mapper.readTree(raw.body());
        for (JsonNode item : root.path("items")) {
            String name = item.path("name").asText("");
            if (name.equals("game_minecraft") || name.equals("product_minecraft")) return true;
        }
        return false;
    }

    public MinecraftProfile profile(MinecraftAccessToken token) throws IOException, InterruptedException {
        HttpResponse<String> raw = authorized(PROFILE, token);
        if (raw.statusCode() == 404) throw new IOException("Minecraft Java profile was not found for this account");
        if (raw.statusCode() != 200) {
            throw new IOException("Minecraft profile HTTP " + raw.statusCode() + responseDetail(raw.body()));
        }
        JsonNode root = mapper.readTree(raw.body());
        return new MinecraftProfile(required(root, "id"), required(root, "name"));
    }

    private String sanitizeErrorBody(String body) {
        if (body == null || body.isBlank()) return "";
        String compact = body.strip();
        // A Minecraft Services error should not contain our request credentials, but
        // redact common token shapes defensively before exposing diagnostics in the UI.
        compact = compact.replaceAll("(?i)Bearer\\s+[A-Za-z0-9._~+\\-/=]+", "Bearer <redacted>");
        compact = compact.replaceAll("(?i)XBL3\\.0\\s+x=[^;\\s]+;[^\\s]+", "XBL3.0 <redacted>");
        if (compact.length() > MAX_ERROR_BODY) compact = compact.substring(0, MAX_ERROR_BODY) + "…";
        return compact;
    }

    private String responseDetail(String body) {
        if (body == null || body.isBlank()) return "";
        try {
            JsonNode root = mapper.readTree(body);
            String message = root.path("errorMessage").asText(
                    root.path("message").asText(root.path("error").asText("")));
            return message.isBlank() ? "" : " (" + message + ")";
        } catch (Exception ignored) {
            return "";
        }
    }

    private HttpResponse<String> authorized(URI uri, MinecraftAccessToken token) throws IOException, InterruptedException {
        return send(HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(30))
                .header("User-Agent", userAgent())
                .header("Authorization", "Bearer " + token.token())
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .GET()
                .build());
    }

    private HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException {
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String userAgent() {
        return "SleepLauncher/" + BuildInfo.VERSION;
    }

    private String required(JsonNode root, String field) throws IOException {
        String value = root.path(field).asText(null);
        if (value == null || value.isBlank()) throw new IOException("Minecraft Services response missing " + field);
        return value;
    }
}
