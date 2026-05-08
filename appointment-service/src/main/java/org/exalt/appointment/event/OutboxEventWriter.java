package org.exalt.appointment.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.exalt.appointment.entity.OutboxEvent;
import org.exalt.appointment.repository.OutboxEventRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Writes a row to the outbox table. Called from inside an existing
 * @Transactional method so the row is committed atomically with the
 * domain change that produced the event.
 */
@Component
@RequiredArgsConstructor
public class OutboxEventWriter {

    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    public void write(String topic,
                      String aggregateType,
                      Long aggregateId,
                      AppointmentEvent event) {
        try {
            OutboxEvent row = OutboxEvent.builder()
                    .aggregateType(aggregateType)
                    .aggregateId(aggregateId)
                    .eventType(event.eventType())
                    .topic(topic)
                    .payload(objectMapper.writeValueAsString(event))
                    .createdAt(LocalDateTime.now())
                    .published(false)
                    .build();
            repository.save(row);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialise outbox payload", e);
        }
    }
}
