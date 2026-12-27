# ShrutaBodha: Progress

Last updated: 2026-12-26

## Current phase
Phase 2: steps 2.1 to 2.5 done (2.5 on 2026-12-27, 13 tests in total, a real video uploaded through Postman). 2.6 done and committed (15 tests). 2.7 done on 2026-12-27 (18 tests): get by id, paged list, `/all` (remove before deployment). 2.8 is covered by the Postman checks. Next: RabbitMQ. Sprint plan below takes priority until 17 Jan.

## Start here (next chat)
1. Steps 2.1 and 2.2 are committed and pushed as `6818680` (checked 2026-12-24, real code included). Nothing to do.
2. Moved to the 28-31 Dec evenings (building comes first on 26-27 Dec): ask these step 2.2 interview questions one at a time and correct the answers:
   - What would `VideoRepositoryTest` stop proving without `saveAndFlush` and `clear()`, and why?
   - Why Testcontainers instead of H2, and what would break on H2 in this project?
   - With 200 developers and thousands of test runs a day, what goes wrong with one shared test database, how does a container per run fix it, and what does it cost?
3. Start RabbitMQ: explain why a queue and the basic terms first, then add RabbitMQ to `docker-compose.yml`. Briefly revisit the three 2.7 tests when the user is fresh (they were pasted while tired). Still open from 2.3: cleanup of a half-written file when `store` fails partway.
4. How the user wants to work (set 2026-12-26): the user types all code, Claude never edits code files. Go in small pieces: Claude shows one example, the user writes the next similar one, with less help each step. Explain code line by line in the order it runs. Tests in Arrange / Act / Assert, without lambdas or the Streams API. No wildcard imports. Whenever a design pattern is used, name it, say what problem it solves and how to say it in an interview, and include a `// Pattern: <name> - <why>` comment in the code given to the user. Explain every command (Docker, psql, Git, Maven, curl) piece by piece each time it is given, and explain code line by line, even if it was explained before: the user wants the repetition for revision. DTO names end in `DTO`.

**Revisit list (not fully clear yet; bring each back briefly when the code uses it, don't drill it):**
- Global exception handler: how an exception travels up from storage → service → controller → `GlobalExceptionHandler`. Revisit in Postman during 2.6, and with `VideoNotFoundException` (404) in 2.7.
- When a lower layer should catch an exception itself, and why `StorageException` gets a general 500 plus a log entry. Revisit with the RabbitMQ consumer, which has no controller above it.
- Checked and unchecked exceptions. Revisit whenever a `throws` or a wrapped exception appears.

Update this section at the end of every chat, so a new chat only needs "continue".

## Done
- [x] Reviewed the ChatGPT blueprint and agreed the revised plan (see PROJECT_NOTES.md)
- [x] Checked laptop specs (i5-1135G7, 8 GB RAM, no dedicated GPU)
- [x] Git installed
- [x] Docker Desktop installed
- [x] Java 17 installed
- [x] JDK 21 installed (Microsoft Build of OpenJDK 21.0.13) and active, JAVA_HOME set. Considered Java 25, stayed on 21 (D9 unchanged).
- [x] Chose IntelliJ IDEA for the Java backend, VS Code for the rest (D12)
- [x] IntelliJ IDEA installed, Project SDK set to 21
- [x] `.wslconfig` created (memory=2GB, processors=2, swap=2GB)
- [x] Docker Desktop: built-in Kubernetes disabled, old Kubernetes images cleaned up, engine running
- [x] Private GitHub repo `ShrutaBodha` created and cloned to `C:\projects\ShrutaBodha`
- [x] Spring Boot 4.2.0 project generated into `backend/` (Maven, Java 21, Web MVC, JPA, PostgreSQL, Validation, Flyway, Lombok)
- [x] Project opened in IntelliJ
- [x] `docs/INTERVIEW_PREP.md` created in the repo (D15)
- [x] Context files mirrored into repo `docs/` and INTERVIEW_PREP.md added to the Claude Project; both kept in sync (PROJECT_NOTES 8b)

## Sprint plan (set 2026-12-23): resume-worthy MVP by 3 Jan, interviews from 4 Jan, rest of the project by 17 Jan
Assumes full days on 25-27 Dec, 1-3 Jan, 9-10 Jan and the Sankranti break (assumed 15-17 Jan, to confirm), and about 2 hours on the other days. This order takes priority over the phase order until 17 Jan.

Shifted by one day on 2026-12-26 (no work done on 25 Dec). The 28-31 Dec buffer absorbs it, so the 3 Jan target stays.

- [x] **23-24 Dec (evenings):** step 2.2 (2.3 moved to 26 Dec)
- [ ] **Sat 26 Dec:** steps 2.3-2.8, upload and status APIs working with tests
- [ ] **Sun 27 Dec:** RabbitMQ producer, Python consumer, retries, dead-letter queue, duplicate handling
- [ ] **28-31 Dec (evenings):** FFmpeg, faster-whisper, transcript saved; then step 2.2 interview questions if time is left. README draft moves to 3 Jan, other interview prep to 4-8 Jan
- [ ] **Fri 1 Jan:** chunking, embeddings, pgvector retrieval
- [ ] **Sat 2 Jan:** FastAPI, LLM, Spring chat endpoint with sources
- [ ] **Sun 3 Jan:** one-page UI, GitHub Actions tests, README with diagram, demo video, resume bullets
- [ ] **4-8 Jan (evenings):** start applying, interview prep, no new features
- [ ] **Sat-Sun 9-10 Jan:** Spring Security with JWT, videos owned by users; first mock interview
- [ ] **11-14 Jan (evenings):** interview prep, fix weak spots from the mock
- [ ] **Sankranti break, 15-17 Jan:** deployment, small k6 load test with a findings note, final README and resume update. No new features after this.

Sprint mode (proposed): Claude writes config, DTOs, boilerplate and most of the Python; user writes the core logic. Tests cover the important paths. Notes and the revision page are updated as questions come up (PROJECT_NOTES 8a, changed 2026-12-26).

**Learning mode (user's choice, 2026-12-23):** Java, Spring Boot and system design are learned through the project, not as separate subjects. Only DSA is separate (cab and breaks at the office). Weekday mornings and evenings, plus weekends, go to the project with Java, Spring Boot, LLD and HLD in interview perspective. Each step: ~15 min concept → build → ~10 min of interview questions on that code, including "what changes at millions of users?". Q&As go into INTERVIEW_PREP.md.

| Step | Java / Spring | System design |
|---|---|---|
| 2.2-2.3 repository, storage | JPA, dependency injection, interfaces, Strategy | file storage vs database, ID choice |
| 2.4-2.8 upload API | transactions, streams/I-O, validation, exceptions | large uploads, consistency across two systems |
| RabbitMQ | records, thread pools, listener concurrency | queues, retries, idempotency, outbox |
| Transcription | enums, State pattern | scaling workers, backpressure |
| Vector search | SQL, indexes, query plans | indexing, partitioning, read scaling |
| Chat endpoint | HTTP clients, CompletableFuture, virtual threads | timeouts, circuit breaker, caching |
| JWT | security filter chain | stateless auth, rate limiting |
| Deployment | profiles, Actuator, JVM memory | load balancing, monitoring, bottlenecks |

LLD in the project: Strategy (storage, LLM client), State (video status), Template Method (processing pipeline), Factory/Builder (messages, DTOs), SOLID throughout.

Not covered by the project, for the January evenings: collections internals (HashMap), deeper concurrency, SQL query practice, other system design questions, classic LLD questions (parking lot, LRU cache, rate limiter). If behind, drop the UI first (demo through Swagger).

Optional, only if ahead: MinIO, JaCoCo deep dive.

## To do now
- [x] Maven project loaded in IntelliJ (backend/pom.xml → Add as Maven Project); run config working dir = backend
- [x] Root `.gitignore` (`.env`, `.idea/`, `*.iml`)
- [x] `docker-compose.yml` (repo root) with Postgres + pgvector (`pgvector/pgvector:pg17`), named volume, healthcheck
- [x] `.env` (git-ignored, POSTGRES_PORT=5434, user `shrutauser`) and `.env.example` (committed, placeholder password)
- [x] `application.properties` replaced with `application.yml` reading DB settings from env vars, `ddl-auto: validate`
- [x] First Flyway migration `V1__enable_pgvector.sql`
- [x] `docker compose up -d` works: `shrutabodha-postgres` healthy on 5433 (2026-11-23)
- [x] First app run failed with password auth error. Suspected `wslrelay.exe` (red herring); real cause: `.env` not loaded because IntelliJ's working dir was the repo root. Fixed by importing both `.env` and `../.env` (D13)
- [x] `.env` fix committed and pushed as `1df0d98` (2026-11-24)
- [x] `BackendApplication` runs: Hikari connects to `127.0.0.1:5434/shrutadb`, Flyway reports schema at version 1 ("up to date", V1 applied on an earlier run), Hibernate `validate` passes, Tomcat on 8080 (2026-11-24)
- [x] `logs/` and `*.log` added to `.gitignore` (a run log had been staged by accident)
- [x] First commit `cfafdc1` pushed to GitHub (2026-11-23)

## Next
- [x] Phase 1 lesson part 1: startup sequence from `main()` to "Started", `@SpringBootApplication`, conditional auto-configuration, package by layer vs by feature (2026-11-24)
- [x] Removed `HELP.md`, `static/` and `templates/`
- [x] Actuator added: `/actuator/health` UP with `db`, `diskSpace`, liveness/readiness. Two bugs on the way: bare `spring-boot-actuator` library instead of the starter (404), and `management:` indented under `spring:` (details hidden) (2026-11-30)
- [x] `PingController` (`GET /ping` → `pong`) in `ping/`, component-scan experiment (moved to `com.outside` → 404 Whitelabel), plus `PingControllerTest` (plain) and `PingControllerWebMvcTest` (`MockMvcTester`). `mvnw test`: 3 tests green, broken on purpose to see them fail (2026-12-07/08)
- [x] Package structure decided: by feature (D17, 2026-12-08)
- [x] `PingController`, its two tests and doc updates committed as `8707311`

## Phase 2 plan (core backend), one small step at a time
- [x] **2.1** Flyway `V2__create_videos_table.sql`, `VideoStatus`, `Video` entity (UUID v7, static factory, `protected` no-arg constructor, no setters), `VideoTest`. App starts at schema v2, `validate` passes, `mvnw test` 4/4 green (2026-12-21). Bugs on the way: stray comma → `syntax error at or near "NOT"` (rolled back cleanly); `error_message` left `NOT NULL` (validate doesn't check nullability); `originalFileName` → `original_file_name` mismatch; fixed + `docker compose down -v`. Experiment: `storagePath` → compile error in the test first (Lombok getter renamed), then `missing column [storage_path]` when running the app. Also found commit `8707311` contained the deliberately broken `"pung"` assertion; fixed in the working copy.
- [x] **2.2** `VideoRepository` (package-private `JpaRepository<Video, UUID>`) + `VideoRepositoryTest` (`@DataJpaTest`, `saveAndFlush` + `clear`, UUID v7, timestamps, status stored as text via native query). Testcontainers (D20): `spring-boot-testcontainers` + `testcontainers-postgresql`, shared `TestcontainersConfiguration`, also used by `contextLoads()`. `mvnw test` 6/6 (2026-12-24). Bugs on the way: merged assertion (`getOriginalFilename()` vs `1_000L`), repository left `public`.
- [x] **2.3** `StorageService` interface + `LocalDiskStorageService` (D6), `StorageProperties`, `StorageConfig`, `StorageException`. Tests: store and load, key outside root rejected, delete (3/3, 2026-12-26)
- [x] **2.4** (2026-12-26) `VideoService` upload logic + Mockito unit tests. Handle the two-system consistency problem (file saved but DB insert fails → orphan file)
- [x] **2.5** (2026-12-27) `VideoResponseDTO`, `VideoController` `POST /api/videos` (multipart) + `@WebMvcTest`
- [x] **2.6** (2026-12-27) Validation (empty file, type, size) + global exception handler in `common/`
- [x] **2.7** (2026-12-27) `GET /api/videos/{id}` status endpoint + tests
- [x] **2.8** (2026-12-27, Postman) Try the whole flow with curl / Postman

Schema note for 2.1: blueprint's `s3_bucket` + `s3_key` replaced by one `storage_key` (local disk first, D6); `user_id` left out until auth (Phase 8); timestamps are `TIMESTAMPTZ` mapped to `Instant`; `file_size_bytes BIGINT` (videos can exceed 2 GB; used for quotas, integrity check, API responses).

For the login step (9-10 Jan), proposed 2026-12-27, to confirm: users see only their own videos. Add `user_id` to `videos`, filter list and get-by-id by the user from the token, and return 404 (not 403) for someone else's video. Sharing would be a later per-video option. Until then both GET APIs return everything.

Open design question for later (transcripts/chunks): map `VideoChunk → Video` as `@ManyToOne(fetch = LAZY)` or store a plain `UUID videoId` (CONCEPT_NOTES §3.5).

## Open items
- Claude subscription: set up the Claude Project on the free plan first, buy Pro when daily study begins
- LLM: Ollama locally, revisit hosted API for deployment
- Optional cleanup: several old JDKs installed (Microsoft 11, Zulu 17, Oracle 17). Uninstall unused ones later.
- Optional: VS Code Docker and Python extensions (needed from Phase 5/6)
- All notes checked and synced (Project and repo `docs/`) on 2026-12-24.
- **Commit `a0e342f` ("Add videos table...") only contains empty stubs:** the files were staged when created and not re-added after editing, so V2 is an empty file there, `PingControllerTest` still has `"pung"`, and no docs are included. Fixed by `6818680`, which has the real code and docs. Lesson: run `git add` again after editing a staged file.
- Revision notes web page caught up on 2026-12-22 (all Q&As, deep dives §1–6, cheat sheet). Updated again on 2026-12-26 with the questions from steps 2.3 and 2.4; page updates continue during the sprint.

## Session log
| Date | Topic | Notes |
|---|---|---|
| 2026-11-21 | Planning | Plan, stack and environment decided. Project files drafted. |
| 2026-11-21 | Phase 0 setup | JDK 21 installed and active. Prefers Command Prompt (cmd) over PowerShell: give cmd commands. Switched to IntelliJ for Java (D12). |
| 2026-11-22 | Phase 0 setup | Docker memory capped, Docker Kubernetes disabled and leftover images removed (lesson: images can't be deleted while containers, even hidden or stopped ones, reference them). Repo cloned, Spring Boot skeleton opened in IntelliJ. |
| 2026-11-22/23 | Flyway and config concepts | Covered Flyway, DDL vs DML, ddl-auto, Compose `$$` escaping, superuser vs app user. Postgres on port 5433 (D13), migration editing policy (D14), interview prep file (D15). |
| 2026-11-23 | Postgres up | Config files reviewed (user `shrutauser`). Postgres + pgvector container healthy on 5433. First commit `cfafdc1` pushed; app run + Flyway check pending. Lessons: Docker CLI is a client and needs Docker Desktop's engine running; Git LF/CRLF warnings; `!` in double quotes in Git Bash. |
| 2026-11-24 | New chat | Long setup chat closed. Next chat: run the app + Phase 1 lesson. Uncommitted: small INTERVIEW_PREP.md addition (commit with next change). |
| 2026-11-24 | Run the app | IntelliJ hadn't imported Maven (fixed: Add as Maven Project). Password auth failure traced with netstat/tasklist to `wslrelay.exe` holding `[::1]:5433`. Port 5434 / `127.0.0.1` didn't help. Container log showed the login reached our Postgres, so the password Spring sent was wrong: `.env` was silently skipped (working dir = repo root, `optional:` import). Fixed by importing `.env` from both folders. Lesson: test the hypothesis with evidence (server logs) before changing things. |
| 2026-11-24 | Run the app (cont.) | App starts cleanly. Expected "Migrating schema..." lines were missing because V1 had already run; Flyway logged "Current version of schema public: 1 ... up to date". Lesson: the database (`flyway_schema_history`) is the source of truth, not the log. A run log in `logs/` got staged; unstaged and ignored. Next: Phase 1 lesson. |
| 2026-11-24 | Phase 1 lesson | Startup sequence read from `log1`, `@SpringBootApplication` = configuration + component scan + auto-configuration, conditional auto-config, package by feature recommended (D17 pending). Task set: clean up, Actuator, PingController experiment. |
| 2026-11-29 | Testing approach | Decided to write unit tests alongside every feature from Phase 1 (D16); Phase 4 becomes a testing deep dive. Testing rule added (PROJECT_NOTES 8c). Spring Boot 4 uses JUnit 6. |
| 2026-11-30 | Actuator | 404 on `/actuator/health`: `spring-boot-actuator` (library, copied from mvnrepository with a version) has no auto-configuration; fixed with `spring-boot-starter-actuator`, no version. Then details missing: `management:` indented under `spring:`. Explained `@SpringBootApplication` (the main class's package is the anchor for component, entity and repository scanning) and what Actuator is for. |
| 2026-12-06 | Back after a break | Revision of what was done. PingController explained (a practice controller, not a feature). |
| 2026-12-07 | First unit tests | Test folder mirrors `src/main/java`; Arrange / Act / Assert; plain unit test vs `@WebMvcTest` (Spring Boot 4: `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`, `MockMvcTester`); why tests needn't be `public`; static imports; third test is `contextLoads()`. |
| 2026-12-08 | Quiz + D17 | Quiz: component scanning ✅, missing assertion ✅, `@WebMvcTest` vs `@SpringBootTest` taught and explained back. Chose package by feature (D17). Docs synced to repo. Next chat: commit, then Phase 2 (`Video` entity). |
| 2026-12-08 | Phase 2 start | User asked for slower, more detailed explanations. Phase 2 split into 8 small steps (2.1–2.8). Step 2.1 explained: entity = Java class mapped to a table, table created by Flyway first, `validate` compares the two; `EnumType.STRING`, UUID ids via `GenerationType.UUID`, protected no-arg constructor, no `@Data` on entities, static factory instead of setters. |
| 2026-12-10 | Teaching style | User shared learning preferences (saved as PROJECT_NOTES 3a: mentor, middle-ground depth, no childish analogies). Step 2.1 re-explained in that style. |
| 2026-12-16 | 2.1 design questions | UUID 16 vs 8 bytes; files as `bytea` vs storage (rejected, D6 note); why `file_size_bytes` / `BIGINT`; no-arg constructor access levels (corrected: `protected` also allows same-package access). User asked to always explain behaviour at millions of rows too (3a). UUID at scale: random v4 index inserts vs v7 / Snowflake. |
| 2026-12-17 | Proxies | Hibernate proxies from scratch: eager vs lazy, ByteBuddy subclass, why `protected`/non-final, LazyInitializationException, N+1 and fixes, default fetch types, EAGER ≠ JOIN, persistence context gives one `Video` instance for many joined rows, Spring's `@Transactional` proxies and self-invocation. |
| 2026-12-18 | Notes + D18/D19 | Chose UUID v7 (D18). Created CONCEPT_NOTES.md (TOAST, persistence context, proxies) and linked interview answers to it with 📖 (D19, rule 8d). INTERVIEW_PREP gained ~12 Q&As (persistence context, dirty checking, batch memory, proxies, N+1, EAGER, UUID v7, TOAST, self-invocation). User writes step 2.1 next. |
| 2026-12-21 | Step 2.1 done | Wrote V2 + `Video`. Debugged a Flyway syntax error (Postgres rolls back failed DDL), nullability that `validate` misses, camelCase → snake_case naming. Experiment showed errors are caught in layers (compiler → Hibernate validate → tests). Command reference added to CONCEPT_NOTES §4 (Docker, Compose, `docker exec -it`, psql, mvnw, Git; Kubernetes not used). `mvnw test` 4/4. |
| 2026-12-22 | 2.1 quiz + 2.2 design | Quiz: Q1 partial (validate skips nullability; would fail on first insert), Q2 partial (`down` deletes containers, `-v` the volume; applied migration → checksum), Q3 mostly. Chose Testcontainers (D20). CONCEPT_NOTES §5 (repositories, Testcontainers, `@DataJpaTest`, flush/clear trap). Rule 8e: republish revision page every step (it hadn't been updated since 12-11). |
| 2026-12-22 | Access modifiers | User confused about where to use which modifier. Added living cheat sheet CONCEPT_NOTES §6 (template: Element / Choice / Who needs access / Why not narrower / Why not wider), Q&A, rule in 8d. Revision web page caught up with everything since 12-11. |
| 2026-12-24 | Step 2.2 done | Full walkthrough of the test flow (Maven → Surefire → JUnit, new instance per test, 4 levels: plain, `@WebMvcTest`, `@DataJpaTest` + Testcontainers, `@SpringBootTest`, context caching, rollback per test). Clarified: mock vs real object, `@ServiceConnection` = separate DB with the container's own creds, `replace = NONE` stops the swap, Flyway runs by auto-configuration, tests need Docker Desktop but not `docker compose up`. 6/6 green. Notes audit before the commit: CONCEPT_NOTES §7 added, `replace = NONE` explanation corrected, repo copies caught up with the 12-23 changes, stub commit `a0e342f` found. |
