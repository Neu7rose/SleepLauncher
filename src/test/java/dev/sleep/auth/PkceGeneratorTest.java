package dev.sleep.auth;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PkceGeneratorTest {
    @Test
    void challengeIsS256OfVerifier() throws Exception {
        PkcePair pair = new PkceGenerator().generate();
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(pair.verifier().getBytes(StandardCharsets.US_ASCII));
        String expected = Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        assertEquals(expected, pair.challenge());
        assertTrue(pair.verifier().length() >= 43);
    }

    @Test
    void verifierIsNotReused() {
        PkceGenerator generator = new PkceGenerator();
        assertNotEquals(generator.generate().verifier(), generator.generate().verifier());
    }
}
