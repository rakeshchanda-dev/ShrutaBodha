# ShrutaBodha: Decisions Log

Format: date, decision, why, alternatives, revisit when.

## D1. Start from scratch with a revised stack (2026-11-21)
- **Decision:** Rebuild ShrutaBodha from scratch, keeping the blueprint's idea but adjusting the stack and build order.
- **Why:** The blueprint has many moving parts (Spring Boot, Python worker, FastAPI, RabbitMQ, Postgres + pgvector, LocalStack, Ollama, React). Starting with all of them would mean weeks of infrastructure before real Spring Boot practice.
- **Revisit when:** a phase feels too slow or too fast.

## D2. Local first, Codespaces as fallback (2026-11-21)
- **Decision:** Develop on the laptop. Move a piece to GitHub Codespaces only if the laptop struggles.
- **Why:** The laptop (i5-1135G7, 8 GB RAM) can handle one thing at a time. Codespaces free hours are limited (about 60 hours a month on 2 cores).
- **Alternatives:** Codespaces only; a rented cloud VM.
- **Revisit when:** Docker or Spring Boot freezes the laptop, or Whisper jobs block everything else.

## D3. Docker memory cap (2026-11-21)
- **Decision:** Cap WSL2 memory at 2 GB through `.wslconfig`.
- **Why:** Docker Desktop's VM can otherwise take most of the 8 GB.

## D4. Modular monolith first (2026-11-21)
- **Decision:** One Spring Boot app with clear modules. Split into services only if there is a reason.
- **Why:** Splitting too early is a common beginner mistake and costs memory and time.
- **Revisit when:** the domain boundaries are clear and messaging is in place.

## D5. Local, free AI components behind interfaces (2026-11-21)
- **Decision:** faster-whisper (small model), MiniLM embeddings and an Ollama small model, all local. Each behind an interface (`TranscriptionProvider`, `EmbeddingProvider`, `LlmClient`).
- **Why:** Whisper and MiniLM are free to run. Ollama avoids API costs. Interfaces give Strategy and Dependency Inversion practice and make swapping easy.
- **Trade-off:** Without a GPU, transcription is slow and the small LLM gives modest answers.
- **Revisit when:** answer quality needs improving, or deployment to a free cloud tier needs a hosted LLM.

## D6. Storage behind an interface (2026-11-21)
- **Decision:** Local disk first behind `StorageService`, MinIO (S3-compatible) later.
- **Why:** Simpler than LocalStack, and a good Strategy example.
- **Note (2026-12-16):** storing videos in Postgres as `bytea` was considered and rejected: the whole value lands in the Java heap as one `byte[]`, 1 GB limit per value, TOAST splits it into ~2 KB pieces, backups and replicas would carry every video (petabytes at 10M videos), and no byte-range reads for streaming. See CONCEPT_NOTES §1.

## D7. RabbitMQ after the core (2026-11-21)
- **Decision:** Build upload, status and a stub worker first, add RabbitMQ in phase 5.
- **Why:** Learn the flow first, then messaging as a separate interview topic.

## D8. Testing and performance testing later (2026-11-21)
- **Decision:** Unit tests (JUnit 5, Mockito, JaCoCo) from the start. Integration tests (Testcontainers) and load testing come in phase 11, after deployment to a free cloud tier.
- **Why:** Keeps early phases light on the laptop.
- **Note:** Free tiers are small, so results show relative bottlenecks, not production numbers.
- **Update (2026-11-29):** unit tests now start in Phase 1 and come with every feature (D16). Phase 4 becomes a testing deep dive.
- **Update (2026-12-22):** Testcontainers brought forward to Phase 2 for repository and context tests (D20). Phase 11 keeps load testing and broader end-to-end integration tests.

## D9. Java 21 (2026-11-21)
- **Decision:** Use JDK 21 for the project. JDK 17 can stay installed.
- **Why:** LTS, and useful for interviews (records, virtual threads, pattern matching, sealed classes).
- **Note:** Java 25 (newer LTS, recommended by Spring Boot 4) was considered on 2026-11-21. Stayed on 21 since it was already installed and fully supported. Installed build: Microsoft Build of OpenJDK 21.0.13.
- **Revisit when:** a feature or library needs 25.

## D10. Spring Security and JWT added (2026-11-21)
- **Decision:** Add Spring Security with JWT in phase 8, even though the blueprint marked auth out of scope.
- **Why:** It is a common interview topic.

## D11. Claude workflow (2026-11-21)
- **Decision:** One Claude Project ("ShrutaBodha") holding these three files. One chat per topic.
- **Why:** Chats inside a project do not see each other. Only the instructions and files carry across, so these files are the project's memory.

## D12. IntelliJ IDEA for the Java backend (2026-11-21)
- **Decision:** Use IntelliJ IDEA (free edition) for `backend/`. Keep VS Code for Python, Docker Compose, config files and the frontend.
- **Why:** IntelliJ is the stronger Java IDE (refactoring, inspections, debugging) and the industry standard for Java teams.
- **Trade-off:** Uses more RAM than VS Code. Deep Spring tooling is in the paid Ultimate edition, which this project does not need.
- **Alternatives:** VS Code with the Java and Spring extensions for everything.
- **Rule:** Avoid running IntelliJ and VS Code with the Java extension at the same time on the 8 GB laptop.
- **Revisit when:** the laptop struggles for memory.

## D13. Postgres on host port 5434, app user `shrutauser` (2026-11-22, port changed 2026-11-24)
- **Decision:** Publish the Docker Postgres on host port 5434 (container stays 5432). Database `shrutadb`, user `shrutauser`.
- **Host:** the app connects to `127.0.0.1` (`POSTGRES_HOST=127.0.0.1`). Explicit IPv4 avoids any `localhost` → IPv6 `::1` ambiguity on Windows, where `wslrelay.exe` also listens on `[::1]:<port>` for Docker's ports.
- **History (2026-11-24):** First app run failed with "password authentication failed". We first suspected `wslrelay.exe` on `[::1]` (seen in `netstat`), moved 5433 → 5434 and switched to `127.0.0.1`, but it still failed. The Postgres container log proved the login *was* reaching our container, so Spring was sending the wrong password. **Real root cause:** IntelliJ's temporary run config used the repo root as working directory, so `optional:file:../.env` pointed to `C:\projects\.env` (missing), was silently skipped, and the unresolved `${POSTGRES_PASSWORD}` was sent literally. **Fix:** `spring.config.import: optional:file:.env[.properties],optional:file:../.env[.properties]` so `.env` is found from either folder. Port 5434 and `127.0.0.1` kept (harmless, explicit).
- **Why:** Avoids clashing with a natively installed Postgres on 5432. A project-specific user name makes it obvious which server you're connected to.
- **Note:** In the official Postgres image, `POSTGRES_USER` is created as a superuser, so `shrutauser` can run `CREATE EXTENSION vector`. Fine for local dev.
- **Revisit when:** deploying. Then split into a migration/owner user (used by Flyway) and a least-privilege runtime user for the app.

## D14. Flyway owns the schema; migrations editable until first deployment (2026-11-23)
- **Decision:** All schema changes go through Flyway migrations. Hibernate runs with `ddl-auto: validate`. Until the first deployment, migrations may be edited and the local DB reset with `docker compose down -v`. From the first deployed or shared database on, applied migrations are frozen and every change goes in a new file.
- **Why:** Avoids piling up tiny `ALTER` migrations while the schema is still being designed, while keeping the production-grade habit (immutable migrations) once it matters.
- **Alternatives:** `ddl-auto: update` during development (rejected: hides what changed and builds bad habits); strict immutability from day one (rejected: needless churn while learning).
- **Revisit when:** the first deployment happens (switch to strict mode).

## D15. Interview prep file (2026-11-23)
- **Decision:** Keep one revision file, `docs/INTERVIEW_PREP.md`, in the repo, organised by topic. Add Q&As whenever a topic with an interview angle comes up (rule in PROJECT_NOTES.md section 8a).
- **Why:** Turns everything learned while building into revision material in one place.

## D16. Tests written alongside every feature (2026-11-29)
- **Decision:** From Phase 1 on, each feature is built together with its unit tests. "Done" means code + tests + a green `mvnw test`. Phase 4 changes from "write unit tests" to a testing deep dive (JaCoCo threshold, parameterized tests, test data builders). Rule details in PROJECT_NOTES.md section 8c.
- **Why:** Learning unit testing is a goal in its own right. Tests written right after the code are easier to write, catch mistakes while the design is still cheap to change, and push towards testable design (constructor injection, small classes, interfaces), which supports the LLD goals. Tests saved for a later phase tend to be shallow and written to match whatever the code already does.
- **Alternatives:** a separate testing phase (the original plan: tests come late and the code may be hard to test by then); strict TDD, test first (good practice, but slower while Spring itself is still new; can be tried per feature).
- **Note:** Spring Boot 4 ships JUnit 6. The programming model is the same as JUnit 5 (Jupiter API).
- **Revisit when:** tests slow the laptop noticeably (move slow ones to a separate Maven profile).

## D17. Package by feature (2026-12-08)
- **Decision:** Organise backend code by feature, not by layer. Each feature gets one package under `com.shrutabodha.backend` holding its controller, service, repository, entity and DTOs (e.g. `video/`, `transcript/`, `chat/`). Shared code (global exception handling, config) goes in `common/`.
- **Why:** A change to one feature stays in one folder. Classes used only inside a feature can be package-private, so other features can't depend on its internals. Folders stay small as the app grows, and it matches the modular-monolith plan (D4): a feature package is the natural unit to extract later.
- **Alternatives:** package by layer (`controller/`, `service/`, `repository/`, `entity/`): familiar from tutorials and fine for tiny apps, but one feature is spread over many folders and every class must be `public`.
- **Note:** `PingController` (in `ping/`) already follows this.
- **Revisit when:** a feature package grows too big (split it into sub-packages, e.g. `video/upload/`).

## D18. Primary keys are UUID v7, generated by Hibernate (2026-12-18)
- **Decision:** Entity IDs are `UUID`s generated in the application with `@Id @UuidGenerator(style = UuidGenerator.Style.VERSION_7)` (Hibernate 7, `org.hibernate.annotations.UuidGenerator`). Columns are Postgres `UUID` with no database default. First used on `Video`.
- **Why:** IDs appear in URLs, so sequential numbers would be guessable. UUIDs can be generated anywhere without asking the database (useful for the Python worker and if data is ever sharded), and Hibernate knows the ID before the `INSERT`, so inserts can be batched. v7 starts with a millisecond timestamp, so new IDs are roughly increasing: inserts go to the end of the B-tree index like a sequence, instead of random pages as with v4. That keeps insert speed and index size healthy at billions of rows (e.g. chunks).
- **Alternatives:** `GenerationType.UUID` (random v4: same API, but random index inserts at scale); `BIGINT IDENTITY` (8 bytes and compact, but guessable, a single-sequence bottleneck, clashes when sharding, no insert batching); Snowflake-style 64-bit IDs (time-ordered and compact, but need a coordinating generator service); DB-side `DEFAULT uuidv7()` (only built in from Postgres 18; we run 17).
- **Trade-off:** 16 bytes instead of 8 per key and per foreign key (~16 GB extra at 2 billion chunk rows, under 1% next to each 1.5 KB embedding). A v7 ID reveals its creation time (acceptable here).
- **Rule:** never assign the ID manually; leave it `null` until `persist` (otherwise Spring Data's `save()` calls `merge` and runs an extra `SELECT`).

## D19. Concept notes file, linked from interview prep (2026-12-18)
- **Decision:** Keep detailed concept explanations in `CONCEPT_NOTES.md` (next to `INTERVIEW_PREP.md` in `docs/` and in the Claude Project). Each note follows: what it is → why → how it works → in this project → at scale → common mistakes. Interview answers stay short and link to the matching note with 📖. Rule in PROJECT_NOTES.md section 8d.
- **Why:** Interview answers have to be short enough to say out loud, but learning needs the full reasoning. Linking the two lets revision jump straight to the deep explanation without bloating the Q&A file.
- **Started with:** TOAST, persistence context, Hibernate proxies and lazy loading.

## D20. Testcontainers for database tests, from Phase 2 (2026-12-22)
- **Decision:** Tests that need a database (`@DataJpaTest` repository tests, `contextLoads()`) run against a throwaway Postgres started by Testcontainers from the same `pgvector/pgvector:pg17` image, wired with `@ServiceConnection` through a shared `TestcontainersConfiguration`. Resolves the open question in PROJECT_NOTES 8c.
- **Why:** Real engine and extensions (V1 needs pgvector), a fresh empty database on every run, no dependence on `docker compose up` or the state of the dev database, and the same setup works in CI (Phase 10). It's the industry-standard approach and an interview topic.
- **Alternatives:** H2 (rejected: no pgvector, different dialect); `@DataJpaTest` against the local Docker Postgres (simpler, but shares dev data, needs manual setup, not CI-ready).
- **Trade-off:** Docker Desktop must be running for `mvnw test`; ~5–10 s container start per test run; ~150 MB RAM while tests run.
- **Note (2026-12-24):** checked in Spring Boot's source: `@AutoConfigureTestDatabase` defaults to `Replace.NON_TEST`, which already keeps a `@ServiceConnection` container. `replace = NONE` on `VideoRepositoryTest` is therefore optional; kept for clarity.
