package com.smartvalve.domain.model.telemetry;

import java.util.Objects;

public class TelemetryIdentity {

    private String deviceId;
    private long sequenceNumber;

    public TelemetryIdentity() {
    }

    public TelemetryIdentity(String deviceId, long sequenceNumber) {
        this.deviceId = deviceId;
        this.sequenceNumber = sequenceNumber;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    public long getSequenceNumber() {
        return sequenceNumber;
    }

    public void setSequenceNumber(long sequenceNumber) {
        this.sequenceNumber = sequenceNumber;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        TelemetryIdentity that = (TelemetryIdentity) o;
        return sequenceNumber == that.sequenceNumber && Objects.equals(deviceId, that.deviceId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(deviceId, sequenceNumber);
    }
}
