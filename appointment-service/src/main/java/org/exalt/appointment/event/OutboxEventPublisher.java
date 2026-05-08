package org.exalt.appointment.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.exalt.appointment.entity.OutboxEvent;
import org.exalt.appointment.repository.OutboxEventRepository;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Polls the outbox table every 5 seconds and pushes unpublished rows to Kafka.
 *
 * Failure semantics:
 *   - Send succeeds: row marked published=true.
 *   - Send fails:    row stays published=false; next tick will try again.
 *   - JVM dies mid-batch: at-least-once — some rows may be published twice
 *     on next start. Consumers must be idempotent (prescription-service is).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxEventPublisher {

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Scheduled(fixedDelayString = "${outbox.publisher.fixed-delay-ms:5000}")
    @Transactional
    public void publishPending() {
        List<OutboxEvent> pending = repository.findTop100ByPublishedFalseOrderByCreatedAtAsc();
        if (pending.isEmpty()) return;
        log.debug("outbox: publishing {} pending events", pending.size());

        for (OutboxEvent row : pending) {
            try {
                AppointmentEvent event = objectMapper.readValue(row.getPayload(), AppointmentEvent.class);
                // .get() forces us to wait for the broker ack. Producer config
                // already has acks=all + retries=3, so this either succeeds or
                // throws — no silent loss.
                kafkaTemplate.send(row.getTopic(), String.valueOf(row.getAggregateId()), event).get();
                row.setPublished(true);
                row.setPublishedAt(LocalDateTime.now());
                log.info("outbox -> {} aggregateId={} eventId={}",
                        row.getTopic(), row.getAggregateId(), row.getId());
            } catch (Exception ex) {
                log.error("outbox: failed to publish row id={} topic={}, will retry: {}",
                        row.getId(), row.getTopic(), ex.toString());
                // Leave published=false. Skip the rest of the batch — if the
                // broker is sad, retrying the next 99 won't help right now.
                break;
            }
        }
        repository.saveAll(pending);
    }
}
