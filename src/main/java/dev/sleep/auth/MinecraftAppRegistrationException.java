package dev.sleep.auth;

public final class MinecraftAppRegistrationException extends MinecraftServicesLoginException {
    public MinecraftAppRegistrationException(int statusCode, String responseBody) {
        super(statusCode, responseBody);
    }
}
