package dev.sleep.minecraft.metadata;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.sleep.minecraft.argument.ConditionalArgument;
import dev.sleep.minecraft.library.MinecraftLibrary;
import dev.sleep.minecraft.logging.MinecraftLoggingConfiguration;
import dev.sleep.minecraft.rule.MinecraftRule;
import dev.sleep.minecraft.rule.OsCondition;
import dev.sleep.minecraft.rule.RuleAction;
import dev.sleep.storage.JsonSupport;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class VersionMetadataParser {
    private final ObjectMapper mapper = JsonSupport.mapper();

    public MinecraftVersionMetadata parse(String json) throws IOException {
        JsonNode root = mapper.readTree(json);
        String id = required(root, "id");
        String type = root.path("type").asText("release");
        String mainClass = required(root, "mainClass");
        String assets = root.path("assets").asText("legacy");
        AssetIndexReference index = parseAssetIndex(root.path("assetIndex"));
        DownloadInfo client = parseDownload(root.path("downloads").path("client"));
        JavaVersionInfo javaVersion = parseJava(root.path("javaVersion"));
        List<MinecraftLibrary> libraries = parseLibraries(root.path("libraries"));
        List<ConditionalArgument> jvm = List.of();
        List<ConditionalArgument> game = List.of();
        if (root.has("arguments")) {
            jvm = parseArguments(root.path("arguments").path("jvm"));
            game = parseArguments(root.path("arguments").path("game"));
        }
        String legacy = root.path("minecraftArguments").asText(null);
        MinecraftLoggingConfiguration logging = parseLogging(root.path("logging").path("client"));
        return new MinecraftVersionMetadata(id, type, mainClass, assets, index, client, javaVersion, libraries, jvm, game, legacy, logging, root.path("inheritsFrom").asText(null));
    }

    private AssetIndexReference parseAssetIndex(JsonNode node) throws IOException {
        if (node.isMissingNode() || node.isNull()) return null;
        return new AssetIndexReference(required(node,"id"), required(node,"sha1"), nullableLong(node,"size"), nullableLong(node,"totalSize"), URI.create(required(node,"url")));
    }
    private JavaVersionInfo parseJava(JsonNode node) {
        if (node.isMissingNode() || node.isNull()) return new JavaVersionInfo("legacy",8);
        return new JavaVersionInfo(node.path("component").asText("legacy"), node.path("majorVersion").asInt(8));
    }
    private DownloadInfo parseDownload(JsonNode node) throws IOException {
        if (node.isMissingNode() || node.isNull()) return null;
        String url = node.path("url").asText(null);
        if (url == null || url.isBlank()) return null;
        return new DownloadInfo(node.path("path").asText(null), node.path("sha1").asText(null), nullableLong(node,"size"), URI.create(url));
    }
    private List<MinecraftLibrary> parseLibraries(JsonNode array) throws IOException {
        List<MinecraftLibrary> result = new ArrayList<>();
        for (JsonNode node : array) {
            String name = required(node,"name");
            JsonNode downloads = node.path("downloads");
            DownloadInfo artifact = parseDownload(downloads.path("artifact"));
            Map<String,DownloadInfo> classifiers = new HashMap<>();
            downloads.path("classifiers").fields().forEachRemaining(entry -> {
                try { classifiers.put(entry.getKey(), parseDownload(entry.getValue())); } catch (IOException e) { throw new IllegalStateException(e); }
            });
            Map<String,String> natives = new HashMap<>();
            node.path("natives").fields().forEachRemaining(entry -> natives.put(entry.getKey(), entry.getValue().asText()));
            List<String> excludes = new ArrayList<>();
            for (JsonNode ex : node.path("extract").path("exclude")) excludes.add(ex.asText());
            List<MinecraftRule> rules = parseRules(node.path("rules"));
            String repository = node.path("url").asText(null);
            result.add(new MinecraftLibrary(name, artifact, classifiers, natives, excludes, rules,
                    repository == null ? null : URI.create(repository)));
        }
        return List.copyOf(result);
    }
    private List<ConditionalArgument> parseArguments(JsonNode array) {
        List<ConditionalArgument> result = new ArrayList<>();
        for (JsonNode node : array) {
            if (node.isTextual()) result.add(new ConditionalArgument(List.of(), List.of(node.asText())));
            else if (node.isObject()) {
                List<MinecraftRule> rules = parseRules(node.path("rules"));
                JsonNode value = node.path("value");
                List<String> values = new ArrayList<>();
                if (value.isArray()) for (JsonNode item : value) values.add(item.asText());
                else if (value.isTextual()) values.add(value.asText());
                result.add(new ConditionalArgument(rules, values));
            }
        }
        return List.copyOf(result);
    }
    private List<MinecraftRule> parseRules(JsonNode array) {
        if (!array.isArray()) return List.of();
        List<MinecraftRule> result = new ArrayList<>();
        for (JsonNode node : array) {
            RuleAction action = "disallow".equalsIgnoreCase(node.path("action").asText()) ? RuleAction.DISALLOW : RuleAction.ALLOW;
            JsonNode osNode = node.path("os");
            OsCondition os = osNode.isObject() ? new OsCondition(osNode.path("name").asText(null), osNode.path("arch").asText(null), osNode.path("version").asText(null)) : null;
            Map<String,Boolean> features = new HashMap<>();
            node.path("features").fields().forEachRemaining(entry -> features.put(entry.getKey(), entry.getValue().asBoolean(false)));
            result.add(new MinecraftRule(action, os, Map.copyOf(features)));
        }
        return List.copyOf(result);
    }
    private MinecraftLoggingConfiguration parseLogging(JsonNode node) throws IOException {
        if (!node.isObject()) return null;
        String argument = node.path("argument").asText(null);
        DownloadInfo file = parseDownload(node.path("file"));
        return file == null ? null : new MinecraftLoggingConfiguration(argument, file);
    }
    private String required(JsonNode node,String field) throws IOException { String value=node.path(field).asText(null); if(value==null||value.isBlank()) throw new IOException("Minecraft metadata missing "+field); return value; }
    private Long nullableLong(JsonNode node,String field) { return node.has(field) && node.path(field).canConvertToLong() ? node.path(field).asLong() : null; }
}
