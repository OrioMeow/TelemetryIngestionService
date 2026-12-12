package com.smartvalve.adapter.in.kafka.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.Instant;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class TelemetryMessage {

    @NotBlank(message = "deviceId is blank")
    private String deviceId;

    @NotNull(message = "timestamp is required")
    private Instant timestamp;

    @NotNull(message = "sequenceNumber is required")
    @Min(value = 0, message = "sequenceNumber must be non-negative")
    private Long sequenceNumber;

    @NotNull(message = "pressureBar is required")
    @DecimalMin(value = "0.0", message = "pressureBar must be finite and non-negative")
    private Double pressureBar;

    @NotNull(message = "temperatureCelsius is required")
    private Double temperatureCelsius;

    @NotNull(message = "batteryPercent is required")
    @Min(value = 0, message = "batteryPercent must be between 0 and 100")
    @Max(value = 100, message = "batteryPercent must be between 0 and 100")
    private Integer batteryPercent;
}
