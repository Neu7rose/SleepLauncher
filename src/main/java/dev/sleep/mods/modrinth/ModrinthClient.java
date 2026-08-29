package dev.sleep.mods.modrinth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.sleep.BuildInfo;
import dev.sleep.instances.model.LoaderType;
import dev.sleep.storage.JsonSupport;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public final class ModrinthClient {
    private static final String BASE = "https://api.modrinth.com/v2";
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private final ObjectMapper mapper = JsonSupport.mapper();

    public List<ModrinthProject> searchMods(String query, String minecraftVersion, LoaderType loader)
            throws IOException, InterruptedException {
        return searchProjects(query, minecraftVersion, loader, ModrinthContentType.MOD, false);
    }

    public List<ModrinthProject> popularProjects(
            String minecraftVersion,
            LoaderType loader,
            ModrinthContentType type) throws IOException, InterruptedException {
        return searchProjects("", minecraftVersion, loader, type, true);
    }

    public List<ModrinthProject> searchProjects(
            String query,
            String minecraftVersion,
            LoaderType loader,
            ModrinthContentType type,
            boolean popular) throws IOException, InterruptedException {
        List<String> facets = new ArrayList<>();
        facets.add("[\"project_type:" + escapeJson(type.apiName()) + "\"]");
        facets.add("[\"versions:" + escapeJson(minecraftVersion) + "\"]");
        if (type == ModrinthContentType.MOD) {
            String loaderName = loaderName(loader);
            if (loaderName == null) return List.of();
            facets.add("[\"categories:" + loaderName + "\"]");
        }
        String facetJson = "[" + String.join(",", facets) + "]";
        String index = popular ? "downloads" : "relevance";
        URI uri = URI.create(BASE + "/search?query=" + enc(query == null ? "" : query)
                + "&limit=20&index=" + index + "&facets=" + enc(facetJson));
        JsonNode root = getJson(uri);
        List<ModrinthProject> result = new ArrayList<>();
        for (JsonNode hit : root.path("hits")) result.add(parseProject(hit));
        return List.copyOf(result);
    }

    public ModrinthProject project(String projectId) throws IOException, InterruptedException {
        return parseProject(getJson(URI.create(BASE + "/project/" + encPath(projectId))));
    }

    public List<ModrinthVersion> projectVersions(String projectId, String minecraftVersion, LoaderType loader)
            throws IOException, InterruptedException {
        return projectVersions(projectId, minecraftVersion, loader, ModrinthContentType.MOD);
    }

    public List<ModrinthVersion> projectVersions(
            String projectId,
            String minecraftVersion,
            LoaderType loader,
            ModrinthContentType type) throws IOException, InterruptedException {
        StringBuilder url = new StringBuilder(BASE)
                .append("/project/").append(encPath(projectId)).append("/version")
                .append("?game_versions=").append(enc("[\"" + escapeJson(minecraftVersion) + "\"]"))
                .append("&include_changelog=false");

        String loaderName = switch (type) {
            case MOD -> loaderName(loader);
            case RESOURCE_PACK -> "minecraft";
            case SHADER -> null;
        };
        if (type == ModrinthContentType.MOD && loaderName == null) return List.of();
        if (loaderName != null) {
            url.append("&loaders=").append(enc("[\"" + loaderName + "\"]"));
        }

        JsonNode root = getJson(URI.create(url.toString()));
        List<ModrinthVersion> result = new ArrayList<>();
        for (JsonNode node : root) result.add(parseVersion(node));
        return List.copyOf(result);
    }

    public ModrinthVersion version(String versionId) throws IOException, InterruptedException {
        return parseVersion(getJson(URI.create(BASE + "/version/" + encPath(versionId))));
    }

    private ModrinthProject parseProject(JsonNode node) {
        return new ModrinthProject(
                node.path("project_id").asText(node.path("id").asText()),
                node.path("slug").asText(""),
                node.path("title").asText("Sem título"),
                node.path("description").asText(""),
                node.path("author").asText(""),
                node.path("downloads").asLong(0)
        );
    }

    private ModrinthVersion parseVersion(JsonNode node) throws IOException {
        String id = required(node, "id");
        String projectId = required(node, "project_id");
        List<ModrinthFile> files = new ArrayList<>();
        for (JsonNode file : node.path("files")) {
            String sha1 = file.path("hashes").path("sha1").asText(null);
            if (sha1 == null || !sha1.matches("[0-9a-fA-F]{40}")) continue;
            files.add(new ModrinthFile(
                    URI.create(required(file, "url")),
                    required(file, "filename"),
                    file.path("size").asLong(-1),
                    sha1.toLowerCase(),
                    file.path("primary").asBoolean(false)
            ));
        }
        List<ModrinthDependency> dependencies = new ArrayList<>();
        for (JsonNode dependency : node.path("dependencies")) {
            dependencies.add(new ModrinthDependency(
                    nullable(dependency, "version_id"),
                    nullable(dependency, "project_id"),
                    dependency.path("dependency_type").asText("unknown")
            ));
        }
        return new ModrinthVersion(
                id, projectId,
                node.path("name").asText(node.path("version_number").asText(id)),
                node.path("version_number").asText(""),
                files, dependencies
        );
    }

    private JsonNode getJson(URI uri) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(25))
                .header("User-Agent", "SleepLauncher/" + BuildInfo.VERSION)
                .header("Accept", "application/json")
                .GET().build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IOException("Modrinth HTTP " + response.statusCode());
        return mapper.readTree(response.body());
    }

    public static String loaderName(LoaderType loader) {
        return switch (loader) {
            case FABRIC -> "fabric";
            case QUILT -> "quilt";
            case FORGE -> "forge";
            case NEOFORGE -> "neoforge";
            case VANILLA -> null;
        };
    }

    private String required(JsonNode node, String field) throws IOException {
        String value = node.path(field).asText(null);
        if (value == null || value.isBlank()) throw new IOException("Modrinth response missing " + field);
        return value;
    }

    private String nullable(JsonNode node, String field) {
        String value = node.path(field).asText(null);
        return value == null || value.isBlank() ? null : value;
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String encPath(String value) {
        return enc(value).replace("+", "%20");
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
