package dev.sleep.auth;

import java.io.IOException;

public class MinecraftServicesLoginException extends IOException {
    private final int statusCode;
    private final String responseBody;

    public MinecraftServicesLoginException(int statusCode, String responseBody) {
        super(buildMessage(statusCode, responseBody));
        this.statusCode = statusCode;
        this.responseBody = responseBody == null ? "" : responseBody;
    }

    public int statusCode() {
        return statusCode;
    }

    public String responseBody() {
        return responseBody;
    }

    public String diagnosticDetails() {
        StringBuilder out = new StringBuilder();
        out.append("Endpoint: https://api.minecraftservices.com/launcher/login\n");
        out.append("HTTP: ").append(statusCode).append('\n');
        if (!responseBody.isBlank()) {
            out.append("Resposta:\n").append(responseBody);
        } else {
            out.append("Resposta: corpo vazio");
        }
        return out.toString();
    }

    private static String buildMessage(int statusCode, String responseBody) {
        String detail = responseBody == null ? "" : responseBody.strip();
        if (detail.length() > 180) detail = detail.substring(0, 180) + "…";
        return "Minecraft Services login HTTP " + statusCode + (detail.isBlank() ? "" : " (" + detail + ")");
    }
}
