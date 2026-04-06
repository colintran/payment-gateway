# Payment Gateway Submission — Developer Notes

> **Author:** Dinh TRAN  
> **Stack:** Java 17 · Spring Boot 3.2 · Gradle · Docker / docker-compose · Mountebank (bank simulator)

---

## Table of Contents

1. [Pre-requisites](#1-pre-requisites)
2. [Useful Commands](#2-useful-commands)
3. [Architecture and key design decisions](#3-architecture)
4. [Model & Field Mapping](#4-model--field-mapping)
5. [Data Flow](#5-data-flow)
6. [API Flows](#6-api-flows)
7. [Observability & Tracing](#7-observability--tracing)
8. [Production Configuration](#8-production-configuration)
9. [Test Pyramid](#9-test-pyramid)
10. [Example cURL Commands](#10-example-curl-commands)

---

## 1. Pre-requisites

| Tool | Minimum version | Purpose |
|------|----------------|---------|
| **JDK** | 17 | Compile & run the application |
| **Docker** | 24+ | Run containers |
| **docker-compose** | v2 (or Docker Compose plugin) | Orchestrate gateway + bank simulator |
| **Python 3** | 3.8+ | Run E2E smoke tests (stdlib only, no pip needed) |

> **Note:** Gradle itself does **not** need to be installed globally — the included `./gradlew` wrapper downloads it automatically on first run.

---

## 2. Useful Commands

### Build

```bash
# Compile, run all unit & integration tests, enforce ≥95% line/method coverage (currently 100% cover, see how to view Jacoco report below), build JAR
./gradlew clean build

# Build JAR only (skip tests)
./gradlew bootJar

# Run tests only
./gradlew test

# View HTML test report
open build/reports/tests/test/index.html

# View JaCoCo coverage report
open build/reports/jacoco/test/html/index.html
```

### Run locally with docker-compose

The Dockerfile uses a **pre-built JAR** approach. You must build the JAR on the host first, then let Docker package it.
> **Note:** Recommended to run by docker-compose, so you have the gateway and bank simulator working together

```bash
# Step 1 — build (the command is enhanced to build the JAR and generate latest docker image, keeping later docker-compose always using up-to-date image)
./gradlew build

# Step 2 — start all services
docker-compose up

# Stop and remove containers
docker-compose down

# Tail logs for the gateway only
docker-compose logs -f payment_gateway
```

Services started by docker-compose:

| Service | Container | Host port | Description |
|---------|-----------|-----------|-------------|
| `payment_gateway` | `payment_gateway` | `8090` | This application |
| `bank_simulator` | `bank_simulator` | `8080` | Mountebank mock bank |

Swagger UI is available at **http://localhost:8090/swagger-ui.html** when running via docker-compose (`SPRINGDOC_ENABLED=true` is set in `docker-compose.yml`).

### Full build + E2E test in one command

```bash
# Builds JAR → builds Docker image → spins up docker-compose → runs Python smoke tests → tears down
./gradlew clean build e2eTest
```

---

## 3. Architecture

The project follows **Hexagonal (Ports & Adapters)** architecture. The domain core has zero knowledge of Spring, HTTP, or persistence frameworks — it only depends on interfaces (ports) that adapters implement.

```
┌─────────────────────────────────────────────────────────────┐
│                        Inbound Adapters                      │
│                                                             │
│   controller/                                               │
│   ├── PaymentGatewayController   (@RestController)          │
│   ├── model/  PostPaymentRequest, PaymentResponse           │
│   ├── mapper/ PaymentGatewayControllerMapper  (MapStruct)   │
│   ├── validator/ PostPaymentRequestValidator                 │
│   └── exception/handler/ CommonExceptionHandler             │
└──────────────────────────┬──────────────────────────────────┘
                           │  IPaymentGatewayService (inbound port)
┌──────────────────────────▼──────────────────────────────────┐
│                         Core Domain                          │
│                                                             │
│   core/                                                     │
│   ├── service/  PaymentGatewayService                       │
│   ├── service/  IBankGateway         (outbound port)         │
│   ├── service/  IPaymentPersistence (outbound port)         │
│   ├── model/    PaymentBom          (domain model)          │
│   ├── enums/    PaymentStatus                               │
│   ├── exception/ GenericException, PaymentNotFoundException, InvalidCardNumberException │
│   └── utils/    MaskingUtils  (maskCardNumber, maskCvv, extractLastFour)          │
└──────────┬───────────────────────────────┬──────────────────┘
           │ IBankGateway                  │ IPaymentPersistence
           │ (outbound port)               │ (outbound port)
┌──────────▼───────────────┐  ┌───────────▼──────────────────┐
│   Outbound Adapter        │  │   Outbound Adapter            │
│   apiprovider/            │  │   repository/                 │
│   ├── BankService         │  │   ├── PaymentPersistence      │
│   ├── mapper/ BankGatewayMapper│  │   ├── PaymentsRepository      │
│   ├── model/ BankRequest  │  │   ├── mapper/ PaymentEntityMapper│
│   │         BankResponse  │  │   └── model/ PaymentEntity    │
│   └── exception/          │  └──────────────────────────────┘
│       BankAdapterException│           In-memory ConcurrentHashMap
└───────────────────────────┘
         ↓ HTTP (RestClient)
   Bank Simulator (Mountebank :8080)
```

### Layer responsibilities

| Package | Role | Depends on |
|---------|------|-----------|
| `controller/` | Deserialise HTTP request → BOM, serialise BOM → HTTP response, input validation | `core/` |
| `core/` | Business rules, orchestration, domain model | Nothing external |
| `apiprovider/` | Call external bank over HTTP, translate BOM ↔ bank DTOs | `core/` ports |
| `repository/` | Persist/retrieve payments (in-memory), translate BOM ↔ entity | `core/` ports |
| `configuration/` | Spring bean wiring (RestClient, timeouts) | Spring only |

### Key design decisions
- The repository is structured so that it reflects the production-ready code base:
    - Configurations are defined in `application.properties`, and separated between real phase and local test, and environment variables help tailor to phase-specific settings later
    - `model` contains DTO classes, which are easily replaced afterwards by automatic generated classes (e.g. yaml file via OpenAPI generator)
    - `gradlew` is enhanced with `e2eTest` and `coverage measurement` is included (using jacoco), so the convenient idiom `gradlew clean build e2eTest` can be integrated to any `CI runners` (of Github, Bitbucket, etc) to guardrail quality and facilitate auto-merge if necessary
- `API endpoint` path is renamed to `/api/v1/payment`, because:
    - `/api` to distinguish with other human interaction resource of gateway, here is more machine-to-machine communication
    - `/v1/payment` is in the controller path to facilitate incoming new non-backward compatible API, gateway can implement new API in the same controller, without impact. It is more tangible this practice when the API interface is generated via external yaml file, and contractual with external client.
- **`PaymentBom`** is the single domain model that crosses layer boundaries. Each adapter translates to/from its own local model at the boundary using **MapStruct** mappers (detailed mappings on the section Model below).
- **Outbound ports** (`IBankGateway`, `IPaymentPersistence`) are defined in `core/` so the core never imports from adapters.
- **Repository pattern** is kept and it is almost seamless to switch to real Database later (with `PaymentEntity` class likely backed by ORM like Hibernate). I just add a lightweight `PaymentPersistence` on top to translate from core `PaymentBom` to/from `PaymentEntity`, which makes sense to filter fields not relevant to the storage such as CVV, and also decouple the storage evolution from other layers
    - The sample code uses in-memory HashMap => I changed to ConcurrencyHashMap for thread-safetiness
- **Tracing** with opentelemetry is enabled in any transaction, an `OTLP_ENDPOINT` server variable is enforced so that any compatible collector can build the tracing of the traffic, which is crucial for investigation
- **CVV** is never persisted (`PaymentEntityMapper` ignores it), compliant with PCIDSS. `MaskingUtils` masks card number and CVV in all log-facing `toString()` methods.
- **Card number storage — only last four digits are persisted** (`PaymentEntityMapper.extractLastFour` truncates the full PAN before writing to `PaymentEntity.cardNumberLastFour`). The full PAN exists only in memory during the request lifetime and is never written to the store. This is the minimal approach that satisfies current product requirements (the API only returns `cardNumberLastFour`).
  - **If the business ever needs the full PAN at rest** (e.g. for recurring payments, etc), the correct PCIDSS-compliant approach is:
    1. Encrypt the PAN (or only sensitive part of PAN without last 4, so that attacker will not have full card even with compromised encryption) with a **Data Encryption Key (DEK)** using a strong symmetric cipher (AES-256-GCM).
    2. Wrap / protect the DEK with a **Key Encryption Key (KEK)** stored outside the application — ideally in a **Hardware Security Module (HSM)** or a managed KMS (AWS KMS, Azure Key Vault). The application never sees the KEK in plaintext; it calls the KMS API to unwrap the DEK on demand.
    3. Store only the **ciphertext** of the PAN in the database. The column should be clearly named (e.g. `encrypted_card_number`) to signal its sensitivity.
- **Error Response** : I often see a more structured error with `code` and `detail`, however I keep the current response with only field `message` for simplicity. Instead, I invest on the principal goal of conveying meaningful, useful hints to client without revealing sensitive data:
    - E.g. if the `card number` violates the length constraint, the hint message is returned `Rejected Bad request - Card number must be 14-19 numeric characters`. This message error is returned systematically thanks to automated validating annotations of `jarkarta.*` in `PostPaymentRequest` class
- **`PaymentStatus.REJECTED`** is reserved for requests rejected before reaching the bank (invalid card, expired date). These cases invoke `BAD REQUEST` error then we should not use succesful `PaymentResponse` class in return, but dedicated error message. Therefore I do not use this enum status, instead an error detail is returned in `ErrorResponse` with sufficient hints and no sensitive information exposed. I suppose this would help client to resolve the issue.


### For future extensibility
- If time permits or business requirement evolves, I would like to add features:
  - In error case, beside having the meaningful yet security-wise message to client, we can enable the traceId (already implemented) to the response header, e.g. `X-Trace-Id`. This will help customer when reaching back to us for more details, especially in 500/502 error, whose technical details cannot be exposed in the message
  - Current code base is using in-memory HashMap only, so I do not invest much on error handling in persistence retrieval and saving. When we move to `real database`, and the logic evolves to have update as well, I will put `more safeguard` to catch up error around the persistence and consider locking mechanism to defense in case of concurrent look and update
  - The `bank API` seems not providing `idempotency key` yet, which is crucial in financial system. When the apiprovider (e.g. Bank for now) supports idempotency, the gateway can put in place the `retry mechanism` without worrying of double charge
  - In `gateway` side, the nice immediate feature is to implement the `idempotency key` via header. So that if merchant sends twice the same key, and Gateway already implemented this transaction, it can return immediately result to client without sending to bank, saving up response time and reducing risk of unexpected double charge 
  - Project is using widely synchronous calls, when time allows, I'd like to switch to use reactive asynchronous (e.g. Reactor) to obtain more efficient I/O performance

---

## 4. Model & Field Mapping

Shows every DTO / entity class, their fields, and how they map to/from the central `PaymentBom` domain model.

```mermaid
classDiagram
    direction LR

    class PostPaymentRequest {
        +String cardNumber
        +Integer expiryMonth
        +Integer expiryYear
        +String currency
        +Integer amount
        +String cvv
    }

    class PaymentBom {
        +UUID id
        +String cardNumber
        +String cvv
        +Integer expiryMonth
        +Integer expiryYear
        +String currency
        +Integer amount
        +PaymentStatus status
        +String authorizationCode
    }

    class PaymentResponse {
        +UUID id
        +PaymentStatus status
        +String cardNumberLastFour
        +int expiryMonth
        +int expiryYear
        +String currency
        +int amount
    }

    class PaymentEntity {
        +UUID id
        +String cardNumberLastFour
        +Integer expiryMonth
        +Integer expiryYear
        +String currency
        +Integer amount
        +PaymentStatus status
        +String authorizationCode
    }

    class BankRequest {
        +String cardNumber
        +String expiryDate
        +String cvv
        +String currency
        +int amount
    }

    class BankResponse {
        +boolean authorized
        +String authorizationCode
    }

    PostPaymentRequest --> PaymentBom : PaymentGatewayControllerMapper.toPaymentBom()<br>❌ id, status, authorizationCode ignored
    PaymentBom --> PaymentResponse : PaymentGatewayControllerMapper.toPaymentResponse()<br>cardNumber → cardNumberLastFour<br>❌ cvv, authorizationCode not exposed
    PaymentBom --> PaymentEntity : PaymentEntityMapper.toPaymentEntity()<br>cardNumber → cardNumberLastFour (last 4 only)<br>❌ cvv never stored
    PaymentEntity --> PaymentBom : PaymentEntityMapper.toPaymentBom()<br>cardNumberLastFour → cardNumber
    PaymentBom --> BankRequest : BankGatewayMapper.toBankRequest()<br>expiryMonth+Year → expiryDate (MM/YYYY)
    BankResponse --> PaymentBom : BankGatewayMapper.enrichFromBankResponse()<br>authorized → status<br>authorizationCode → authorizationCode
```

> **Legend:**  `❌ field` = field is intentionally dropped / not mapped at this boundary

---

## 5. Data Flow

```mermaid
flowchart TD
    Client(["Client (curl / app)"])
    Controller["PaymentGatewayController\n(controller layer)"]
    Validator["PostPaymentRequestValidator\n+ Bean Validation (@Valid)"]
    Service["PaymentGatewayService\n(core layer)"]
    BankAdapter["BankService\n(apiprovider adapter)"]
    BankSim(["Bank Simulator\n(Mountebank :8080)"])
    RepoAdapter["PaymentPersistence\n(repository adapter)"]
    Store[("In-Memory Store\nConcurrentHashMap")]

    Client -->|"HTTP POST /api/v1/payment\nJSON body"| Controller
    Controller -->|"PostPaymentRequest"| Validator
    Validator -->|"validated"| Controller
    Controller -->|"PaymentBom\n(mapped via MapStruct)"| Service
    Service -->|"PaymentBom"| BankAdapter
    BankAdapter -->|"BankRequest\n(HTTP POST /payments)"| BankSim
    BankSim -->|"BankResponse\n{authorized, authorization_code}"| BankAdapter
    BankAdapter -->|"enriched PaymentBom\n(status + authCode set)"| Service
    Service -->|"PaymentBom (with UUID)"| RepoAdapter
    RepoAdapter -->|"PaymentEntity"| Store
    Service -->|"PaymentBom"| Controller
    Controller -->|"HTTP 201\nPaymentResponse JSON"| Client

    style Core fill:#e8f4fd,stroke:#2196F3
    style BankSim fill:#fff3e0,stroke:#FF9800
    style Store fill:#f3e5f5,stroke:#9C27B0
```

---

## 6. API Flows

### POST /api/v1/payment

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant CT as PaymentGatewayController
    participant V as PostPaymentRequestValidator
    participant S as PaymentGatewayService
    participant B as BankService (IBankGateway)
    participant BS as Bank Simulator
    participant R as PaymentPersistence (IPaymentPersistence)

    C->>CT: POST /api/v1/payment {card, expiry, currency, amount, cvv}
    CT->>CT: Bean Validation (@Valid) — format/nulls checks
    CT->>V: validate(request) — expiry in future? currency ISO-4217?
    alt Invalid request
        V-->>CT: throws InvalidRequestException
        CT-->>C: 400 Bad Request {message}
    end
    CT->>CT: controllerMapper.toPaymentBom(request)
    CT->>S: processPayment(PaymentBom)
    S->>B: processPayment(PaymentBom)
    B->>B: bankGatewayMapper.toBankRequest(bom)
    B->>BS: POST /payments {card_number, expiry_date, cvv, currency, amount}
    alt Bank unreachable / error
        BS-->>B: error / timeout
        B-->>S: throws BankAdapterException
        S-->>CT: BankAdapterException propagates
        CT-->>C: 502 Bad Gateway
    end
    BS-->>B: 200 {authorized: true/false, authorization_code}
    B->>B: bankGatewayMapper.enrichFromBankResponse(bom, response)
    B-->>S: enriched PaymentBom (status + authCode)
    S->>S: bom.setId(UUID.randomUUID())
    S->>R: add(PaymentBom)
    R->>R: paymentEntityMapper.toPaymentEntity(bom) — CVV dropped, last four extracted
    R-->>S: saved
    S-->>CT: PaymentBom (id, status, cardNumber, ...)
    CT->>CT: controllerMapper.toPaymentResponse(bom) — extracts last4 from full PAN (POST path)
    CT-->>C: 201 Created {id, status, cardNumberLastFour, expiry, currency, amount}
```

---

### GET /api/v1/payment/{paymentId}

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant CT as PaymentGatewayController
    participant S as PaymentGatewayService
    participant R as PaymentPersistence (IPaymentPersistence)

    C->>CT: GET /api/v1/payment/{paymentId}
    CT->>CT: Spring converts path param → UUID
    alt Malformed UUID
        CT-->>C: 400 Bad Request {message: "Invalid value for paymentId"}
    end
    CT->>S: getPaymentById(UUID)
    S->>R: get(UUID)
    alt Not found
        R-->>S: Optional.empty()
        S-->>CT: throws PaymentNotFoundException
        CT-->>C: 404 Not Found {message: "Payment ID not found"}
    end
    R-->>S: Optional<PaymentBom> (bom.cardNumber = last four digits from persistence)
    S-->>CT: PaymentBom
    CT->>CT: controllerMapper.toPaymentResponse(bom)
    Note over CT: extractLastFour(bom.cardNumber)
    Note over CT: bom.cardNumber is already 4 chars — extractLastFour returns it unchanged
    alt Data-integrity violation: cardNumber null or shorter than 4 digits
        CT-->>CT: throws InvalidCardNumberException
        CT-->>C: 500 Internal Server Error
    end
    CT-->>C: 200 OK {id, status, cardNumberLastFour, expiry, currency, amount}
```
---

## 7. Observability & Tracing

### Libraries

| Library | Role |
|---------|------|
| `micrometer-tracing-bridge-otel` | Bridges Micrometer's tracing API to the OpenTelemetry SDK |
| `opentelemetry-exporter-otlp` | Exports spans via OTLP (gRPC/HTTP) to any compatible collector (Jaeger, Tempo, Grafana Cloud, …) |
| `spring-boot-starter-actuator` | Exposes `/actuator/health` and enables Spring Boot's auto-configuration for Micrometer |

### How it works

Every inbound HTTP request automatically gets a **trace ID** and **span ID** injected by Spring Boot's auto-configured `ObservationFilter`. These IDs are propagated via MDC so they appear in every log line:

```
14:32:01 [4bf92f3577b34da6a3ce929d0e0e4736/00f067aa0ba902b7] INFO  PaymentGatewayController - Requesting to process payment: ...
```

At the end of each request, the completed span is exported to the configured OTLP endpoint for ingestion by a tracing backend.

### Configuration

| Property | Env var | Default | Description |
|----------|---------|---------|-------------|
| `management.tracing.sampling.probability` | `TRACING_SAMPLING` | `1.0` | Fraction of requests to sample (1.0 = 100 %, lower in high-traffic prod) |
| `management.otlp.tracing.endpoint` | `OTLP_ENDPOINT` | *(required)* | OTLP HTTP endpoint, e.g. `http://otel-collector:4318/v1/traces` |
| `spring.application.name` | — | `payment-gateway` | Service name that appears in trace UIs |

### Local dev behaviour

The `logback-spring.xml` silences `io.opentelemetry.exporter` logs under the `localdev` Spring profile. This suppresses noisy connection-refused errors when no collector is running locally. In all other profiles (staging, production) these errors remain visible so misconfiguration is caught early.

### For next step: Connecting to a collector locally (not yet added)

Add a Jaeger or OpenTelemetry Collector service to `docker-compose.yml` and point `OTLP_ENDPOINT` at it:

```yaml
  jaeger:
    image: jaegertracing/all-in-one:1.57
    ports:
      - "16686:16686"   # Jaeger UI
      - "4318:4318"     # OTLP HTTP receiver
```

Then set in the `payment_gateway` service environment:
```yaml
      OTLP_ENDPOINT: http://jaeger:4318/v1/traces
```

Open **http://localhost:16686** to explore traces.

---

## 8. Production Configuration

All configurable settings (sensitive and enviroment-specific parameters) are supplied via **environment variables**. There are no hard-coded defaults for required properties — the application fails fast on startup if they are missing.

### Required (no default — must be set)

| Environment variable | Example value | Description |
|----------------------|---------------|-------------|
| `BANK_BASE_URL` | `https://bank.internal/api` | Base URL of the acquiring bank API |
| `OTLP_ENDPOINT` | `http://otel-collector:4318/v1/traces` | OTLP HTTP endpoint for trace export |

### Optional (defaults provided)

| Environment variable | Default | Description |
|----------------------|---------|-------------|
| `SERVER_PORT` | `8090` | HTTP port the gateway listens on |
| `BANK_CONNECT_TIMEOUT_MS` | `3000` | TCP connect timeout to the bank (ms) |
| `BANK_READ_TIMEOUT_MS` | `5000` | Read timeout waiting for bank response (ms) |
| `TRACING_SAMPLING` | `1.0` | Fraction of requests sampled (reduce to e.g. `0.1` under high load) |
| `SPRINGDOC_ENABLED` | `false` | Set to `true` to expose Swagger UI — **keep `false` in production** |
| `SPRING_PROFILES_ACTIVE` | `localdev` | Active Spring profile; set to corresponding phase like `prd` or `uat` in non-local envs |
> **Note:** if `SPRING_PROFILES_ACTIVE` is `localdev`, the noise when app unable to connect to `OTLP_ENDPOINT` will be suppressed, which is intentionally convenient in local development. However, it is recommended keeping this warning in real phases to not lose the alerting signal
### Minimal production docker run

```bash
docker run -d \
  -p 8090:8090 \
  -e BANK_BASE_URL=https://bank.internal/api \
  -e OTLP_ENDPOINT=http://otel-collector:4318/v1/traces \
  -e BANK_CONNECT_TIMEOUT_MS=2000 \
  -e BANK_READ_TIMEOUT_MS=4000 \
  -e TRACING_SAMPLING=0.1 \
  -e SPRING_PROFILES_ACTIVE=production \
  payment-gateway:latest
```

---

## 9. Test Pyramid
> **Note:** the current repository coverage is 100%

The project follows the Test Pyramid below
```
         ▲
        /E2E\          scripts/e2e_test.py
       /─────\         Full stack via docker-compose + real bank simulator
      /       \        - only smoke, most functionally relevant scenarios (authorized, declined, 400, 404, ...)
     /-----------\
    / Integration \    PaymentGatewayControllerIntegrationTest
   /───────────────\   @SpringBootTest + MockMvc — real Spring context
  /                 \  IBankGateway mocked, real service + repository + mapper wired
 /───────────────────\
/     Unit Tests      \ apiprovider/, controller/, core/, repository/ sub-packages
/─────────────────────\ Pure JUnit 5 + Mockito — no Spring context loaded
```

### Unit Tests — `src/test/.../unit_test/`

No Spring context. Fast, isolated. Each component is tested with all dependencies mocked via Mockito.

| Test class | What it covers |
|---|---|
| `PaymentGatewayServiceTest` | Core orchestration: found/not-found, bank auth/declined/unreachable |
| `PaymentGatewayControllerTest` | Controller routing, exception wrapping, mapper delegation |
| `PaymentGatewayControllerMapperTest` | MapStruct: `PostPaymentRequest → BOM`, `BOM → PaymentResponse`, last-four extraction |
| `PostPaymentRequestValidatorTest` | Expiry-date validation, ISO-4217 currency validation |
| `BankServiceTest` | HTTP adapter: request building, response enrichment, error wrapping |
| `BankGatewayMapperTest` | MapStruct: BOM → `BankRequest` (expiry formatting), `BankResponse → BOM` (status mapping) |
| `PaymentEntityMapperTest` | MapStruct: `PaymentBom ↔ PaymentEntity`, CVV never mapped to entity, last four digits extracted on persist, `InvalidCardNumberException` on invalid card |
| `MaskingUtilsTest` | `extractLastFour` (valid, 4-char, null, short), card-number masking, CVV masking, null/short edge cases |

### Integration Tests — `src/test/.../integration_test/`

`@SpringBootTest` loads the full application context. `IBankGateway` is replaced with a Mockito `@MockBean` (no real HTTP calls). Tests exercise the full controller → service → repository call chain.

| Test class | What it covers |
|---|---|
| `PaymentGatewayControllerIntegrationTest` | Authorized / declined / bad-card-number / 404-not-found flows end-to-end through the real Spring stack |

Coverage is enforced at build time: **≥ 95% line coverage and ≥ 95% method coverage** (JaCoCo). The check runs as part of `./gradlew build`.

### E2E Tests — `scripts/e2e_test.py`

Run against a live `docker-compose` stack (real bank simulator). No mocks.

| Scenario | Expected |
|---|---|
| POST with card ending in odd digit | `201 Authorized` |
| GET the authorized payment | `200` with matching fields |
| POST with card ending in even digit | `201 Declined` |
| GET the declined payment | `200` with `Declined` status |
| POST with card number too short (4 digits) | `400 Bad Request` |
| GET non-existent UUID | `404 Not Found` |

**Bank simulator rules (Mountebank):**
- Card number ending in **odd digit** (1,3,5,7,9) → `authorized: true`
- Card number ending in **even digit** (0,2,4,6,8) → `authorized: false`
- Missing required fields → `400` from simulator

---

## 10. Example cURL Commands

> Assumes the gateway is running on `http://localhost:8090`.

### POST — Process a payment (authorized)

```bash
curl -s -X POST http://localhost:8090/api/v1/payment \
  -H "Content-Type: application/json" \
  -d '{
    "card_number": "2222405343248877",
    "expiry_month": 4,
    "expiry_year": 2027,
    "currency": "GBP",
    "amount": 100,
    "cvv": "123"
  }' | jq .
```

Expected response (`201 Created`):
```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "status": "Authorized",
  "cardNumberLastFour": "8877",
  "expiryMonth": 4,
  "expiryYear": 2027,
  "currency": "GBP",
  "amount": 100
}
```

### POST — Process a payment (declined)

```bash
curl -s -X POST http://localhost:8090/api/v1/payment \
  -H "Content-Type: application/json" \
  -d '{
    "card_number": "2222405343248878",
    "expiry_month": 4,
    "expiry_year": 2027,
    "currency": "GBP",
    "amount": 50,
    "cvv": "456"
  }' | jq .
```

Expected response (`201 Created`):
```json
{
  "id": "...",
  "status": "Declined",
  "cardNumberLastFour": "8878",
  "expiryMonth": 4,
  "expiryYear": 2027,
  "currency": "GBP",
  "amount": 50
}
```

### GET — Retrieve a payment by ID

```bash
curl -s http://localhost:8090/api/v1/payment/<PAYMENT_ID> | jq .
```

Replace `<PAYMENT_ID>` with the `id` returned from the POST.

### GET — 404 example

```bash
curl -s -o /dev/null -w "%{http_code}" \
  http://localhost:8090/api/v1/payment/00000000-0000-0000-0000-000000000000
# → 404
```

### POST — 400 validation error (card too short)

```bash
curl -s -X POST http://localhost:8090/api/v1/payment \
  -H "Content-Type: application/json" \
  -d '{
    "card_number": "1234",
    "expiry_month": 4,
    "expiry_year": 2027,
    "currency": "GBP",
    "amount": 100,
    "cvv": "123"
  }' | jq .
# → 400 Bad Request
```

### POST — 400 validation error (expired card)

```bash
curl -s -X POST http://localhost:8090/api/v1/payment \
  -H "Content-Type: application/json" \
  -d '{
    "card_number": "2222405343248877",
    "expiry_month": 1,
    "expiry_year": 2020,
    "currency": "GBP",
    "amount": 100,
    "cvv": "123"
  }' | jq .
# → 400 Bad Request: "Card expiry 1/2020 must be in the future"
```

### Health check

```bash
curl -s http://localhost:8090/actuator/health | jq .
# → {"status":"UP"}
```
