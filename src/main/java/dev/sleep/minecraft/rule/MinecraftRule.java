package dev.sleep.minecraft.rule;

import java.util.Map;

public record MinecraftRule(RuleAction action, OsCondition os, Map<String, Boolean> features) {}
