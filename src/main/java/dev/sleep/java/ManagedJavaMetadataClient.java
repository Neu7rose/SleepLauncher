package dev.sleep.java;

import dev.sleep.BuildInfo;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.sleep.download.Checksum;
import dev.sleep.download.ChecksumAlgorithm;
import dev.sleep.storage.JsonSupport;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public final class ManagedJavaMetadataClient {
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NEVER).build();
    private final ObjectMapper mapper = JsonSupport.mapper();

    public ManagedJavaPackage resolve(int major, JavaArchitecture architecture) throws IOException, InterruptedException {
        String arch = switch (architecture) { case X64 -> "x64"; case ARM64 -> "aarch64"; default -> throw new IOException("Unsupported Java architecture: " + architecture); };
        URI uri = URI.create("https://api.adoptium.net/v3/assets/latest/" + major + "/hotspot?architecture=" + arch
                + "&heap_size=normal&image_type=jdk&jvm_impl=hotspot&os=windows&vendor=eclipse");
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(25))
                .header("User-Agent", "SleepLauncher/" + BuildInfo.VERSION).GET().build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IOException("Adoptium metadata HTTP " + response.statusCode());
        JsonNode root = mapper.readTree(response.body());
        if (!root.isArray() || root.isEmpty()) throw new IOException("No compatible Java runtime found");
        JsonNode pkg = root.get(0).path("binary").path("package");
        String link = required(pkg, "link"); String name = required(pkg, "name"); String checksum = required(pkg, "checksum");
        long size = pkg.path("size").asLong(-1);
        return new ManagedJavaPackage(major, architecture, name, URI.create(link), size < 0 ? null : size,
                new Checksum(ChecksumAlgorithm.SHA256, checksum));
    }
    private String required(JsonNode n, String field) throws IOException { String value = n.path(field).asText(null); if (value == null || value.isBlank()) throw new IOException("Adoptium metadata missing " + field); return value; }
}
