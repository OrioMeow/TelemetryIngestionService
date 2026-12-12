package com.smartvalve.domain.model.alertevent;

import com.smartvalve.domain.enums.AlertEventType;
import com.smartvalve.domain.enums.AlertRule;

import java.time.Instant;

public interface AlertEvent {

    AlertEventType getEventType();

    String getDeviceId();

    AlertRule getRule();

    Instant getEventTime();
}
