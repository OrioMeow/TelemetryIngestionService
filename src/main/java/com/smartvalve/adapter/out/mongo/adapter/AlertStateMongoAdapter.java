package com.smartvalve.adapter.out.mongo.adapter;

import com.mongodb.client.result.UpdateResult;
import com.smartvalve.adapter.out.mongo.document.AlertStateDocument;
import com.smartvalve.domain.enums.AlertStatus;
import com.smartvalve.domain.model.alertstate.AlertState;
import com.smartvalve.domain.model.alertstate.AlertStateKey;
import com.smartvalve.domain.model.alertstate.AlertStateTransition;
import com.smartvalve.domain.model.alertstate.AlertStateUpdateResult;
import com.smartvalve.domain.port.out.AlertStatePort;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class AlertStateMongoAdapter implements AlertStatePort {

    @Resource
    private MongoTemplate mongoTemplate;

    @Override
    public Map<AlertStateKey, AlertState> findByKeys(Set<AlertStateKey> keys) {
        if (CollectionUtils.isEmpty(keys)) {
            return Collections.emptyMap();
        }
        Criteria[] criteria = keys.stream().map(key -> Criteria
                        .where("deviceId").is(key.getDeviceId())
                        .and("rule").is(key.getRule()))
                .toArray(Criteria[]::new);
        List<AlertStateDocument> documents = mongoTemplate.find(
                Query.query(new Criteria().orOperator(criteria)), AlertStateDocument.class);
        return CollectionUtils.emptyIfNull(documents).stream().map(this::toDomain)
                .collect(Collectors.toMap(AlertState::key, Function.identity()));
    }

    @Override
    public List<AlertStateUpdateResult> updateAllIfCurrent(List<AlertStateTransition> transitions) {
        if (CollectionUtils.isEmpty(transitions)) {
            return Collections.emptyList();
        }

        List<AlertStateUpdateResult> results = new ArrayList<>();
        for (AlertStateTransition transition : transitions) {
            boolean updated = updateIfCurrent(transition);
            AlertStateUpdateResult result = new AlertStateUpdateResult(transition, updated);
            results.add(result);
        }
        return results;
    }

    private boolean updateIfCurrent(AlertStateTransition transition) {
        Query query = buildUpdateCondition(transition);
        Update update = updateForTransition(transition);
        try {
            UpdateResult result = transition.getOriginalStatus() == AlertStatus.OK
                    ? mongoTemplate.upsert(query, update, AlertStateDocument.class)
                    : mongoTemplate.updateFirst(query, update, AlertStateDocument.class);
            return result.getMatchedCount() > 0 || result.getUpsertedId() != null;
        } catch (DuplicateKeyException ex) {
            return false;
        }
    }

    private Query buildUpdateCondition(AlertStateTransition transition) {
        Criteria keyCriteria = Criteria
                .where("deviceId").is(transition.getKey().getDeviceId())
                .and("rule").is(transition.getKey().getRule());
        Criteria statusCriteria = transition.getOriginalStatus() == AlertStatus.OK
                ? new Criteria().orOperator(
                Criteria.where("status").is(AlertStatus.OK),
                Criteria.where("status").exists(false))
                : Criteria.where("status").is(transition.getOriginalStatus());
        Criteria sequenceCriteria = new Criteria().orOperator(
                Criteria.where("lastSequenceNumber").lt(transition.getSequenceNumber()),
                Criteria.where("lastSequenceNumber").exists(false));
        return Query.query(new Criteria().andOperator(keyCriteria, statusCriteria, sequenceCriteria));
    }

    private Update updateForTransition(AlertStateTransition transition) {
        return new Update()
                .set("deviceId", transition.getKey().getDeviceId())
                .set("rule", transition.getKey().getRule())
                .set("status", transition.getTargetStatus())
                .set("lastValue", transition.getValue())
                .set("threshold", transition.getThreshold())
                .set("lastSeverity", transition.getSeverity())
                .set("lastSequenceNumber", transition.getSequenceNumber())
                .set("lastTelemetryTimestamp", transition.getEvent().getEventTime())
                .set("lastTransitionId", generateTransitionId(transition))
                .set("updatedAt", Instant.now());
    }

    private String generateTransitionId(AlertStateTransition transition) {
        return transition.getKey().getDeviceId() + "|" + transition.getKey().getRule() + "|"
                + transition.getOriginalStatus() + "|" + transition.getTargetStatus() + "|"
                + transition.getSequenceNumber() + "|" + transition.getEvent().getEventTime();
    }

    private AlertState toDomain(AlertStateDocument document) {
        return new AlertState(
                document.getDeviceId(),
                document.getRule(),
                document.getStatus(),
                document.getLastValue(),
                document.getThreshold(),
                document.getLastSeverity(),
                document.getLastSequenceNumber(),
                document.getLastTelemetryTimestamp(),
                document.getUpdatedAt());
    }
}
