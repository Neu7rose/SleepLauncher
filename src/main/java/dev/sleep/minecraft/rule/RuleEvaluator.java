package dev.sleep.minecraft.rule;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class RuleEvaluator {
    public boolean allowed(List<MinecraftRule> rules, PlatformContext platform, Map<String, Boolean> features) {
        if (rules == null || rules.isEmpty()) return true;
        boolean allowed = false;
        for (MinecraftRule rule : rules) {
            if (matches(rule, platform, features)) allowed = rule.action() == RuleAction.ALLOW;
        }
        return allowed;
    }

    private boolean matches(MinecraftRule rule, PlatformContext platform, Map<String, Boolean> features) {
        if (rule.os() != null && !matchesOs(rule.os(), platform)) return false;
        if (rule.features() != null) for (var required : rule.features().entrySet()) {
            if (features.getOrDefault(required.getKey(), false) != required.getValue()) return false;
        }
        return true;
    }

    private boolean matchesOs(OsCondition condition, PlatformContext platform) {
        if (condition.name() != null && !condition.name().equalsIgnoreCase(platform.os().metadataName())) return false;
        if (condition.arch() != null && !condition.arch().equalsIgnoreCase(platform.architecture())) {
            boolean compatibleX86 = condition.arch().equalsIgnoreCase("x86") && platform.architecture().matches("(?i)(x86|i[3-6]86)");
            if (!compatibleX86) return false;
        }
        if (condition.versionRegex() != null) {
            try { if (!Pattern.compile(condition.versionRegex()).matcher(platform.version()).find()) return false; }
            catch (PatternSyntaxException e) { return false; }
        }
        return true;
    }
}
