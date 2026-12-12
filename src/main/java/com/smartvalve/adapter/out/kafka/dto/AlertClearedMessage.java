package com.smartvalve.adapter.out.kafka.dto;

import com.smartvalve.domain.enums.AlertEventType;
import com.smartvalve.domain.enums.AlertRule;
import com.smartvalve.domain.enums.AlertSeverity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AlertClearedMessage {

    private AlertEventType eventType;
    private String deviceId;
    private AlertRule rule;
    private AlertSeverity severity;
    private Instant clearedAt;
}
