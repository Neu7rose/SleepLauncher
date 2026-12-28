import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

class SignRelease {
    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args[0]);
        String version = args[1];
        if (!version.matches("(0|[1-9][0-9]{0,8})([.](0|[1-9][0-9]{0,8})){2}")) {
            throw new IllegalArgumentException("Expected a stable version");
        }
        Path installer = dir.resolve("SleepLauncher-Setup.exe");
        long size = Files.size(installer);
        if (size < 2 || size > 536870912) throw new IllegalArgumentException("Invalid installer size");
        var digest = MessageDigest.getInstance("SHA-256");
        try (var stream = new java.security.DigestInputStream(Files.newInputStream(installer), digest)) {
            if (stream.read() != 'M' || stream.read() != 'Z') throw new IllegalArgumentException("Invalid installer");
            stream.transferTo(java.io.OutputStream.nullOutputStream());
        }
        String hash = HexFormat.of().formatHex(digest.digest());
        Path notesPath = dir.resolve("CHANGELOG.md");
        String notes = Files.exists(notesPath) ? Files.readString(notesPath) : "";
        notes = notes.substring(0, Math.min(notes.length(), 1500)).replaceAll("[\\p{Cntrl}&&[^\\n]]", "")
                .replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
        byte[] manifest = """
                {"schemaVersion":1,"channel":"stable","version":"%s","minimumLauncherVersion":"2.0.0",
                 "publishedAt":"%s","changelog":"%s",
                 "packageInfo":{"url":"https://github.com/Neu7rose/SleepLauncher/releases/download/v%s/SleepLauncher-Setup.exe",
                  "size":%d,"sha256":"%s"}}
                """.formatted(version, Instant.now(), notes, version, size, hash)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        var keys = KeyFactory.getInstance("Ed25519");
        var decoder = Base64.getDecoder();
        var signer = Signature.getInstance("Ed25519");
        signer.initSign(keys.generatePrivate(new PKCS8EncodedKeySpec(decoder.decode(System.getenv("SLEEP_UPDATE_PRIVATE_KEY").trim()))));
        signer.update(manifest);
        byte[] signature = signer.sign();
        signer.initVerify(keys.generatePublic(new X509EncodedKeySpec(decoder.decode(System.getenv("SLEEP_UPDATE_PUBLIC_KEY").trim()))));
        signer.update(manifest);
        if (!signer.verify(signature)) throw new SecurityException("Signing key mismatch");
        Files.write(dir.resolve("update.json"), manifest);
        Files.write(dir.resolve("update.json.sig"), Base64.getEncoder().encode(signature));
    }
}
