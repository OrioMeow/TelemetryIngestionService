package com.smartvalve.domain.model.deviceprofile;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DeviceProfile {

    private String deviceId;
    private double maxPressureBar;
    private double maxTemperatureCelsius;
    private int minBatteryPercent;
}
