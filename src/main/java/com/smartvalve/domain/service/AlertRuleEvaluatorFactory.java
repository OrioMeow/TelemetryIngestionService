package com.smartvalve.domain.service;

import com.smartvalve.domain.enums.AlertRule;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class AlertRuleEvaluatorFactory {

    private static final Map<AlertRule, AlertRuleEvaluator> REGISTRY = new EnumMap<>(AlertRule.class);

    static {
        register(new MaxPressureRuleEvaluator());
        register(new MaxTemperatureRuleEvaluator());
        register(new MinBatteryRuleEvaluator());
    }

    private AlertRuleEvaluatorFactory() {
    }

    public static void register(AlertRuleEvaluator evaluator) {
        AlertRuleEvaluator previous = REGISTRY.put(evaluator.getRule(), evaluator);
        if (previous != null) {
            throw new IllegalStateException("Duplicate evaluator for rule: " + evaluator.getRule());
        }
    }

    public static List<AlertRuleEvaluator> evaluators() {
        return List.copyOf(REGISTRY.values());
    }
}
