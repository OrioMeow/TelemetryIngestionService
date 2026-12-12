package com.smartvalve.domain.model.telemetry;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TelemetryReading {

    private String deviceId;
    private Instant timestamp;
    private long sequenceNumber;
    private double pressureBar;
    private double temperatureCelsius;
    private int batteryPercent;
    private Instant receivedAt;

    public TelemetryIdentity identity() {
        return new TelemetryIdentity(deviceId, sequenceNumber);
    }
}
