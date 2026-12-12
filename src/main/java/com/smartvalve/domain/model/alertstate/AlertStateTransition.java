package com.smartvalve.domain.model.alertstate;

import com.smartvalve.domain.enums.AlertStatus;
import com.smartvalve.domain.enums.AlertSeverity;
import com.smartvalve.domain.model.alertevent.AlertEvent;

public class AlertStateTransition {

    private AlertStateKey key;
    private AlertStatus originalStatus;
    private AlertStatus targetStatus;
    private double value;
    private double threshold;
    private long sequenceNumber;
    private AlertSeverity severity;
    private AlertEvent event;

    public AlertStateTransition() {
    }

    public AlertStateTransition(AlertStateKey key, AlertStatus originalStatus, AlertStatus targetStatus,
                                double value, double threshold, long sequenceNumber,
                                AlertSeverity severity, AlertEvent event) {
        this.key = key;
        this.originalStatus = originalStatus;
        this.targetStatus = targetStatus;
        this.value = value;
        this.threshold = threshold;
        this.sequenceNumber = sequenceNumber;
        this.severity = severity;
        this.event = event;
    }

    public AlertStateKey getKey() {
        return key;
    }

    public void setKey(AlertStateKey key) {
        this.key = key;
    }

    public AlertStatus getOriginalStatus() {
        return originalStatus;
    }

    public void setOriginalStatus(AlertStatus originalStatus) {
        this.originalStatus = originalStatus;
    }

    public AlertStatus getTargetStatus() {
        return targetStatus;
    }

    public void setTargetStatus(AlertStatus targetStatus) {
        this.targetStatus = targetStatus;
    }

    public double getValue() {
        return value;
    }

    public void setValue(double value) {
        this.value = value;
    }

    public double getThreshold() {
        return threshold;
    }

    public void setThreshold(double threshold) {
        this.threshold = threshold;
    }

    public long getSequenceNumber() {
        return sequenceNumber;
    }

    public void setSequenceNumber(long sequenceNumber) {
        this.sequenceNumber = sequenceNumber;
    }

    public AlertSeverity getSeverity() {
        return severity;
    }

    public void setSeverity(AlertSeverity severity) {
        this.severity = severity;
    }

    public AlertEvent getEvent() {
        return event;
    }

    public void setEvent(AlertEvent event) {
        this.event = event;
    }
}
