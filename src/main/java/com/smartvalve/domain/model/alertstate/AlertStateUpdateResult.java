package com.smartvalve.domain.model.alertstate;

public class AlertStateUpdateResult {

    private AlertStateTransition transition;
    private boolean updated;

    public AlertStateUpdateResult() {
    }

    public AlertStateUpdateResult(AlertStateTransition transition, boolean updated) {
        this.transition = transition;
        this.updated = updated;
    }

    public AlertStateTransition getTransition() {
        return transition;
    }

    public void setTransition(AlertStateTransition transition) {
        this.transition = transition;
    }

    public boolean isUpdated() {
        return updated;
    }

    public void setUpdated(boolean updated) {
        this.updated = updated;
    }
}
