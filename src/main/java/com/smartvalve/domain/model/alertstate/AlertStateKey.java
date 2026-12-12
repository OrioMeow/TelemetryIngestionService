package com.smartvalve.domain.model.alertstate;

import com.smartvalve.domain.enums.AlertRule;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AlertStateKey {

    private String deviceId;
    private AlertRule rule;
}
