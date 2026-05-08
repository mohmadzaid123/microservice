package org.exalt.appointment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Transactional outbox row. Written in the SAME transaction as the
 * Appointment save, so either both succeed or both roll back. A scheduled
 * publisher polls for unpublished rows and pushes them to Kafka.
 *
 * Why not just send to Kafka inline?
 *   - Kafka does not participate in the JPA transaction. If the JVM dies
 *     between repository.save(appointment) and kafkaTemplate.send(...) the
 *     event is lost.
 *   - If the Kafka send is FIRST and the DB commit fails, we've published
 *     a phantom event for an appointment that doesn't exist.
 * Outbox solves both: the only thing that can fail is the publisher's send,
 * which retries forever until the broker accepts.
 */
@Entity
@Table(name = "outbox_events", indexes = {
        @Index(name = "idx_outbox_published_created", columnList = "published, createdAt")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OutboxEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String aggregateType;     // "Appointment"

    @Column(nullable = false)
    private Long aggregateId;

    @Column(nullable = false)
    private String eventType;         // "BOOKED" | "CANCELLED" | "COMPLETED"

    @Column(nullable = false)
    private String topic;             // Kafka topic to publish to

    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;           // JSON-serialised AppointmentEvent

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime publishedAt;

    @Column(nullable = false)
    private boolean published;
}
