package dev.sleep.minecraft.rule;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class RuleEvaluatorTest {
    private final RuleEvaluator evaluator = new RuleEvaluator();
    private final PlatformContext windows = new PlatformContext(OperatingSystem.WINDOWS, "amd64", "10.0");

    @Test
    void noRulesMeansAllowed() {
        assertTrue(evaluator.allowed(List.of(), windows, Map.of()));
    }

    @Test
    void lastMatchingRuleWins() {
        List<MinecraftRule> rules = List.of(
                new MinecraftRule(RuleAction.ALLOW, null, Map.of()),
                new MinecraftRule(RuleAction.DISALLOW, new OsCondition("windows", null, null), Map.of())
        );
        assertFalse(evaluator.allowed(rules, windows, Map.of()));
    }

    @Test
    void featureMustMatchRequestedValue() {
        MinecraftRule rule = new MinecraftRule(RuleAction.ALLOW, null, Map.of("has_custom_resolution", true));
        assertFalse(evaluator.allowed(List.of(rule), windows, Map.of()));
        assertTrue(evaluator.allowed(List.of(rule), windows, Map.of("has_custom_resolution", true)));
    }
}
