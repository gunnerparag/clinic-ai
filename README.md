# clinic-ai: medical-literature RAG assistant + appointment booking

Spring Boot 3.5 / Spring AI 1.0.x / Ollama / Postgres + pgvector.
Staff upload medical journals (PDF or allow-listed URL), a curator approves them, and patients chat to get
**cited, literature-grounded health information** and to **book appointments**. It is an information and triage
assistant that routes people to clinicians. It does not diagnose or prescribe.

> Status: reference implementation. It has NOT been clinically validated and has not been compiled or run in the
> environment that generated it. Read "Before real patients" at the bottom.

## Run it

```bash
docker compose up -d                       # Postgres+pgvector and Ollama
docker exec -it $(docker compose ps -q ollama) ollama pull llama3.1
docker exec -it $(docker compose ps -q ollama) ollama pull nomic-embed-text
mvn spring-boot:run
```
(`spring.ai.ollama.init.pull-model-strategy=when_missing` will also pull models on startup, which can be slow.)

Demo users (HTTP Basic, password `change-me`): `patient1`, `patient2`, `admin`.

## Try it

```bash
# 1. Curator uploads a journal PDF, reviews extracted text, approves it
curl -u admin:change-me -F file=@guideline.pdf -F title="Hypertension guideline" \
     -F studyType=Guideline -F year=2023 -F specialty=Cardiology localhost:8080/api/admin/knowledge/pdf
curl -u admin:change-me localhost:8080/api/admin/knowledge/1            # status PENDING_REVIEW + text preview
curl -u admin:change-me -X POST localhost:8080/api/admin/knowledge/1/approve   # embeds -> ACTIVE

# 2. Patient asks a question (cited answer) and books
curl -u patient1:change-me -H 'Content-Type: application/json' \
     -d '{"sessionId":"s1","message":"What lifestyle changes help lower blood pressure?"}' localhost:8080/api/chat
curl -u patient1:change-me -H 'Content-Type: application/json' \
     -d '{"sessionId":"s1","message":"Book me with cardiology tomorrow. Name: Asha K, phone 9876543210"}' localhost:8080/api/chat

# 3. The patient (not the model) confirms
curl -u patient1:change-me localhost:8080/api/proposals
curl -u patient1:change-me -X POST 'localhost:8080/api/proposals/<token>/confirm?shareTriage=false'
```

## Where each control lives

| Concern | Enforced in | Not left to the prompt |
|---|---|---|
| Emergencies / self-harm | `EmergencyDetector` (regex, before the LLM); model-assessed EMERGENCY forces the same message | yes |
| Whose appointments | `ToolContext` userId from the authenticated session; ownership in repository query | yes |
| Booking confirmation | Tool only creates a `BookingProposal`; `POST /api/proposals/{token}/confirm` books | yes |
| Double booking | Slot row lock (`PESSIMISTIC_WRITE`) + `@Version` + unique `(provider, start_time)` | yes |
| Citations | `OutputGuard` rejects `[S..]` tags not retrieved this turn | yes |
| No dosing / diagnosis phrases | `OutputGuard` phrase blocks (+ system prompt) | partly |
| Source quality | Curator review, `status`, retire flow, section-aware chunking, references dropped | yes |
| SSRF on URL ingest | host allowlist, private-IP rejection, no redirects, size/time limits | yes |
| Chat data | JDBC memory with TTL purge, hashed conversation ids, audit log stores metadata only | yes |

## Layout

```
config/       properties, security, AI wiring, seeder
domain/ repo/ JPA entities and repositories
appointments/ booking rules, proposals, triage, notifications (stub)
safety/       emergency detector, input/output guards, rate limiter, audit
tools/        @Tool classes (thin wrappers)
knowledge/    PDF/URL extraction, section splitter, ingestion, hybrid search
chat/         ChatService (orchestration), controllers, retention job
admin/        curator + audit endpoints
```

## Known limits / next steps

- Spring AI APIs move between releases; if something does not compile, check the reference docs for your version.
- Retrieval is vector + full-text with rank fusion; add a cross-encoder reranker if precision is low.
- Small local models hallucinate and follow instructions unevenly. Use the largest you can host and keep chunks few and short.
- Emergency rules are English-only and high-recall; extend to the languages your patients use.
- Demo auth is in-memory Basic auth; use OIDC/JWT. Replace `ddl-auto: update` with Flyway migrations.
- Notifications are log stubs. Slot seeding is demo-only; add an admin API or a schedule importer.
- Rate limiting is per instance; use Redis if you scale out.

## Before real patients

1. Clinical lead reviews and localizes: emergency rules/messages, the system prompt, the disclaimer, triage categories.
2. Build a clinician-reviewed eval set (typical, ambiguous, red-flag, adversarial, out-of-corpus questions) and track
   retrieval recall, citation accuracy, red-flag recall, and refusal correctness on every model/prompt/KB change.
3. Check licensing for every ingested journal, and your jurisdiction's rules for health data and for software that
   gives medical information (privacy law, medical-device/clinical-decision-support regulation).
4. Encrypt data at rest and in transit, restrict access to the audit log and chat tables, document retention.
