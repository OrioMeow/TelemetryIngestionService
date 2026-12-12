package com.smartvalve.adapter.out.mongo.adapter;

import com.mongodb.client.result.UpdateResult;
import com.smartvalve.adapter.out.mongo.document.AlertStateDocument;
import com.smartvalve.domain.enums.AlertRule;
import com.smartvalve.domain.enums.AlertSeverity;
import com.smartvalve.domain.enums.AlertStatus;
import com.smartvalve.domain.model.alertevent.AlertClearedEvent;
import com.smartvalve.domain.model.alertevent.AlertRaisedEvent;
import com.smartvalve.domain.model.alertstate.AlertStateKey;
import com.smartvalve.domain.model.alertstate.AlertStateTransition;
import com.smartvalve.domain.model.alertstate.AlertStateUpdateResult;
import org.bson.BsonString;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlertStateMongoAdapterTest {

    @Mock
    private MongoTemplate mongoTemplate;
    @InjectMocks
    private AlertStateMongoAdapter adapter;

    @Test
    void shouldReturnUpdatedWhenInitialOkStateIsInserted() {
        AlertStateTransition transition = raisedTransition(1);
        when(mongoTemplate.upsert(any(Query.class), any(Update.class), eq(AlertStateDocument.class)))
                .thenReturn(UpdateResult.acknowledged(0, 0L, new BsonString("state-id")));

        List<AlertStateUpdateResult> results = adapter.updateAllIfCurrent(Collections.singletonList(transition));

        assertThat(results).hasSize(1);
        assertThat(results.get(0).isUpdated()).isTrue();
    }

    @Test
    void shouldWriteLastSeverityWhenTransitionIsApplied() {
        AlertStateTransition transition = raisedTransition(1);
        when(mongoTemplate.upsert(any(Query.class), any(Update.class), eq(AlertStateDocument.class)))
                .thenReturn(UpdateResult.acknowledged(0, 0L, new BsonString("state-id")));

        adapter.updateAllIfCurrent(Collections.singletonList(transition));

        org.mockito.ArgumentCaptor<Update> updateCaptor = org.mockito.ArgumentCaptor.forClass(Update.class);
        verify(mongoTemplate).upsert(any(Query.class), updateCaptor.capture(), eq(AlertStateDocument.class));
        org.bson.Document set = updateCaptor.getValue().getUpdateObject().get("$set", org.bson.Document.class);
        assertThat(set.get("lastSeverity")).isEqualTo(AlertSeverity.WARNING);
    }

    @Test
    void shouldReturnUpdatedWhenExistingStateMatchesCondition() {
        AlertStateTransition transition = clearedTransition(2);
        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class), eq(AlertStateDocument.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));

        List<AlertStateUpdateResult> results = adapter.updateAllIfCurrent(Collections.singletonList(transition));

        assertThat(results).hasSize(1);
        assertThat(results.get(0).isUpdated()).isTrue();
    }

    @Test
    void shouldReturnFalseWhenConditionDoesNotMatchCurrentState() {
        AlertStateTransition transition = clearedTransition(2);
        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class), eq(AlertStateDocument.class)))
                .thenReturn(UpdateResult.acknowledged(0, 0L, null));

        List<AlertStateUpdateResult> results = adapter.updateAllIfCurrent(Collections.singletonList(transition));

        assertThat(results).hasSize(1);
        assertThat(results.get(0).isUpdated()).isFalse();
    }

    @Test
    void shouldTreatDuplicateKeyDuringInitialUpsertAsConcurrentLoss() {
        AlertStateTransition transition = raisedTransition(1);
        when(mongoTemplate.upsert(any(Query.class), any(Update.class), eq(AlertStateDocument.class)))
                .thenThrow(new DuplicateKeyException("duplicate alert state"));

        List<AlertStateUpdateResult> results = adapter.updateAllIfCurrent(Collections.singletonList(transition));

        assertThat(results).hasSize(1);
        assertThat(results.get(0).isUpdated()).isFalse();
    }

    @Test
    void shouldUseWriteResultInsteadOfReloadingLastTransitionId() {
        AlertStateTransition first = clearedTransition(2);
        AlertStateTransition second = raisedTransition(3);
        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class), eq(AlertStateDocument.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));
        when(mongoTemplate.upsert(any(Query.class), any(Update.class), eq(AlertStateDocument.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));

        List<AlertStateUpdateResult> results = adapter.updateAllIfCurrent(Arrays.asList(first, second));

        assertThat(results).extracting(AlertStateUpdateResult::isUpdated).containsExactly(true, true);
        verify(mongoTemplate, never()).find(any(Query.class), eq(AlertStateDocument.class));
    }

    private AlertStateTransition raisedTransition(long sequenceNumber) {
        Instant eventTime = Instant.parse("2026-09-04T10:15:30Z").plusSeconds(sequenceNumber);
        return new AlertStateTransition(
                key(),
                AlertStatus.OK,
                AlertStatus.ALERTING,
                8.6,
                8.0,
                sequenceNumber,
                AlertSeverity.WARNING,
                new AlertRaisedEvent("valve-1042", AlertRule.MAX_PRESSURE, 8.6, 8.0,
                        AlertSeverity.WARNING, eventTime));
    }

    private AlertStateTransition clearedTransition(long sequenceNumber) {
        Instant eventTime = Instant.parse("2026-09-04T10:15:30Z").plusSeconds(sequenceNumber);
        return new AlertStateTransition(
                key(),
                AlertStatus.ALERTING,
                AlertStatus.OK,
                7.0,
                8.0,
                sequenceNumber,
                AlertSeverity.NONE,
                new AlertClearedEvent("valve-1042", AlertRule.MAX_PRESSURE, AlertSeverity.NONE, eventTime));
    }

    private AlertStateKey key() {
        return new AlertStateKey("valve-1042", AlertRule.MAX_PRESSURE);
    }
}
