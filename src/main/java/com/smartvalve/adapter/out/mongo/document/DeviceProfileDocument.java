package com.smartvalve.adapter.out.mongo.document;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@Document("device_profiles")
public class DeviceProfileDocument {
    @Id
    private String id;
    @Indexed(unique = true)
    private String deviceId;
    private double maxPressureBar;
    private double maxTemperatureCelsius;
    private int minBatteryPercent;
    private Instant createdAt;
    private Instant updatedAt;
}
