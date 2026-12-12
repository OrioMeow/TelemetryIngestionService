package com.smartvalve.domain.model.telemetry;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TelemetryIdentity {

    private String deviceId;
    private long sequenceNumber;
}
