package com.smartvalve.domain.service;

import com.smartvalve.domain.enums.AlertRule;
import com.smartvalve.domain.enums.AlertSeverity;
import com.smartvalve.domain.enums.AlertStatus;
import com.smartvalve.domain.model.alertevent.AlertClearedEvent;
import com.smartvalve.domain.model.alertevent.AlertEvent;
import com.smartvalve.domain.model.alertevent.AlertRaisedEvent;
import com.smartvalve.domain.model.alertstate.AlertStateKey;
import com.smartvalve.domain.model.alertstate.AlertStateTransition;
import com.smartvalve.domain.model.deviceprofile.DeviceProfile;
import com.smartvalve.domain.model.telemetry.TelemetryReading;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class AlertEvaluationService {

    public List<AlertStateTransition> evaluate(TelemetryReading reading, DeviceProfile profile,
                                               Map<AlertRule, AlertStatus> currentStatuses) {
        List<AlertStateTransition> transitions = new ArrayList<>();
        Map<AlertRule, Boolean> violations = new EnumMap<>(AlertRule.class);
        for (AlertRuleEvaluator evaluator : AlertRuleEvaluatorFactory.evaluators()) {
            violations.put(evaluator.getRule(), evaluator.isViolated(reading, profile));
        }
        AlertSeverity severity = severity(violations);
        for (AlertRuleEvaluator evaluator : AlertRuleEvaluatorFactory.evaluators()) {
            evaluate(transitions, reading, profile, evaluator, violations.get(evaluator.getRule()), severity, currentStatuses);
        }
        return transitions;
    }

    private AlertSeverity severity(Map<AlertRule, Boolean> violations) {
        long breachedRuleCount = violations.values().stream().filter(Boolean::booleanValue).count();
        if (breachedRuleCount == 0) {
            return AlertSeverity.NONE;
        }
        if (breachedRuleCount == 1) {
            return AlertSeverity.WARNING;
        }
        return AlertSeverity.CRITICAL;
    }

    private void evaluate(List<AlertStateTransition> transitions, TelemetryReading reading, DeviceProfile profile,
                          AlertRuleEvaluator evaluator, boolean violated, AlertSeverity severity,
                          Map<AlertRule, AlertStatus> currentStatuses) {
        AlertRule rule = evaluator.getRule();
        double value = evaluator.getValue(reading);
        double threshold = evaluator.getThreshold(profile);

        AlertStatus current = currentStatuses.getOrDefault(rule, AlertStatus.OK);
        AlertStatus target = violated ? AlertStatus.ALERTING : AlertStatus.OK;
        if (current == target) {
            return;
        }

        AlertEvent event = target == AlertStatus.ALERTING
                ? new AlertRaisedEvent(reading.getDeviceId(), rule, value, threshold, severity, reading.getTimestamp())
                : new AlertClearedEvent(reading.getDeviceId(), rule, severity, reading.getTimestamp());

        AlertStateKey key = new AlertStateKey(reading.getDeviceId(), rule);
        AlertStateTransition transition = new AlertStateTransition(
                key, current, target, value, threshold, reading.getSequenceNumber(), severity, event);
        transitions.add(transition);
    }
}
