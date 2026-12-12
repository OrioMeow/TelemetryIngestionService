package com.smartvalve.adapter.out.mongo.document;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@Document("telemetry_readings")
@CompoundIndexes({
        @CompoundIndex(name = "uk_device_sequence", def = "{'deviceId': 1, 'sequenceNumber': 1}", unique = true),
        @CompoundIndex(name = "idx_device_sequence", def = "{'deviceId': 1, 'sequenceNumber': -1}"),
        @CompoundIndex(name = "idx_device_timestamp", def = "{'deviceId': 1, 'timestamp': 1}")
})
public class TelemetryReadingDocument {
    @Id
    private String id;
    private String deviceId;
    private Instant timestamp;
    private long sequenceNumber;
    private double pressureBar;
    private double temperatureCelsius;
    private int batteryPercent;
    private Instant receivedAt;
}
