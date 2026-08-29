package dev.sleep.minecraft.argument;

import dev.sleep.minecraft.rule.MinecraftRule;
import java.util.List;

public record ConditionalArgument(List<MinecraftRule> rules, List<String> values) {
    public ConditionalArgument {
        rules = rules == null ? List.of() : List.copyOf(rules);
        values = values == null ? List.of() : List.copyOf(values);
    }
}
