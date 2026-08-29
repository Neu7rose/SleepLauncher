package dev.sleep.update;

import dev.sleep.BuildInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.sleep.download.Checksum;
import dev.sleep.download.ChecksumAlgorithm;
import dev.sleep.download.DownloadHandle;
import dev.sleep.download.DownloadListener;
import dev.sleep.download.DownloadManager;
import dev.sleep.download.DownloadRequest;
import dev.sleep.storage.JsonSupport;
import dev.sleep.storage.SleepDirectories;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;

/**
 * Update infrastructure. Production builds keep this disabled until an official
 * Sleep update endpoint and Ed25519 public key are configured.
 */
public final class UpdateService {
    private final UpdateConfiguration configuration;
    private final SleepDirectories directories;
    private final DownloadManager downloads;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private final ObjectMapper mapper = JsonSupport.mapper();

    public UpdateService(UpdateConfiguration configuration, SleepDirectories directories, DownloadManager downloads) {
        this.configuration = configuration;
        this.directories = directories;
        this.downloads = downloads;
    }

    public boolean enabled() { return configuration.enabled(); }

    public Optional<UpdateManifest> check(PublicKey publicKey) throws IOException, InterruptedException {
        if (!configuration.enabled()) return Optional.empty();
        byte[] manifestBytes = get(configuration.manifestUri());
        byte[] signatureText = get(configuration.signatureUri());
        byte[] signature;
        try {
            signature = Base64.getDecoder().decode(new String(signatureText, StandardCharsets.US_ASCII).trim());
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid update signature encoding", e);
        }
        if (!new UpdateSignatureVerifier(publicKey).verify(manifestBytes, signature)) {
            throw new IOException("Update manifest signature is invalid");
        }
        UpdateManifest manifest = mapper.readValue(manifestBytes, UpdateManifest.class);
        if (manifest.schemaVersion() != 1) throw new IOException("Unsupported update manifest schema");
        validatePackageUri(manifest.packageInfo().url());
        return Optional.of(manifest);
    }

    public DownloadHandle download(UpdateManifest manifest, DownloadListener listener) throws IOException {
        validatePackageUri(manifest.packageInfo().url());
        Path file = directories.update().resolve("packages")
                .resolve("SleepLauncher-" + manifest.version() + packageExtension(manifest.packageInfo().url()));
        return downloads.submit(new DownloadRequest(
                manifest.packageInfo().url(),
                file,
                manifest.packageInfo().size(),
                new Checksum(ChecksumAlgorithm.SHA256, manifest.packageInfo().sha256()),
                Duration.ofMinutes(5)), listener);
    }

    public static PublicKey decodeEd25519PublicKey(String base64X509) {
        try {
            byte[] encoded = Base64.getDecoder().decode(base64X509);
            return KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(encoded));
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid Ed25519 update public key", e);
        }
    }

    private byte[] get(URI uri) throws IOException, InterruptedException {
        validateMetadataUri(uri);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(20))
                .header("User-Agent", "SleepLauncher/" + BuildInfo.VERSION)
                .GET().build();
        HttpResponse<byte[]> response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) throw new IOException("Update metadata HTTP " + response.statusCode());
        return response.body();
    }

    private void validateMetadataUri(URI uri) throws IOException {
        if (uri == null || !"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
            throw new IOException("Unsafe update metadata URL");
        }
    }

    private void validatePackageUri(URI uri) throws IOException {
        validateMetadataUri(uri);
        if (configuration.manifestUri() != null && !configuration.manifestUri().getHost().equalsIgnoreCase(uri.getHost())) {
            throw new IOException("Update package host does not match trusted manifest host");
        }
    }

    private String packageExtension(URI uri) {
        String path = uri.getPath() == null ? "" : uri.getPath().toLowerCase();
        if (path.endsWith(".msi")) return ".msi";
        if (path.endsWith(".exe")) return ".exe";
        return ".bin";
    }
}
