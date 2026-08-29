package dev.sleep.download;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

final class ChecksumVerifierTest {
    @TempDir Path temp;
    @Test void sha256RoundTrip() throws Exception {
        Path file = temp.resolve("test.bin");
        Files.writeString(file, "Sleep Launcher");
        ChecksumVerifier verifier = new ChecksumVerifier();
        String hash = verifier.calculate(file, ChecksumAlgorithm.SHA256);
        assertTrue(verifier.verify(file, new Checksum(ChecksumAlgorithm.SHA256, hash)));
    }
}
