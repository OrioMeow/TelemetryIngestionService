package com.smartvalve.domain.model.alertstate;

import com.smartvalve.domain.enums.AlertRule;
import com.smartvalve.domain.enums.AlertStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AlertState {

    private String deviceId;
    private AlertRule rule;
    private AlertStatus status;
    private Double lastValue;
    private Double threshold;
    private Long lastSequenceNumber;
    private Instant lastTelemetryTimestamp;
    private Instant updatedAt;

    public AlertStateKey key() {
        return new AlertStateKey(deviceId, rule);
    }
}
