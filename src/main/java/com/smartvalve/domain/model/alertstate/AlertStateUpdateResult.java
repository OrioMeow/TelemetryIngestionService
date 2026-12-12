package com.smartvalve.domain.model.alertstate;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AlertStateUpdateResult {

    private AlertStateTransition transition;
    private boolean updated;
}
