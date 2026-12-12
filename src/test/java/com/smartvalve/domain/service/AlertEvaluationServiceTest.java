package com.smartvalve.domain.service;

import com.smartvalve.domain.enums.AlertRule;
import com.smartvalve.domain.enums.AlertSeverity;
import com.smartvalve.domain.enums.AlertStatus;
import com.smartvalve.domain.model.alertevent.AlertClearedEvent;
import com.smartvalve.domain.model.alertevent.AlertRaisedEvent;
import com.smartvalve.domain.model.alertstate.AlertStateTransition;
import com.smartvalve.domain.model.deviceprofile.DeviceProfile;
import com.smartvalve.domain.model.telemetry.TelemetryReading;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AlertEvaluationServiceTest {
    private AlertEvaluationService service;
    private DeviceProfile profile;
    private Instant timestamp;

    @BeforeEach
    void setUp() {
        service = new AlertEvaluationService();
        profile = new DeviceProfile("valve-1042", 8.0, 60.0, 15);
        timestamp = Instant.parse("2026-09-04T10:15:30Z");
    }

    @Test
    void shouldNotEmitEventWhenAllRulesAreNormal() {
        TelemetryReading reading = reading(6.8, 41.2, 37);

        assertThat(service.evaluate(reading, profile, Collections.emptyMap())).isEmpty();
    }

    @Test
    void shouldRaisePressureAlertWhenPressureCrossesThreshold() {
        TelemetryReading reading = reading(8.6, 41.2, 37);

        List<AlertStateTransition> transitions = service.evaluate(reading, profile, Collections.emptyMap());

        assertThat(transitions).hasSize(1);
        AlertStateTransition transition = transitions.get(0);
        assertThat(transition.getKey().getRule()).isEqualTo(AlertRule.MAX_PRESSURE);
        assertThat(transition.getOriginalStatus()).isEqualTo(AlertStatus.OK);
        assertThat(transition.getTargetStatus()).isEqualTo(AlertStatus.ALERTING);
        assertThat(transition.getSeverity()).isEqualTo(AlertSeverity.WARNING);
        assertThat(transition.getEvent()).isInstanceOf(AlertRaisedEvent.class);
        assertThat(((AlertRaisedEvent) transition.getEvent()).getSeverity()).isEqualTo(AlertSeverity.WARNING);
    }

    @Test
    void shouldNotRaiseAgainWhenPressureKeepsAlerting() {
        TelemetryReading reading = reading(8.6, 41.2, 37);

        Map<AlertRule, AlertStatus> statuses = new EnumMap<>(AlertRule.class);
        statuses.put(AlertRule.MAX_PRESSURE, AlertStatus.ALERTING);
        List<AlertStateTransition> transitions = service.evaluate(reading, profile, statuses);

        assertThat(transitions).isEmpty();
    }

    @Test
    void shouldClearPressureAlertWhenPressureReturnsNormal() {
        TelemetryReading reading = reading(7.0, 41.2, 37);

        Map<AlertRule, AlertStatus> statuses = new EnumMap<>(AlertRule.class);
        statuses.put(AlertRule.MAX_PRESSURE, AlertStatus.ALERTING);
        List<AlertStateTransition> transitions = service.evaluate(reading, profile, statuses);

        assertThat(transitions).hasSize(1);
        AlertStateTransition transition = transitions.get(0);
        assertThat(transition.getKey().getRule()).isEqualTo(AlertRule.MAX_PRESSURE);
        assertThat(transition.getOriginalStatus()).isEqualTo(AlertStatus.ALERTING);
        assertThat(transition.getTargetStatus()).isEqualTo(AlertStatus.OK);
        assertThat(transition.getSeverity()).isEqualTo(AlertSeverity.NONE);
        assertThat(transition.getEvent()).isInstanceOf(AlertClearedEvent.class);
        assertThat(((AlertClearedEvent) transition.getEvent()).getSeverity()).isEqualTo(AlertSeverity.NONE);
    }

    @Test
    void shouldEvaluateTemperatureAndBatteryRules() {
        TelemetryReading reading = reading(6.8, 61.0, 10);

        List<AlertStateTransition> transitions = service.evaluate(reading, profile, Collections.emptyMap());

        assertThat(transitions).hasSize(2);
        assertThat(transitions).extracting(transition -> transition.getKey().getRule())
                .containsExactlyInAnyOrder(AlertRule.MAX_TEMPERATURE, AlertRule.MIN_BATTERY);
        assertThat(transitions).extracting(AlertStateTransition::getSeverity)
                .containsOnly(AlertSeverity.CRITICAL);
    }

    @Test
    void shouldUseCriticalSeverityWhenAllRulesAreBreached() {
        TelemetryReading reading = reading(8.6, 61.0, 10);

        List<AlertStateTransition> transitions = service.evaluate(reading, profile, Collections.emptyMap());

        assertThat(transitions).hasSize(3);
        assertThat(transitions).extracting(AlertStateTransition::getSeverity)
                .containsOnly(AlertSeverity.CRITICAL);
        assertThat(transitions).extracting(transition -> ((AlertRaisedEvent) transition.getEvent()).getSeverity())
                .containsOnly(AlertSeverity.CRITICAL);
    }

    @Test
    void shouldClearWithWarningSeverityWhenAnotherRuleRemainsBreached() {
        TelemetryReading reading = reading(7.0, 61.0, 37);
        Map<AlertRule, AlertStatus> statuses = new EnumMap<>(AlertRule.class);
        statuses.put(AlertRule.MAX_PRESSURE, AlertStatus.ALERTING);
        statuses.put(AlertRule.MAX_TEMPERATURE, AlertStatus.ALERTING);

        List<AlertStateTransition> transitions = service.evaluate(reading, profile, statuses);

        assertThat(transitions).hasSize(1);
        AlertStateTransition transition = transitions.get(0);
        assertThat(transition.getKey().getRule()).isEqualTo(AlertRule.MAX_PRESSURE);
        assertThat(transition.getTargetStatus()).isEqualTo(AlertStatus.OK);
        assertThat(transition.getSeverity()).isEqualTo(AlertSeverity.WARNING);
        assertThat(((AlertClearedEvent) transition.getEvent()).getSeverity()).isEqualTo(AlertSeverity.WARNING);
    }

    private TelemetryReading reading(double pressure, double temperature, int battery) {
        return new TelemetryReading("valve-1042", timestamp, 8831, pressure, temperature, battery, timestamp);
    }
}
