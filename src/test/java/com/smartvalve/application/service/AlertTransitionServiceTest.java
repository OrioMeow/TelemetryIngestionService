package com.smartvalve.application.service;

import com.smartvalve.domain.enums.AlertEventType;
import com.smartvalve.domain.enums.AlertRule;
import com.smartvalve.domain.enums.AlertSeverity;
import com.smartvalve.domain.enums.AlertStatus;
import com.smartvalve.domain.model.alertevent.AlertEvent;
import com.smartvalve.domain.model.alertstate.AlertState;
import com.smartvalve.domain.model.alertstate.AlertStateKey;
import com.smartvalve.domain.model.alertstate.AlertStateTransition;
import com.smartvalve.domain.model.deviceprofile.DeviceProfile;
import com.smartvalve.domain.model.telemetry.TelemetryReading;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AlertTransitionServiceTest {

    private final AlertTransitionService service = new AlertTransitionService();

    @Test
    void shouldCalculateBatchTransitionsInSequenceOrderForSameDevice() {
        TelemetryReading clearsNothing = reading("profile-valid-1", 3, 7.0, 41.2, 37);
        TelemetryReading raisesPressure = reading("profile-valid-1", 1, 8.6, 41.2, 37);
        TelemetryReading clearsPressure = reading("profile-valid-1", 2, 7.0, 41.2, 37);

        List<AlertStateTransition> transitions = service.calculate(
                List.of(clearsNothing, raisesPressure, clearsPressure), profiles(), Collections.emptyMap());

        assertThat(transitions).extracting(AlertStateTransition::getSequenceNumber)
                .containsExactly(1L, 2L);
        assertThat(transitions).extracting(transition -> transition.getEvent().getEventType())
                .containsExactly(AlertEventType.ALERT_RAISED, AlertEventType.ALERT_CLEARED);
    }

    @Test
    void shouldUseWorkingStatusAcrossSameBatchToAvoidRepeatedRaisedEvents() {
        TelemetryReading raisesPressure = reading("profile-valid-1", 1, 8.6, 41.2, 37);
        TelemetryReading stillBreaching = reading("profile-valid-1", 2, 9.1, 41.2, 37);
        TelemetryReading clearsPressure = reading("profile-valid-1", 3, 7.0, 41.2, 37);

        List<AlertStateTransition> transitions = service.calculate(
                List.of(stillBreaching, clearsPressure, raisesPressure), profiles(), Collections.emptyMap());

        assertThat(transitions).extracting(AlertStateTransition::getSequenceNumber)
                .containsExactly(1L, 3L);
        assertThat(transitions).extracting(transition -> transition.getEvent().getEventType())
                .containsExactly(AlertEventType.ALERT_RAISED, AlertEventType.ALERT_CLEARED);
    }

    @Test
    void shouldStartFromExistingAlertState() {
        TelemetryReading stillBreaching = reading("profile-valid-1", 5, 9.1, 41.2, 37);
        TelemetryReading clearsPressure = reading("profile-valid-1", 6, 7.0, 41.2, 37);
        Map<AlertStateKey, AlertState> existingStates = Map.of(
                new AlertStateKey("profile-valid-1", AlertRule.MAX_PRESSURE),
                new AlertState("profile-valid-1", AlertRule.MAX_PRESSURE, AlertStatus.ALERTING,
                        9.0, 8.0, AlertSeverity.WARNING, 4L,
                        stillBreaching.getTimestamp(), stillBreaching.getReceivedAt()));

        List<AlertStateTransition> transitions = service.calculate(
                List.of(clearsPressure, stillBreaching), profiles(), existingStates);

        assertThat(transitions).extracting(AlertStateTransition::getSequenceNumber)
                .containsExactly(6L);
        assertThat(transitions).extracting(transition -> transition.getKey().getRule())
                .containsExactly(AlertRule.MAX_PRESSURE);
        assertThat(transitions).extracting(AlertStateTransition::getTargetStatus)
                .containsExactly(AlertStatus.OK);
        assertThat(transitions).extracting(AlertStateTransition::getEvent)
                .extracting(AlertEvent::getEventType)
                .containsExactly(AlertEventType.ALERT_CLEARED);
    }

    private Map<String, DeviceProfile> profiles() {
        return Map.of("profile-valid-1", new DeviceProfile("profile-valid-1", 8.0, 60.0, 15));
    }

    private TelemetryReading reading(String deviceId, long sequenceNumber, double pressure, double temperature, int battery) {
        Instant now = Instant.parse("2026-09-04T10:15:30Z");
        return new TelemetryReading(deviceId, now.plusSeconds(sequenceNumber), sequenceNumber, pressure, temperature, battery, now);
    }
}
