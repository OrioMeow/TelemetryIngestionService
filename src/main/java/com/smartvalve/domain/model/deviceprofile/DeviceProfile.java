package com.smartvalve.domain.model.deviceprofile;

public class DeviceProfile {

    private String deviceId;
    private double maxPressureBar;
    private double maxTemperatureCelsius;
    private int minBatteryPercent;

    public DeviceProfile() {
    }

    public DeviceProfile(String deviceId, double maxPressureBar, double maxTemperatureCelsius, int minBatteryPercent) {
        this.deviceId = deviceId;
        this.maxPressureBar = maxPressureBar;
        this.maxTemperatureCelsius = maxTemperatureCelsius;
        this.minBatteryPercent = minBatteryPercent;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    public double getMaxPressureBar() {
        return maxPressureBar;
    }

    public void setMaxPressureBar(double maxPressureBar) {
        this.maxPressureBar = maxPressureBar;
    }

    public double getMaxTemperatureCelsius() {
        return maxTemperatureCelsius;
    }

    public void setMaxTemperatureCelsius(double maxTemperatureCelsius) {
        this.maxTemperatureCelsius = maxTemperatureCelsius;
    }

    public int getMinBatteryPercent() {
        return minBatteryPercent;
    }

    public void setMinBatteryPercent(int minBatteryPercent) {
        this.minBatteryPercent = minBatteryPercent;
    }
}
