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

    public Optional<UpdateManifest> check() throws IOException, InterruptedException {
        if (!enabled()) return Optional.empty();
        try (var stream = UpdateService.class.getResourceAsStream(UpdateConfiguration.KEY)) {
            if (stream == null) throw new IOException("Missing update key");
            return check(decodeEd25519PublicKey(new String(stream.readNBytes(256), StandardCharsets.US_ASCII).trim()));
        }
    }

    private Optional<UpdateManifest> check(PublicKey publicKey) throws IOException, InterruptedException {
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
        validateStable(manifest);
        validatePackageUri(manifest.packageInfo().url());
        return Optional.of(manifest);
    }

    static void validateStable(UpdateManifest manifest) throws IOException {
        String stable = "(0|[1-9][0-9]{0,8})([.](0|[1-9][0-9]{0,8})){2}";
        if (manifest == null || manifest.schemaVersion() != 1 || !"stable".equals(manifest.channel())
                || manifest.version() == null || !manifest.version().matches(stable)
                || manifest.minimumLauncherVersion() == null || !manifest.minimumLauncherVersion().matches(stable)
                || manifest.packageInfo() == null || manifest.publishedAt() == null) {
            throw new IOException("Invalid stable manifest");
        }
        var pkg = manifest.packageInfo();
        String expected = UpdateConfiguration.RELEASES + "download/v" + manifest.version() + "/SleepLauncher-Setup.exe";
        if (pkg.url() == null || !expected.equals(pkg.url().toString()) || pkg.size() <= 0 || pkg.size() > 536870912
                || pkg.sha256() == null || !pkg.sha256().matches("[a-fA-F0-9]{64}")) {
            throw new IOException("Invalid update package");
        }
    }

    DownloadHandle download(UpdateManifest manifest, DownloadListener listener) throws IOException {
        validateStable(manifest);
        if (!enabled() || new UpdateChecker().check(BuildInfo.VERSION, manifest) == UpdateChecker.State.UP_TO_DATE) {
            throw new IOException("Update unavailable");
        }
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
        for (int hop = 0; hop <= 5; hop++) {
            validateMetadataUri(uri);
            if (!("github.com".equals(uri.getHost()) || "release-assets.githubusercontent.com".equals(uri.getHost())
                    || "objects.githubusercontent.com".equals(uri.getHost())) || uri.getPort() != -1) {
                throw new IOException("Unexpected release host");
            }
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(20))
                    .header("User-Agent", "SleepLauncher/" + BuildInfo.VERSION)
                    .GET().build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (var body = response.body()) {
                int status = response.statusCode();
                if (status == 200) {
                    byte[] bytes = body.readNBytes(65537);
                    if (bytes.length > 65536) throw new IOException("Update metadata too large");
                    return bytes;
                }
                if (status != 301 && status != 302 && status != 303 && status != 307 && status != 308) {
                    throw new IOException("Update metadata HTTP " + status);
                }
                uri = uri.resolve(response.headers().firstValue("Location").orElseThrow(IOException::new));
            }
        }
        throw new IOException("Excessive update redirects");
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
