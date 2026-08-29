package dev.sleep.minecraft.library;

import dev.sleep.minecraft.metadata.DownloadInfo;
import dev.sleep.minecraft.rule.MinecraftRule;
import java.net.URI;
import java.util.List;
import java.util.Map;

public record MinecraftLibrary(
        String name,
        DownloadInfo artifact,
        Map<String, DownloadInfo> classifiers,
        Map<String, String> natives,
        List<String> extractExcludes,
        List<MinecraftRule> rules,
        URI repository
) {
    public MinecraftLibrary {
        classifiers = classifiers == null ? Map.of() : Map.copyOf(classifiers);
        natives = natives == null ? Map.of() : Map.copyOf(natives);
        extractExcludes = extractExcludes == null ? List.of() : List.copyOf(extractExcludes);
        rules = rules == null ? List.of() : List.copyOf(rules);
    }
}
