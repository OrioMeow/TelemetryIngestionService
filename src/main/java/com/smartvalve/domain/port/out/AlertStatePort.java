package com.smartvalve.domain.port.out;

import com.smartvalve.domain.model.alertstate.AlertState;
import com.smartvalve.domain.model.alertstate.AlertStateKey;
import com.smartvalve.domain.model.alertstate.AlertStateTransition;
import com.smartvalve.domain.model.alertstate.AlertStateUpdateResult;

import java.util.List;
import java.util.Map;
import java.util.Set;

public interface AlertStatePort {

    Map<AlertStateKey, AlertState> findByKeys(Set<AlertStateKey> keys);

    List<AlertStateUpdateResult> updateAllIfCurrent(List<AlertStateTransition> transitions);
}
