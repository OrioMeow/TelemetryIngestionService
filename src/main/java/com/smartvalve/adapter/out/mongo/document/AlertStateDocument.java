package com.smartvalve.adapter.out.mongo.document;

import com.smartvalve.domain.enums.AlertRule;
import com.smartvalve.domain.enums.AlertSeverity;
import com.smartvalve.domain.enums.AlertStatus;
import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@Document("alert_states")
@CompoundIndex(name = "uk_device_rule", def = "{'deviceId': 1, 'rule': 1}", unique = true)
public class AlertStateDocument {
    @Id
    private String id;
    private String deviceId;
    private AlertRule rule;
    private AlertStatus status;
    private Double lastValue;
    private Double threshold;
    private AlertSeverity lastSeverity;
    private Long lastSequenceNumber;
    private Instant lastTelemetryTimestamp;
    private String lastTransitionId;
    private Instant updatedAt;
}
