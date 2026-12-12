package com.smartvalve.domain.model.alertstate;

import com.smartvalve.domain.enums.AlertStatus;

import com.smartvalve.domain.model.alertevent.AlertEvent;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AlertStateTransition {

    private AlertStateKey key;
    private AlertStatus originalStatus;
    private AlertStatus targetStatus;
    private double value;
    private double threshold;
    private long sequenceNumber;
    private AlertEvent event;
}
