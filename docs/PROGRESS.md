# ShrutaBodha: Progress

Last updated: 2026-11-29

## Current phase
Phase 1: Spring Boot skeleton and project structure (lesson starting)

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
- [x] Removed `HELP.md` and `static/` (`templates/` still to delete)
- [x] Actuator added: `/actuator/health` UP with `db`, `diskSpace`, liveness/readiness. Two bugs on the way: bare `spring-boot-actuator` library instead of the starter (404), and `management:` indented under `spring:` (details hidden) (2026-11-30)
- [ ] `PingController` component-scan experiment **plus its tests** (plain unit test + `@WebMvcTest`) (D16)
- [ ] Decide package structure (recommended: by feature) and record as D17
- [ ] Commit pending doc changes (unstage `logs/log1` first)
- [ ] Phase 2: `Video` entity, repository, upload API

## Open items
- Claude subscription: set up the Claude Project on the free plan first, buy Pro when daily study begins
- LLM: Ollama locally, revisit hosted API for deployment
- Optional cleanup: several old JDKs installed (Microsoft 11, Zulu 17, Oracle 17). Uninstall unused ones later.
- Optional: VS Code Docker and Python extensions (needed from Phase 5/6)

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
