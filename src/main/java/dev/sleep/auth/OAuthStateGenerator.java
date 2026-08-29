package dev.sleep.auth;

import java.security.SecureRandom;
import java.util.Base64;

public final class OAuthStateGenerator {
    private final SecureRandom random = new SecureRandom();
    public String generate() { byte[] bytes=new byte[32];random.nextBytes(bytes);return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes); }
}
