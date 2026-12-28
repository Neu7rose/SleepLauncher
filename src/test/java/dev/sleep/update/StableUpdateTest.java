package dev.sleep.update;

import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.net.URI;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class StableUpdateTest {
    private UpdateManifest manifest(String version, String channel, String releases) {
        var uri = URI.create(releases + "download/v" + version + "/SleepLauncher-Setup.exe");
        return new UpdateManifest(1, channel, version, "2.0.0", Instant.now(), "",
                new UpdateManifest.PackageInfo(uri, 1024, "a".repeat(64)));
    }

    @Test void onlyStableOfficialReleasesAreAccepted() throws Exception {
        String base = UpdateConfiguration.RELEASES;
        var release = manifest("2.0.1", "stable", base);
        UpdateService.validateStable(release);
        var checker = new UpdateChecker();
        assertEquals(UpdateChecker.State.AVAILABLE, checker.check("2.0.0", release));
        assertEquals(UpdateChecker.State.UP_TO_DATE, checker.check("2.0.1", release));
        assertEquals(UpdateChecker.State.UP_TO_DATE, checker.check("2.0.2", release));
        assertThrows(IOException.class, () -> UpdateService.validateStable(manifest("2.0.1-rc", "stable", base)));
        assertThrows(IOException.class, () -> UpdateService.validateStable(manifest("2.0.1", "beta", base)));
        assertThrows(IOException.class, () -> UpdateService.validateStable(manifest("2.0.1", "stable", "https://github.com/other/repo/releases/")));
    }

    @Test void changingEvenOneByteInvalidatesSignature() throws Exception {
        var pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        var signer = Signature.getInstance("Ed25519");
        byte[] message = {1, 2, 3};
        signer.initSign(pair.getPrivate());
        signer.update(message);
        byte[] signature = signer.sign();
        var verifier = new UpdateSignatureVerifier(pair.getPublic());
        assertTrue(verifier.verify(message, signature));
        message[1] = 4;
        assertFalse(verifier.verify(message, signature));
    }
}
