package dev.sleep.auth;
import java.time.Instant;
public final class MinecraftAccessToken {private final String token;private final Instant expiresAt;public MinecraftAccessToken(String token,Instant expiresAt){this.token=token;this.expiresAt=expiresAt;}public String token(){return token;}public Instant expiresAt(){return expiresAt;}@Override public String toString(){return "MinecraftAccessToken[REDACTED]";}}
