package dev.sleep.auth;
public record AccountSession(Account account, MinecraftAccessToken minecraftToken, String clientId) {}
