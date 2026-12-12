package com.smartvalve.domain.service;

import com.smartvalve.domain.enums.AlertRule;
import com.smartvalve.domain.enums.AlertStatus;
import com.smartvalve.domain.model.alertevent.AlertClearedEvent;
import com.smartvalve.domain.model.alertevent.AlertEvent;
import com.smartvalve.domain.model.alertevent.AlertRaisedEvent;
import com.smartvalve.domain.model.alertstate.AlertStateKey;
import com.smartvalve.domain.model.alertstate.AlertStateTransition;
import com.smartvalve.domain.model.deviceprofile.DeviceProfile;
import com.smartvalve.domain.model.telemetry.TelemetryReading;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class AlertEvaluationService {

    public List<AlertStateTransition> evaluate(TelemetryReading reading, DeviceProfile profile,
                                               Map<AlertRule, AlertStatus> currentStatuses) {
        List<AlertStateTransition> transitions = new ArrayList<>();
        for (AlertRuleEvaluator evaluator : AlertRuleEvaluatorFactory.evaluators()) {
            evaluate(transitions, reading, profile, evaluator, currentStatuses);
        }
        return transitions;
    }

    private void evaluate(List<AlertStateTransition> transitions, TelemetryReading reading, DeviceProfile profile,
                          AlertRuleEvaluator evaluator, Map<AlertRule, AlertStatus> currentStatuses) {
        AlertRule rule = evaluator.getRule();
        double value = evaluator.getValue(reading);
        double threshold = evaluator.getThreshold(profile);
        boolean violated = evaluator.isViolated(reading, profile);

        AlertStatus current = currentStatuses.getOrDefault(rule, AlertStatus.OK);
        AlertStatus target = violated ? AlertStatus.ALERTING : AlertStatus.OK;
        if (current == target) {
            return;
        }

        AlertEvent event = target == AlertStatus.ALERTING
                ? new AlertRaisedEvent(reading.getDeviceId(), rule, value, threshold, reading.getTimestamp())
                : new AlertClearedEvent(reading.getDeviceId(), rule, reading.getTimestamp());

        AlertStateKey key = new AlertStateKey(reading.getDeviceId(), rule);
        AlertStateTransition transition = new AlertStateTransition(
                key, current, target, value, threshold, reading.getSequenceNumber(), event);
        transitions.add(transition);
    }
}
