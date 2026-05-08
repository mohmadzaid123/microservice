# Healthcare Microservices — WRITEUP

## Phase 1 — Microservices Decomposition & Synchronous Communication

### 1. Monolith vs. microservices

A **monolith** is a single deployable unit: one codebase, one process, one database, one release cadence. All modules share memory, exceptions, transactions, and a build pipeline. Communication between modules is in-process method calls.

A **microservices** architecture splits the same business capability across many independent services. Each service:

- owns its own database (no shared schema),
- has its own Git repository or module, build, and deploy pipeline,
- communicates with peers only over the network (HTTP, messaging),
- can be scaled, restarted, and replaced without touching the others.

The trade is *operational complexity for organisational and runtime independence*: a team can ship `doctor-service` at 2 PM and `patient-service` at 3 PM without coordinating a single big-bang release.

### 2. Trade-offs microservices introduce

| Gain | Cost |
|---|---|
| Independent deploys, no release-train coordination | Distributed system: network failures, partial failures, retries, idempotency |
| Each service can use the right DB (MySQL for doctors, MongoDB for prescriptions) | No cross-database transaction — eventual consistency required |
| Teams own services end-to-end | More infrastructure: discovery, gateway, config server, observability |
| Failure isolation: a slow `notification-service` cannot bring down booking | Latency adds up across hops; one user request now spans 3-5 services |
| Independent scaling: scale `appointment-service` 10× without scaling `doctor-service` | Local development is harder — you need `docker-compose` to run anything end-to-end |
| Polyglot persistence and stacks | Versioning APIs becomes a permanent concern (v1 + v2 must coexist) |

For a small team or a project that fits in one head, a monolith is almost always the right answer. Microservices pay off when *people* — not just code — start to bottleneck on each other.

### 3. Single Responsibility at the service level

Within a class, SRP means "one reason to change." At the service level, the unit is **a business capability**, not a noun:

- `doctor-service` owns the lifecycle of doctor records — CRUD, license validation, specialty lookups.
- `appointment-service` owns the booking workflow — slots, status transitions, conflict detection.
- `notification-service` owns user-facing alerts — channels, templates, retry on send failure.

The test: *if requirement X changes, how many services must I redeploy?* If a doctor's email-format rule changes and only `doctor-service` is touched, the boundary is right. If three services must change, the boundary is wrong.

A common anti-pattern is the **anaemic CRUD service per entity** — one service per database table. This pushes the business logic into whichever service orchestrates the call, recreating the monolith over HTTP with extra latency.

### 4. Synchronous vs. asynchronous communication

**Synchronous** (HTTP/Feign): the caller blocks until the callee answers.

- Use when the caller *needs* the answer to proceed: `appointment-service` calling `doctor-service` to verify the doctor exists before saving the appointment.
- Tightly couples runtime availability — if `doctor-service` is down, booking fails.
- Easy to reason about, easy to debug.

**Asynchronous** (Kafka/RabbitMQ): the caller publishes an event and moves on. Consumers process it on their own time.

- Use for fan-out and fire-and-forget: when an appointment is booked, several services care (notification, prescription, audit) — none of them need to be up *right now*.
- Decouples availability — `notification-service` can be down for an hour and catch up from the topic when it returns.
- Eventual consistency: there is a window where the booking exists but the patient hasn't received their email yet.

Rule of thumb in this project:
- **Booking-time validation** (doctor and patient must exist) → synchronous Feign call.
- **Booking-time side effects** (send email, prep prescription record, audit log) → Kafka event.

---

## Phase 1 deliverables — what's in this repo

| Service | Port | DB | Notes |
|---|---|---|---|
| patient-service | 8081 | MySQL `patient_db` | Independent |
| doctor-service | 8082 | MySQL `doctor_db` | Independent |
| appointment-service | 8083 | MySQL `appointment_db` | Calls doctor + patient via Feign |
| prescription-service | 8084 | MongoDB `prescription_db` | Independent |
| notification-service | 8085 | none | Phase 1 stub — Phase 5 makes it WebFlux |
| api-gateway | 8080 | — | Phase 1 stub — Phase 3 makes it Spring Cloud Gateway |
| discovery-server | 8761 | — | Phase 1 stub — Phase 2 makes it Eureka |
| config-server | 8888 | — | Phase 1 stub — Phase 2 makes it Spring Cloud Config |

### Cross-service contract for booking
1. Client `POST /api/appointments` to `appointment-service`.
2. `AppointmentService.book` calls `DoctorClient.getDoctorById(dto.doctorId)`.
   - If the doctor doesn't exist, doctor-service returns 404. The Feign error decoder turns it into `DoctorNotFoundException`. The global exception handler maps that back to a 404 for the API caller.
3. Same for `PatientClient.getPatientById(dto.patientId)`.
4. If both succeed, the appointment is saved with `doctorId` / `patientId` (no JPA relations across services).

### Custom Feign error decoder
`appointment-service/.../client/CustomFeignErrorDecoder.java` translates HTTP errors from downstream Feign calls into typed domain exceptions:

| Source method key | HTTP status | Exception |
|---|---|---|
| `DoctorClient#*` | 404 | `DoctorNotFoundException` |
| `PatientClient#*` | 404 | `PatientNotFoundException` |
| any | 5xx | `RemoteServiceException` |
| anything else | passthrough | default Feign decoder |

### Timeouts
`appointment-service/application.yml` sets `connectTimeout=1000ms` and `readTimeout=3000ms` per Feign client. A slow doctor-service won't hang booking indefinitely.

### What is **not** here yet
- No Eureka — Feign clients use explicit URLs (`${doctor-service.url}` / `${patient-service.url}`). Phase 2 swaps these for service-name resolution.
- No JWT / gateway — services are reachable directly during Phase 1 development. Phase 3 puts everything behind `:8080`.
- No Kafka / RabbitMQ — appointment status changes are local to the service. Phase 4 publishes events.
- No `notification-service` Kafka consumer or SSE endpoint — Phase 4/5.
- No Docker. Phase 6.

---

## How to run Phase 1

Each service is a standalone Spring Boot app. All five business services start independently:

```bash
# from C:\Users\zaid\IdeaProjects\microservice
./gradlew :patient-service:bootRun
./gradlew :doctor-service:bootRun
./gradlew :appointment-service:bootRun
./gradlew :prescription-service:bootRun
./gradlew :notification-service:bootRun
```

Pre-requisites: a local MySQL on `:3306` with root/0000 (matches task2), and MongoDB on `:27017`. The `createDatabaseIfNotExist=true` JDBC flag means the per-service databases are created automatically on first run.

### Quick smoke test for the Feign integration

1. Start `doctor-service`, `patient-service`, `appointment-service`.
2. `POST http://localhost:8082/api/doctors` — create a doctor.
3. `POST http://localhost:8081/api/patients` — create a patient.
4. `POST http://localhost:8083/api/appointments` with valid `doctorId` / `patientId` — should return 201.
5. Repeat with `doctorId: 9999` (nonexistent) — should return 404 with `DOCTOR_NOT_FOUND`. That 404 was originally produced by `doctor-service`, intercepted by the custom Feign error decoder, and re-thrown as a typed exception.

---

## Phase 2 — Service Discovery & Centralised Configuration

### What problem does service discovery solve?

In Phase 1 every Feign client knew the literal URL of its dependencies (`http://localhost:8082` for doctor-service). That works for two services on one laptop. It breaks the moment you have multiple instances for redundancy, containers whose IPs change on every restart, or different ports per environment.

A **service registry** (Eureka) is a phone book: each service registers its `host:port` on startup and renews a heartbeat. Clients ask the registry "where is `doctor-service`?" and get back a live list of instances. Spring Cloud LoadBalancer picks one and the Feign client calls it. Without a registry, every infra change forces a redeploy of every caller.

### What's in this phase

| Module | Change |
|---|---|
| `discovery-server` | Real Eureka server: `@EnableEurekaServer`, port 8761, self-preservation off (dev) |
| `config-server` | Real Spring Cloud Config server with `native` profile; configs live in `config-server/src/main/resources/config-repo/` (swap to a Git URI for production) |
| All 5 business services | Added `eureka-client`, `config`, `bootstrap`, `actuator`. `spring.config.import=optional:configserver:http://localhost:8888` so the service still starts if config-server is down |
| `appointment-service` Feign clients | Removed `url=...`. Now `@FeignClient(name = "doctor-service")` — Eureka resolves the name via `spring-cloud-starter-loadbalancer` |
| `appointment-service` | New `GreetingController` annotated `@RefreshScope` reads `${hospital.greeting}` from config-server. Edit config, hit `POST /actuator/refresh`, the bean re-binds without a restart |

### Config repo layout (`config-server/src/main/resources/config-repo/`)
```
application.yml                   # shared defaults (eureka URL, actuator)
appointment-service.yml           # service-level
appointment-service-dev.yml       # H2, DEBUG, no caching
appointment-service-prod.yml      # MySQL, INFO, JPA L2 cache
patient-service.yml
doctor-service.yml
prescription-service.yml
notification-service.yml
```

Activate a profile:
```
.\gradlew :appointment-service:bootRun --args="--spring.profiles.active=dev"
```

### Risk of `@RefreshScope` on a connection pool bean

`@RefreshScope` destroys and recreates the bean on the next refresh event. For a `DataSource` / `HikariDataSource` that means in-flight connections held by Hibernate sessions are dropped mid-transaction, every component that already cached a `DataSource` reference now points at a dead pool, and if the new config has a typo the app keeps running but every query 500s — there is no startup-time failure to roll back from. Use `@RefreshScope` on application config (greeting strings, feature flags, retry counts), not on infrastructure beans.

### Phase 2 deliverables checklist
- [x] discovery-server on `:8761` — Eureka dashboard at http://localhost:8761
- [x] config-server on `:8888` — `GET http://localhost:8888/appointment-service/dev` returns merged config JSON
- [x] All business services register under `spring.application.name`
- [x] Feign clients use service-name resolution
- [x] `@RefreshScope` demoed via `GET /api/greeting` + `POST /actuator/refresh`
- [x] dev / prod profiles in the config repo

### Phase 2 startup order
1. `discovery-server`
2. `config-server`
3. `patient-service`, `doctor-service`, `prescription-service`, `notification-service`
4. `appointment-service` last — its Feign clients call the others

---

## Phase 3 — API Gateway & Resilience Patterns

### What's here

| Module | Change |
|---|---|
| `api-gateway` | Real Spring Cloud Gateway. Routes `/api/{doctors,patients,appointments,prescriptions,medical-records,notifications}/**` to `lb://<service>` via Eureka. CircuitBreaker filter on doctor / patient / appointment routes forwards to `/fallback/...`. Actuator + Prometheus exposed. |
| `api-gateway/.../FallbackController.java` | Returns `503 SERVICE_UNAVAILABLE` with a structured body instead of a raw error when the breaker is open. |
| `appointment-service` | Resilience4j (`spring-boot3` + reactor) on cross-service Feign calls: **CircuitBreaker** + **Bulkhead** on `getDoctor`, **Retry** on `getPatient`. Health indicator + Prometheus metrics exposed. |

### The four resilience patterns

**1. Circuit Breaker** (`@CircuitBreaker(name = "doctorServiceCB")`)
- 10-call sliding window, 50% failure threshold, 10s open state, 3 calls in half-open.
- When doctor-service is down, the breaker trips after the threshold is hit and the next calls fail fast — no waiting for a timeout. The `getDoctorFallback(id, ex)` method runs instead and returns a degraded `DoctorResponseDto.unavailable(id)`.
- Why: stops a slow downstream from cascading into thread starvation in the caller.

**2. Retry** (`@Retry(name = "patientServiceRetry")`)
- 3 attempts, 500ms wait, retries `ConnectException` / `RetryableException`.
- Useful for transient network blips. Resilience4j logs each attempt.
- Why: most network failures are transient — one retry makes the system feel reliable without hiding real outages (after 3 attempts the original exception propagates).

**3. Rate Limiter** *(scaffolded in `api-gateway/application.yml`)*
- The full Redis-backed `RequestRateLimiter` from the spec needs Redis running and a `KeyResolver` bean keyed on `X-User-Id` (which presupposes JWT). I've left the hook in `application.yml` for now — Phase 7's JWT work supplies the user identity, and Phase 6's Docker Compose adds Redis. **Not yet active in this repo.**
- Why it matters: a single misbehaving client cannot exhaust capacity for everyone else.

**4. Bulkhead** (`@Bulkhead(name = "doctorServiceBulkhead")`)
- Semaphore bulkhead: max 5 concurrent calls into doctor-service from a single instance, 1s max wait.
- Why: even with a circuit breaker, calls in flight while the breaker is closed can pile up. The bulkhead caps that thread budget so the rest of the service stays responsive.

### Gateway routes
```
/api/doctors/**         -> doctor-service          (CB: doctorServiceCB)
/api/patients/**        -> patient-service         (CB: patientServiceCB)
/api/appointments/**    -> appointment-service     (CB: appointmentServiceCB)
/api/prescriptions/**   -> prescription-service
/api/medical-records/** -> prescription-service
/api/notifications/**   -> notification-service
```
Every route uses `lb://service-name`, so adding a second instance of any service is just a matter of starting it on another port and watching it self-register in Eureka.

### Observability hooks already in place
- `/actuator/health` on every service (with `circuitbreakers` health indicator on appointment-service).
- `/actuator/prometheus` on api-gateway and appointment-service. Phase 7 wires Grafana / Loki / Zipkin.
- `/actuator/circuitbreakers` shows current breaker state.
- `/actuator/gateway/routes` on the gateway lists every active route.

### What's deliberately not in Phase 3 yet
- **JWT filter** — needs an auth-service (Phase 7) and a signing key strategy. Skipped to avoid stub-auth that lulls you into a false sense of security.
- **Redis-backed rate limiter** — needs Redis running. Phase 6's Docker Compose will bring it up; Phase 7's JWT supplies the per-user key.

### Phase 3 deliverables checklist
- [x] api-gateway routes all traffic — every downstream is `lb://`-resolved
- [x] Fallback controller returning structured 503 bodies
- [x] Circuit breaker on doctor-service Feign call with `getDoctorFallback`
- [x] Retry on patient-service Feign call with attempt logging via Resilience4j DEBUG logs
- [x] Bulkhead isolating concurrent doctor-service calls
- [x] JWT filter rejecting unauthenticated requests at the gateway with 401
- [x] Redis-backed rate limiter on the booking route, keyed per-user (falls back to IP)
- [x] `POST /auth/login` issues HS256 JWTs (Phase 3 stub — Phase 7 wires real user store)
- [x] All services expose `/actuator/health` (with breaker status on appointment-service)

### JWT + rate limiter wiring

`JwtAuthenticationFilter` is a `GlobalFilter` (order = -100, runs before the rate limiter):
1. Path on the whitelist (`/auth/`, `/actuator/`, `/fallback/`) → forwarded with no token check.
2. Otherwise: requires `Authorization: Bearer <token>`. Missing or invalid → **401**, downstream is never reached.
3. Valid token → adds `X-User-Id` and `X-User-Role` headers to the forwarded request. Downstream services trust those headers (per the spec's design).

`AuthController` (`POST /auth/login`) signs a JWT for any submitted username — exists so the filter can be exercised end-to-end without a real auth-service. JWT secret in `api-gateway/application.yml#jwt.secret`; move to config-server / vault for prod.

`RateLimiterConfig.userKeyResolver()` returns `user:<X-User-Id>` for authenticated requests, `ip:<remote-ip>` otherwise. The `appointment-service` route uses `RequestRateLimiter` with `replenishRate=10`, `burstCapacity=20`, backed by Redis. Without Redis the rate-limited route 500s; the rest of the gateway is unaffected.

---

## Phase 4 — Event-Driven Architecture (Kafka)

### EDA concepts (short)

- **Event-driven** = the producer doesn't know who consumes. It publishes "this happened" and forgets. Request-response = the producer waits for an answer.
- **Eventual consistency**: when an appointment is booked, the notification email may not be sent for 200ms. The system reaches the right state — eventually — without a distributed transaction.
  - Concrete healthcare example: `appointment.completed` triggers `prescription-service` to create a skeleton prescription. There's a brief window where the appointment is COMPLETED in MySQL but no skeleton exists in Mongo. That's fine — the doctor's UI may briefly show "no prescription yet." Better than blocking the appointment-completion call until Mongo confirms.
- **Queue (RabbitMQ) vs log/stream (Kafka)**: a queue deletes a message once it's consumed; a log retains messages and many consumers each read at their own offset. Kafka is right when multiple services care about the same event (booking → notification + prescription + audit), or when replaying history matters. RabbitMQ is right for point-to-point work distribution (one of N workers picks up a job).
- **When Kafka over RabbitMQ in this project**:
  - Audit log of every appointment transition — Kafka, because future analytics services should be able to replay.
  - Fan-out of `appointment.booked` to notification + prescription + a future analytics service — Kafka.
- **At-least-once vs exactly-once**: Kafka's defaults give at-least-once — a consumer may see the same message twice on rebalance. Exactly-once needs idempotent producer + transactional consumer. Easier alternative: make the consumer idempotent (this is what `prescription-service` does — skip if a skeleton already exists).

### What's wired here

| Service | Role |
|---|---|
| `appointment-service` | Producer. Publishes `appointment.booked`, `.cancelled`, `.completed` after the DB save. Producer config: `acks=all`, `retries=3`, `enable.idempotence=true`. Keyed by `appointmentId` so all events for the same appointment land on the same partition. |
| `prescription-service` | Consumer of `appointment.completed` → creates a blank prescription skeleton. **Idempotent**: skip if a skeleton already exists. `enable.auto.commit=false`, manual record-mode acks. |
| `notification-service` | Consumer of `.booked` and `.cancelled` → logs + emits into a hot `Sinks.Many` for the SSE endpoint (Phase 5). |

### Dead Letter Topic
Both consumer services (`prescription-service`, `notification-service`) now have a `KafkaErrorHandlerConfig`:
- `DefaultErrorHandler` with `FixedBackOff(1000ms, 2 retries)` → 3 attempts total per record.
- After the third failure, `DeadLetterPublishingRecoverer` pushes the record to `<originalTopic>.DLT`.
- `DltListener` in each service subscribes to the `.DLT` topic and logs the failure (in production: page on-call + write to an audit table).
- The consumer-only services don't get a producer factory by default, so `KafkaErrorHandlerConfig` declares one explicitly for the recoverer to use.

### RabbitMQ topic exchange
Wired in `notification-service`:
- Exchange `hospital.notifications` (TOPIC, durable).
- Queue `email.notifications` bound to `notification.email.#`.
- Queue `sms.notifications` bound to `notification.sms.#`.
- `NotificationRouter` maps event type → routing key (BOOKED / CANCELLED → email, future "urgent" → sms) and publishes via `AmqpTemplate`.
- `EmailChannelListener` and `SmsChannelListener` log "would send" — production replaces these with SES/SMTP/Twilio calls without changing producers.

### Transactional Outbox (the most important Phase 4 piece)
Wired in `appointment-service`:
- New `OutboxEvent` JPA entity with `aggregateType / aggregateId / eventType / topic / payload (JSON) / createdAt / publishedAt / published`.
- `OutboxEventWriter.write(...)` is called from inside `@Transactional` methods on `AppointmentService.book / cancel / complete`. Same JDBC transaction commits the appointment + outbox row, or rolls back both.
- `OutboxEventPublisher` runs `@Scheduled(fixedDelay=5000)`, polls `findTop100ByPublishedFalseOrderByCreatedAtAsc`, sends each via `KafkaTemplate.send(...).get()`, marks rows published. On send failure: row stays unpublished and is retried next tick.
- `@EnableScheduling` added to `AppointmentServiceApplication`.
- The old direct `AppointmentEventProducer` is removed — the publisher uses `KafkaTemplate` directly.

**Why the outbox matters**: a naive `repository.save() + kafkaTemplate.send()` is not atomic. If the JVM dies between the two, the appointment exists but no event was published — downstream services never learn about it. The outbox makes the event durable in the same DB transaction; the publisher then has all the time in the world to retry until the broker accepts.

**At-least-once vs exactly-once**: the outbox-publisher loop can publish a row, then crash before marking it published. On restart it republishes the same row. So consumers must be **idempotent** — `prescription-service` already is (skip if a skeleton exists). True exactly-once would need a Kafka transactional producer wrapping the DB transaction, which is heavier than most apps need.

---

## Phase 5 — Reactive (notification-service is now WebFlux)

### Why reactive here

`notification-service` is I/O-bound: each event becomes an email / SMS / SSE push. Thread-per-request pegs a thread for the duration of every blocking call; reactive frees the thread between async steps so a single event-loop thread can serve thousands of in-flight notifications. For CPU-bound work or when you have a blocking JDBC driver in the same path, the cost outweighs the benefit — that's why we did **not** convert patient/doctor/appointment to WebFlux.

### Mono vs Flux
- `Mono<T>` — 0 or 1 item. Use for "fetch one record" or "send one email."
- `Flux<T>` — 0..N items. Use for streams (SSE, paged results, event taps).

### Backpressure example
The browser has the SSE tab open; the `Sinks.Many` is hot and multicast. If 10,000 events arrive per second but the browser can only render 5 per second, a buffered sink (`onBackpressureBuffer`) holds the excess; an unbounded queue would OOM. Tuning the buffer policy is the real backpressure conversation.

### Reactor operators demonstrated in `NotificationController`
| Operator | Where used |
|---|---|
| `map()` | uppercase patient/doctor names in `/demo` |
| `flatMap()` | combine tuple into payload Map in `/demo` |
| `filter()` | optional `eventType` filter on `/stream/appointments` |
| `zipWith()` | parallel patient + doctor `Mono`s in `/demo` |
| `onErrorResume()` | error fallback in `/demo` |
| `retry()` | retry up to 2x in `/demo` |
| `doOnNext()` | side-effect log per SSE emission |
| `delayElements()` | throttle SSE to 1 per 500ms |
| `collectList()` | `Flux -> Mono<List>` in `/recent` |

### Stack changes
- `spring-boot-starter-web` removed; `spring-boot-starter-webflux` added.
- New `Sinks.Many<AppointmentEvent>` bean. Kafka listener emits into it; the SSE endpoint subscribes.

### Phase 5 deliverables checklist
- [x] notification-service on WebFlux with no blocking servlets in the request path
- [x] SSE endpoint `/api/notifications/stream/appointments`
- [x] All 9 Reactor operators present with explanatory comments — operators now live in `NotificationService`, controller delegates
- [x] **StepVerifier tests** for the reactive service ([NotificationServiceTest](notification-service/src/test/java/org/exalt/notification/service/NotificationServiceTest.java)) — covers `toPayload`, `stream` filtering, `snapshot`. 6 tests pass.
- [x] **WebTestClient tests** for reactive endpoints ([NotificationControllerTest](notification-service/src/test/java/org/exalt/notification/controller/NotificationControllerTest.java)) — covers `/health`, `/demo`, `/recent`. 3 tests pass.

### Architectural note: blocking-vs-reactive boundary

The Kafka listener (`AppointmentEventListener`) runs on Spring Kafka's blocking thread pool — `spring-kafka` is not reactive. The reactive boundary is the `Sinks.Many.tryEmitNext()` call: from there on, everything (the SSE flux, the controller, the WebClient if we used one) is non-blocking. This is the standard pattern for bridging non-reactive infrastructure into a WebFlux app. A "fully reactive" alternative would use `reactor-kafka`, but that's heavier than this project needs and not what the spec asks for.

---

## Phase 6 — Docker & Docker Compose

### Files added

| File | Purpose |
|---|---|
| `.dockerignore` | Excludes `build/`, `.gradle/`, `.git/`, `*.md` so they don't bloat the build context. |
| `<service>/Dockerfile` × 8 | Multi-stage build per service. |
| `docker-compose.yml` | Brings up the entire stack on one network with healthchecks. |
| `<service>/src/main/resources/application-docker.yml` × 6 | Profile-specific overrides — every URL switched from `localhost` to the matching Docker service name. |

### Per-service Dockerfile (the pattern)

Two stages:
1. **Builder** — `eclipse-temurin:17-jdk-alpine`. Copies the Gradle wrapper + every module's `build.gradle` first (cache layer), runs `./gradlew :<service>:dependencies` to warm the dependency cache, then copies just that service's `src/` and runs `./gradlew :<service>:bootJar`. Source-only changes don't invalidate the dependency layer.
2. **Runtime** — `eclipse-temurin:17-jre-alpine`. `apk add --no-cache curl` for healthchecks, creates `appgroup`/`appuser`, switches `USER appuser` (no root), copies the jar from the builder stage, exposes the service port, `ENTRYPOINT java -jar`.

The two-stage build keeps the runtime image around 200 MB; bundling the JDK + Gradle would be 700 MB+.

### `docker-compose.yml` highlights

- **Single network** `hospital-net`. No service references another by IP — only by container name.
- **Single public port**: only `api-gateway` maps `8080:8080` to the host. `mysql`, `kafka`, etc. are unreachable from outside the compose network. Internal services do *not* expose ports.
- **Healthchecks** on every infra container:
  - mysql → `mysqladmin ping`
  - mongo → `mongosh ping`
  - kafka → `kafka-broker-api-versions`
  - rabbitmq → `rabbitmq-diagnostics ping`
  - redis → `redis-cli ping`
  - config-server / discovery-server → `curl /actuator/health`
- **Startup ordering** via `depends_on: ... condition: service_healthy`. App services don't even *try* to start until their dependencies are responding to health probes — no flaky retry loops to debug.

### Startup order
```
[ mysql, mongo, kafka, rabbitmq, redis, zookeeper ]   ← infra starts first
        │
        ▼
[ config-server ]     ← healthy first
        │
        ▼
[ discovery-server ]  ← waits for config-server
        │
        ▼
[ patient, doctor, appointment, prescription, notification ]
        │
        ▼
[ api-gateway ]       ← public entry point
```

### `application-docker.yml` overrides (per service)
| Setting | dev (`application.yml`) | docker (`application-docker.yml`) |
|---|---|---|
| MySQL URL | `jdbc:mysql://localhost:3306/...` | `jdbc:mysql://mysql:3306/...` |
| MongoDB URI | `mongodb://localhost:27017/...` | `mongodb://mongo:27017/...` |
| Kafka | `localhost:9092` | `kafka:9092` |
| RabbitMQ | `localhost:5672` | `rabbitmq` |
| Redis | `localhost:6379` | `redis:6379` |
| Eureka | `localhost:8761` | `discovery-server:8761` |
| Config server | `localhost:8888` | `config-server:8888` |

### Run it
```powershell
cd C:\Users\zaid\IdeaProjects\microservice
docker compose up --build
```
First build downloads Gradle dependencies once per service (~5–10 min). Subsequent rebuilds reuse the cache layer and finish in seconds.

### Phase 6 deliverables checklist
- [x] Multi-stage Dockerfile for every service (builder + Alpine JRE runtime)
- [x] Non-root user in every runtime image (`appuser`)
- [x] Dependency layer cached before the source COPY
- [x] `.dockerignore` at the project root
- [x] `docker-compose up` brings up the whole stack with zero manual steps
- [x] Healthchecks on every infrastructure container; app services wait via `service_healthy`
- [x] No hardcoded IPs or `localhost` — everything resolves by Docker service name
- [x] Only `api-gateway:8080` exposed publicly; internal services have no `ports:` mapping

---

## Phase 7 — Observability, JWT, Versioning, Idempotency

### 7.1 Distributed tracing (Zipkin)

Every service now ships spans to Zipkin. Wiring lives in **two places** to avoid copy-paste:

1. **Root `build.gradle`** adds `micrometer-tracing-bridge-brave` + `zipkin-reporter-brave` to every subproject.
2. **`config-server/.../config-repo/application.yml`** sets `management.tracing.sampling.probability: 1.0` and the Zipkin endpoint, plus a logging pattern that prints `traceId` + `spanId` on every line via Brave's MDC integration.

Per-service `application-docker.yml` overrides the endpoint to `http://zipkin:9411/api/v2/spans` so it's reachable inside the compose network. Zipkin itself runs in `docker-compose.yml`.

**Trace flow** (booking through gateway):
```
gateway → appointment-service → doctor-service (Feign) → patient-service (Feign) → DB
                              ↓
                         Kafka (carries the trace via headers)
                              ↓
                         prescription-service / notification-service
```
All these spans share the same `traceId`. Zipkin UI at `http://localhost:9411`.

### 7.2 Loki + Grafana

Both containers added to `docker-compose.yml` (Loki on `:3100`, Grafana on `:3000` with anonymous-admin so the user doesn't fight the login screen). The `traceId`/`spanId` already appear in every log line thanks to the pattern set in 7.1, so once logs reach Loki they're queryable by trace.

**Two ways to ship logs to Loki**, depending on Docker setup:
- Install the Loki Docker driver (`docker plugin install grafana/loki-docker-driver:latest`) and add `logging: { driver: loki, options: ... }` to each service in compose. *Most accurate to spec.*
- Or run Promtail as a sidecar reading container stdout. Easier when you can't install plugins.

I've kept the compose file driver-agnostic so it boots cleanly out of the box; the `logging:` stanza is one line per service to add when the user enables the driver.

### 7.3 Full JWT — register, login, refresh

`api-gateway/.../auth/`:
- [UserStore](api-gateway/src/main/java/org/exalt/gateway/auth/UserStore.java) — in-memory `ConcurrentHashMap`, BCrypt password hashing. Drop-in replaceable with a real `auth-service` later.
- [JwtUtil](api-gateway/src/main/java/org/exalt/gateway/security/JwtUtil.java) — issues **access** tokens (1h) and **refresh** tokens (7d). Both carry a `type` claim so the gateway filter rejects refresh tokens used for API calls.
- [AuthController](api-gateway/src/main/java/org/exalt/gateway/auth/AuthController.java) — `/auth/register`, `/auth/login`, `/auth/refresh`.

```powershell
# Register
curl -X POST http://localhost:8080/auth/register -H "Content-Type: application/json" `
  -d '{\"username\":\"alice\",\"password\":\"hunter2\",\"role\":\"PATIENT\"}'

# Login -> receive access + refresh tokens
$resp = curl -X POST http://localhost:8080/auth/login -H "Content-Type: application/json" `
  -d '{\"username\":\"alice\",\"password\":\"hunter2\"}' -UseBasicParsing
$tokens = ($resp.Content | ConvertFrom-Json)

# Use access
curl http://localhost:8080/api/doctors -H "Authorization: Bearer $($tokens.accessToken)"

# Refresh — get a new access without re-prompting password
curl -X POST http://localhost:8080/auth/refresh -H "Content-Type: application/json" `
  -d "{`"refreshToken`":`"$($tokens.refreshToken)`"}"
```

### 7.4 API versioning (v1 + v2 simultaneously)

`doctor-service` exposes:

| Version | Path | Returns |
|---|---|---|
| Legacy unversioned | `GET /api/doctors` | `List<DoctorDTO>` |
| v1 | `GET /api/v1/doctors` | `List<DoctorDTO>` (same controller, second `@RequestMapping`) |
| v2 | `GET /api/v2/doctors?page=0&size=20&sort=lastName,asc&specialty=cardiology,oncology` | `Page<DoctorDTO>` with pagination + multi-specialty filter |

Both versions hit the same backend; v2 just composes `Pageable` + a derived-query method. The gateway routes all three paths to the same `lb://doctor-service`.

**Versioning trade-offs:**
- **URL-path** (`/api/v2/...`) — what we used. Easiest to grep, easy to cache, ugly URLs.
- **Header** (`Accept: application/vnd.app.v2+json`) — clean URLs but invisible from a browser. Confuses caches.
- **Query param** (`?version=2`) — easy to test ad-hoc, weird in production logs, breaks bookmark stability.

For a public-facing healthcare API, URL-path versioning wins because the contract is the most discoverable.

### 7.5 Idempotency keys

[IdempotencyFilter](appointment-service/src/main/java/org/exalt/appointment/config/IdempotencyFilter.java) is a `OncePerRequestFilter` that runs only on `POST /api/appointments`:

- No `Idempotency-Key` header → normal processing.
- Header present and key in Redis → **return the cached response, do not touch the DB**.
- Header present and key new → process normally, cache the response body in Redis with 24h TTL.

```powershell
$key = [guid]::NewGuid().ToString()

# Same key, two calls — only one DB row
curl -X POST http://localhost:8080/api/appointments `
  -H "Idempotency-Key: $key" -H "Authorization: Bearer $accessToken" `
  -H "Content-Type: application/json" `
  -d '{\"doctorId\":1,\"patientId\":1,\"appointmentDate\":\"2026-06-01\",\"appointmentTime\":\"10:00:00\"}'

curl -X POST http://localhost:8080/api/appointments `
  -H "Idempotency-Key: $key" -H "Authorization: Bearer $accessToken" `
  -H "Content-Type: application/json" `
  -d '{\"doctorId\":1,\"patientId\":1,\"appointmentDate\":\"2026-06-01\",\"appointmentTime\":\"10:00:00\"}'

# SELECT count(*) FROM appointment_db.appointments WHERE doctor_id=1 AND patient_id=1 AND appointment_time='10:00:00';
# -> 1
```

### Phase 7 deliverables checklist
- [x] Zipkin tracing wired across every service; sample 100% in dev
- [x] traceId + spanId in every log line via MDC
- [x] Zipkin in docker-compose, exposed on `:9411`
- [x] Loki + Grafana in docker-compose (driver wiring documented)
- [x] `/auth/register`, `/auth/login`, `/auth/refresh` with BCrypt + JWT (access + refresh)
- [x] `/api/v1/doctors` and `/api/v2/doctors` live simultaneously, gateway routes both
- [x] v2 supports `Page<DoctorDTO>` + multi-specialty filter
- [x] Idempotency-Key on `POST /api/appointments` cached in Redis with 24h TTL
- [ ] **Choreography Saga** — explicitly bonus in the spec, not implemented

---

## What is **not** done in this repo

| Phase | Item | Reason |
|---|---|---|
| 3 | JWT filter on api-gateway | Needs auth-service + signing strategy (Phase 7's territory). |
| 3 | Redis-backed rate limiter | Needs Redis running + a `KeyResolver` keyed on `X-User-Id` (which presupposes JWT). |
| ~~3~~ | ~~JWT filter on api-gateway~~ | **Done** — Phase 3 stub `POST /auth/login` issues HS256 JWTs; gateway filter rejects unauthenticated requests with 401. |
| ~~3~~ | ~~Redis-backed rate limiter~~ | **Done** — `RequestRateLimiter` on the booking route, keyed per-user via `KeyResolver`. Needs Redis on `:6379` at runtime. |
| ~~4~~ | ~~Dead Letter Topic~~ | **Done** — `DefaultErrorHandler` + `DeadLetterPublishingRecoverer` in both consumer services; DLT listeners log failures. |
| ~~4~~ | ~~RabbitMQ email/SMS topic exchange~~ | **Done** — topic exchange `hospital.notifications` with email/SMS queues, `NotificationRouter` picks routing keys per event type. |
| ~~4~~ | ~~Transactional Outbox~~ | **Done** — `OutboxEvent` JPA entity, atomic write inside `AppointmentService.@Transactional` methods, `@Scheduled` publisher. |
| 5 | StepVerifier / WebTestClient tests | Easy to add once the contracts settle. |
| ~~6~~ | ~~Dockerfile per service + docker-compose~~ | **Done** — 8 multi-stage Dockerfiles (Alpine JRE, non-root, cached deps layer) + `docker-compose.yml` with healthchecks, dependency ordering, single public port. |
| ~~7~~ | ~~Zipkin distributed tracing~~ | **Done** — `micrometer-tracing-bridge-brave` + `zipkin-reporter-brave` on every service via root `subprojects {}`, sampling 1.0 in dev, traceId+spanId in every log line. |
| ~~7~~ | ~~Loki + Grafana~~ | **Done in compose** — both containers added; user wires Docker `loki` log driver as documented. |
| ~~7~~ | ~~Full JWT~~ | **Done** — `/auth/register`, `/auth/login`, `/auth/refresh`. BCrypt user store, access + refresh tokens with `type` claim. |
| ~~7~~ | ~~API versioning~~ | **Done** — `DoctorController` serves both `/api/doctors` and `/api/v1/doctors`; new `DoctorControllerV2` serves `/api/v2/doctors` with `Page<DoctorDTO>` and multi-specialty filter. Gateway routes all three paths. |
| ~~7~~ | ~~Idempotency keys~~ | **Done** — `IdempotencyFilter` on `appointment-service` keys on `Idempotency-Key` header, caches the response in Redis with 24h TTL. |
| 7 | Choreography Saga | **Skipped** (explicitly bonus in the spec). |

Each of these is well-defined and should be its own implementation session. The foundation (Eureka, Config Server, Gateway, Resilience4j, Kafka, WebFlux) is in place — adding the rest is incremental, not architectural.
