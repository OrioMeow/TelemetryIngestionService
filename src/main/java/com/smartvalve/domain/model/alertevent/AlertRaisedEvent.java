package com.smartvalve.domain.model.alertevent;

import com.smartvalve.domain.enums.AlertEventType;
import com.smartvalve.domain.enums.AlertRule;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AlertRaisedEvent implements AlertEvent {

    private String deviceId;
    private AlertRule rule;
    private double value;
    private double threshold;
    private Instant raisedAt;

    @Override
    public AlertEventType getEventType() {
        return AlertEventType.ALERT_RAISED;
    }

    @Override
    public Instant getEventTime() {
        return raisedAt;
    }
}
