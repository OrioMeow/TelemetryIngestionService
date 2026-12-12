package com.smartvalve.domain.model.telemetry;

import java.time.Instant;

public class TelemetryReading {

    private String deviceId;
    private Instant timestamp;
    private long sequenceNumber;
    private double pressureBar;
    private double temperatureCelsius;
    private int batteryPercent;
    private Instant receivedAt;

    public TelemetryReading() {
    }

    public TelemetryReading(String deviceId, Instant timestamp, long sequenceNumber, double pressureBar,
                            double temperatureCelsius, int batteryPercent, Instant receivedAt) {
        this.deviceId = deviceId;
        this.timestamp = timestamp;
        this.sequenceNumber = sequenceNumber;
        this.pressureBar = pressureBar;
        this.temperatureCelsius = temperatureCelsius;
        this.batteryPercent = batteryPercent;
        this.receivedAt = receivedAt;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public long getSequenceNumber() {
        return sequenceNumber;
    }

    public void setSequenceNumber(long sequenceNumber) {
        this.sequenceNumber = sequenceNumber;
    }

    public double getPressureBar() {
        return pressureBar;
    }

    public void setPressureBar(double pressureBar) {
        this.pressureBar = pressureBar;
    }

    public double getTemperatureCelsius() {
        return temperatureCelsius;
    }

    public void setTemperatureCelsius(double temperatureCelsius) {
        this.temperatureCelsius = temperatureCelsius;
    }

    public int getBatteryPercent() {
        return batteryPercent;
    }

    public void setBatteryPercent(int batteryPercent) {
        this.batteryPercent = batteryPercent;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public void setReceivedAt(Instant receivedAt) {
        this.receivedAt = receivedAt;
    }

    public TelemetryIdentity identity() {
        return new TelemetryIdentity(deviceId, sequenceNumber);
    }
}
