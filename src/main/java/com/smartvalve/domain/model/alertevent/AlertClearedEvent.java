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
public class AlertClearedEvent implements AlertEvent {

    private String deviceId;
    private AlertRule rule;
    private Instant clearedAt;

    @Override
    public AlertEventType getEventType() {
        return AlertEventType.ALERT_CLEARED;
    }

    @Override
    public Instant getEventTime() {
        return clearedAt;
    }
}
