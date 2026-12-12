package com.smartvalve.application.service;

import com.smartvalve.domain.enums.AlertRule;
import com.smartvalve.domain.enums.AlertStatus;
import com.smartvalve.domain.model.alertstate.AlertState;
import com.smartvalve.domain.model.alertstate.AlertStateKey;
import com.smartvalve.domain.model.alertstate.AlertStateTransition;
import com.smartvalve.domain.model.deviceprofile.DeviceProfile;
import com.smartvalve.domain.model.telemetry.TelemetryReading;
import com.smartvalve.domain.service.AlertEvaluationService;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class AlertTransitionService {

    private final AlertEvaluationService alertEvaluationService = new AlertEvaluationService();

    public List<AlertStateTransition> calculate(List<TelemetryReading> readings,
                                                Map<String, DeviceProfile> profiles,
                                                Map<AlertStateKey, AlertState> existingStates) {
        List<AlertStateTransition> transitions = new ArrayList<>();
        List<TelemetryReading> orderedReadings = readings.stream()
                .sorted(Comparator.comparing(TelemetryReading::getDeviceId)
                        .thenComparingLong(TelemetryReading::getSequenceNumber)
                        .thenComparing(TelemetryReading::getTimestamp))
                .toList();
        Map<AlertStateKey, AlertStatus> workingStatuses = existingStates.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().getStatus()));

        for (TelemetryReading reading : orderedReadings) {
            Map<AlertRule, AlertStatus> currentStatuses = currentStatuses(reading.getDeviceId(), workingStatuses);
            List<AlertStateTransition> readingTransitions = alertEvaluationService.evaluate(
                    reading, profiles.get(reading.getDeviceId()), currentStatuses);
            transitions.addAll(readingTransitions);
            for (AlertStateTransition transition : readingTransitions) {
                workingStatuses.put(transition.getKey(), transition.getTargetStatus());
            }
        }
        return transitions;
    }

    private Map<AlertRule, AlertStatus> currentStatuses(String deviceId, Map<AlertStateKey, AlertStatus> workingStatuses) {
        Map<AlertRule, AlertStatus> statuses = new EnumMap<>(AlertRule.class);
        for (AlertRule rule : AlertRule.values()) {
            statuses.put(rule, workingStatuses.getOrDefault(new AlertStateKey(deviceId, rule), AlertStatus.OK));
        }
        return statuses;
    }
}
