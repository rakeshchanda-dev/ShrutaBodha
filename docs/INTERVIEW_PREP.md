# ShrutaBodha: Interview Prep

Questions and answers that came up while building ShrutaBodha, grouped by topic.
Each answer is short enough to say out loud in an interview. "In this project" notes tie the answer to real code you can talk about.

**How to revise:** cover the answer, say it out loud, then check. Add new questions to the right section as the project grows.

## Contents
1. [Java](#1-java)
2. [Spring Boot](#2-spring-boot)
3. [JPA and Hibernate](#3-jpa-and-hibernate)
4. [Flyway and database migrations](#4-flyway-and-database-migrations)
5. [PostgreSQL](#5-postgresql)
6. [Docker and Docker Compose](#6-docker-and-docker-compose)
7. [Git and configuration](#7-git-and-configuration)
8. [Troubleshooting habits](#8-troubleshooting-habits)
9. [Unit testing](#9-unit-testing)
10. Later sections (added as we reach them): LLD and design patterns, Messaging (RabbitMQ), Security (Spring Security + JWT), System design (HLD), RAG and AI integration, Deployment and performance

---

## 1. Java

**Q: Which Java versions are LTS, and which did you use?**
A: Recent LTS releases are 17, 21 and 25. The project uses Java 21: it's LTS, fully supported by Spring Boot 4, and has records, pattern matching, sealed classes and virtual threads. Java 25 adds scoped values, flexible constructor bodies and a fix for virtual threads pinning inside `synchronized` blocks (from Java 24).

**Q: What are virtual threads and why do they matter for a web backend?**
A: Lightweight threads managed by the JVM instead of the OS. You can have millions of them, so blocking I/O (DB calls, HTTP calls) no longer ties up a scarce platform thread. A thread-per-request server can scale much further without switching to reactive code.

**Q: What's the difference between a normal import and a static import?**
A: A normal import (`import org.assertj.core.api.Assertions;`) lets you use a class without its package name, so you still write `Assertions.assertThat(x)`. A static import (`import static org.assertj.core.api.Assertions.assertThat;`) imports a static member itself, so you write just `assertThat(x)`. It's only a compile-time shortcut; the bytecode is identical. Common in tests because assertions read like sentences. Overused in normal code, it hides where a method comes from.
*In this project:* the tests statically import AssertJ's `assertThat`.

---

## 2. Spring Boot

**Q: How does Spring Boot handle configuration across environments?**
A: Externalized configuration. Values come from `application.yml`, environment variables, command-line args and imported files, with a defined precedence order. Code reads them through placeholders like `${POSTGRES_PORT:5432}`, meaning "use the environment variable, or this default".
*In this project:* `application.yml` imports `.env` (from the working directory or one level up) with `spring.config.import: optional:file:.env[.properties],optional:file:../.env[.properties]`, so Docker Compose and Spring Boot share one settings file.

**Q: What does `optional:` mean in `spring.config.import`, and what's the risk?**
A: `optional:file:../.env[.properties]` imports the file if it exists and silently skips it if not, so the app still starts on machines without it. The risk: a wrong relative path fails silently. Relative paths resolve against the **working directory**, which differs between IntelliJ, `mvnw spring-boot:run` and a packaged jar. And Spring Boot's binder leaves unresolvable placeholders as literal text, so a missing `${POSTGRES_PASSWORD}` is sent as the string `${POSTGRES_PASSWORD}` instead of failing fast.
*In this project:* IntelliJ ran from the repo root, so `../.env` missed and Postgres received the literal placeholder as the password. Fix: import both `.env` and `../.env`. A stricter alternative is to drop `optional:` so a missing file fails at startup.

**Q: What does `spring.jpa.open-in-view: false` do and why turn it off?**
A: Open Session in View keeps the Hibernate session (and a DB connection) open for the whole web request, including view rendering, so lazy loading "just works" in controllers. It hides N+1 query problems and holds connections longer than needed. Turning it off forces data loading to happen in the service layer, inside transactions.

**Q: In what order do things start when the app boots with Flyway and JPA?**
A: The datasource is created, Flyway runs pending migrations, then Hibernate initialises and (with `ddl-auto: validate`) checks the schema matches the entities. Then the web server starts.

**Q: What does `@SpringBootApplication` do?**
A: It combines three annotations. `@SpringBootConfiguration` marks the class as the app's main configuration (a `@Configuration` that can declare `@Bean`s; tests search upwards for it). `@ComponentScan` registers your own classes (`@Component`, `@Service`, `@Repository`, `@RestController`, `@Configuration`) found in that class's package and all sub-packages. `@EnableAutoConfiguration` adds Spring Boot's ready-made configurations, each guarded by conditions (class on the classpath, bean not already defined, property set). Your beans are registered first, so auto-configuration can back off where you've defined your own. The main class's **package** is the anchor for several scans: component scanning, JPA `@Entity` scanning and Spring Data repository scanning all start there and go downwards (the last two through `AutoConfigurationPackages`).
*In this project:* `BackendApplication` sits in `com.shrutabodha.backend`, so every component, entity and repository must live under that package to be found.

**Q: How does auto-configuration decide what to create, and how do you see its decisions?**
A: Each library ships auto-configuration classes listed in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`. Each one is guarded by `@ConditionalOnClass`, `@ConditionalOnMissingBean`, `@ConditionalOnProperty` and similar. To see what matched and why: start with `--debug` (prints the conditions evaluation report) or call Actuator's `/actuator/conditions` endpoint.

**Q: What is a starter, and why not just add the library itself?**
A: A starter is a dependency bundle: the library plus its auto-configuration plus commonly needed extras, with versions managed by the Spring Boot parent. The bare library only has the classes, so nothing gets wired. Spring Boot 4 split auto-configuration into per-technology modules, so with the bare library you get no auto-configuration at all. Always add `spring-boot-starter-<x>` without a `<version>` and let the parent pick a compatible version.
*In this project:* adding `spring-boot-actuator` (copied from mvnrepository, with a hard-coded version) gave a 404 on `/actuator/health`: the endpoint classes were there but nothing registered them. `spring-boot-starter-actuator` fixed it.

**Q: What is Spring Boot Actuator and which endpoints matter?**
A: Built-in operational endpoints for a running app. `health` (UP/DOWN plus components such as the database and disk space; used by load balancers, Docker healthchecks and Kubernetes liveness/readiness probes), `info`, `metrics` (Micrometer, can be exported to Prometheus), `loggers` (change log levels at runtime), and diagnostics like `env`, `beans`, `conditions`, `mappings`, `threaddump`, `heapdump`. Over HTTP only `health` is exposed by default, because the others reveal internals. `health` also has `liveness` (is the process alive, or should it be restarted?) and `readiness` (can it take traffic right now?) groups at `/actuator/health/liveness` and `/actuator/health/readiness`, which map to Kubernetes probes. Component details are hidden unless `management.endpoint.health.show-details` is set. Expose more with `management.endpoints.web.exposure.include`, and protect them with Spring Security in production.

**Q: A property in `application.yml` has no effect. What do you check?**
A: Nesting first: YAML builds the key from indentation, so a block indented under the wrong parent becomes a different, unused key, and Spring ignores unknown keys silently. Then the spelling, the active profile, and whether a higher-precedence source (environment variable, command-line argument) overrides it. `/actuator/env` and `/actuator/configprops` show the values that actually got bound.
*In this project:* `management:` was indented under `spring:`, so the key became `spring.management.endpoint.health.show-details` instead of `management.endpoint.health.show-details`.

**Q: Package by layer or by feature? Which do you prefer?**
A: By layer groups classes by type (`controller/`, `service/`, `repository/`); by feature groups everything for one feature together (`video/`, `chat/`). I prefer by feature for anything beyond a tiny app: a change stays in one package, helper classes can be package-private so other features can't depend on internals, packages stay small, and a feature can later be extracted into its own module or service. By layer is familiar and fine for very small apps, but one feature ends up spread across many folders and every class has to be `public`.
*In this project:* by feature (D17): `ping/` now, `video/`, `transcript/`, `chat/` and `common/` from Phase 2.

**Q: You added a controller but its endpoint returns 404 (Whitelabel Error Page). Why?**
A: Most often the class is outside the main class's package, so component scanning never registers it. The app still starts without errors; Spring just has no handler for the URL. Other causes: missing `@RestController`, a typo in the mapping, wrong HTTP method (that gives 405), or a context path. `/actuator/mappings` lists every registered endpoint. The Whitelabel page is Spring Boot's default error view: browsers get HTML, curl and API clients get the same error as JSON.
*In this project:* moving `PingController` to `com.outside` made `/ping` return 404.

---

## 3. JPA and Hibernate

**Q: What's the difference between JPA and Hibernate?**
A: JPA is the specification (annotations like `@Entity`, the `EntityManager` API). Hibernate is the most common implementation of it. Spring Data JPA sits on top and generates repositories.

**Q: If JPA writes the queries, why write any SQL at all?**
A: JPA generates DML: `SELECT`, `INSERT`, `UPDATE`, `DELETE` on rows. The schema itself is DDL: `CREATE TABLE`, `ALTER TABLE`, indexes, extensions. Something must create the tables first, and some things Hibernate can't generate at all (e.g. `CREATE EXTENSION vector`, an HNSW vector index, data backfills). That DDL lives in Flyway migrations.

**Q: Doesn't Hibernate create tables automatically?**
A: Only if you set `spring.jpa.hibernate.ddl-auto` to `create`, `create-drop` or `update`. Spring Boot's default is `create-drop` for embedded databases like H2, and `none` otherwise or when Flyway/Liquibase is present.

**Q: What are the `ddl-auto` options and which do you use where?**
A:
- `none`: do nothing.
- `validate`: check entities match tables, fail at startup if not. **Use with Flyway, in every environment.**
- `update`: add missing tables/columns. Never renames or drops, leaves no history. Prototyping only.
- `create`: drop and recreate at startup. Destroys data.
- `create-drop`: like `create`, plus drop at shutdown. Tests with in-memory DBs.

**Q: Why is `ddl-auto: update` risky in production?**
A: It guesses changes from entity classes, can't rename (it adds a new column and leaves the old one), never drops, can't migrate data, and leaves no reviewable or repeatable history. Different environments drift apart.

---

## 4. Flyway and database migrations

**Q: What problem does Flyway solve?**
A: Code is versioned in Git but the database schema changes too. Without a tool, people run SQL by hand and environments drift. Flyway versions schema changes as ordered SQL files in source control and applies them automatically, so every environment ends up identical.

**Q: Git already stores the SQL files. Why do you need Flyway?**
A: Git only stores them. Flyway runs them against each database, in order, exactly once, and records which ones each database has already applied.

**Q: How does Flyway know what to run?**
A: It keeps a `flyway_schema_history` table in each database recording every applied migration (version, description, checksum, time, success). At startup it compares files on disk with that table and runs only the new ones, in version order.

**Q: What's the naming convention?**
A: `V<version>__<description>.sql` with **two** underscores, e.g. `V2__create_videos_table.sql`. Files with the wrong format are ignored. `R__name.sql` files are repeatable migrations, re-run whenever their content changes (useful for views).

**Q: The app started but you don't see any "Migrating schema" lines. Did Flyway run?**
A: Probably yes. Flyway runs each migration once; on later starts it only validates and logs "Current version of schema ... : 1" and "Schema is up to date. No migration necessary." To be sure, check the database, not the log: `select version, description, success from flyway_schema_history;` and, for an extension, `\dx`. If the history table doesn't exist, Flyway never ran (in Spring Boot 4 that usually means `spring-boot-starter-flyway` is missing: `flyway-core` alone no longer triggers auto-configuration).
*In this project:* the 2026-11-24 run showed "up to date" because V1 had applied on an earlier start.

**Q: What happens if someone edits a migration that has already run?**
A: On every startup Flyway validates applied migrations by recomputing their checksums. A changed file causes a checksum mismatch and the app refuses to start. Changes are never silently skipped. The fix is to undo the edit and put the change in a new migration.

**Q: Why doesn't Flyway just re-run the edited migration?**
A: The old version has already changed the database and may have data on top. Re-running `CREATE TABLE` would fail or lose data. Only the developer knows how to get from the old state to the new one, so that goes in a new migration (usually `ALTER TABLE`).

**Q: What if a migration fails halfway?**
A: In PostgreSQL, DDL is transactional, so the failed migration is rolled back. Flyway marks it failed and the app won't start until it's fixed. Failing fast beats running on a half-migrated schema.

**Q: Two app instances start at the same time. Do both run migrations?**
A: No. Flyway takes a database lock, so one instance migrates while the other waits, then sees nothing left to do.

**Q: What about adding an older version after newer ones ran, or deleting an applied file?**
A: Both fail validation by default. Out-of-order versions need `outOfOrder=true`; a missing applied file is reported as missing.

**Q: Isn't writing an `ALTER` for every small change during early development tedious?**
A: The immutability rule matters once a migration has reached a database you can't wipe (shared, staging, production). Before that, it's normal to edit the latest migrations and reset the local database. After the first shared or deployed database, migrations are frozen and changes go in new files.
*In this project:* until the first deployment, edit migrations freely and reset with `docker compose down -v` (decision D14).

**Q: What is `flyway repair`?**
A: It removes failed entries from the history table and realigns stored checksums with the files on disk. Use it only when a change was harmless (e.g. a comment), never to hide a real schema change.

**One-line summary:** "Flyway versions schema changes as ordered SQL migrations in source control. At startup it applies only the new ones and checksums applied files to prevent drift, so every environment has an identical schema. Hibernate only validates."

---

## 5. PostgreSQL

**Q: Should the application connect as the `postgres` superuser?**
A: Not in production. Use an owner/migration user for Flyway (can create and alter tables) and a separate least-privilege runtime user for the app (can read and write data, can't drop tables). If the app is compromised, the damage is limited.
*In this project:* locally, `shrutauser` is the superuser created by the Docker image, which is fine for development. The split is planned for deployment (D13).

**Q: What is a Postgres extension, and why pgvector?**
A: Extensions add features to Postgres (`CREATE EXTENSION ...`). pgvector adds a `vector` column type and similarity operators (`<=>` for cosine distance), so embeddings and relational data live in one database instead of adding a separate vector DB.

**Q: The password is correct but Postgres says "password authentication failed". How do you debug it?**
A: First find out whether the attempt reaches the server you expect: check the **server's own log**. If the failure appears there, you're at the right server and the client is sending a different password than you think (config not loaded, env var override, stale password in an existing data volume, since `POSTGRES_PASSWORD` only applies to an empty volume). If it doesn't appear, you're reaching a different server: check who listens on the port (`netstat -ano | findstr :5434` + `tasklist` on Windows, `lsof -i :5434` on Linux/macOS). `localhost` can resolve to IPv6 `::1` or IPv4 `127.0.0.1`, and different processes can listen on each.
*In this project:* `netstat` showed `wslrelay.exe` on `[::1]`, so we suspected the wrong server and changed the port and host. It still failed. The Postgres container log showed the login *was* arriving, so the client was wrong: Spring had silently skipped `.env` (see the Spring Boot question on `optional:` imports). Lesson: let evidence (server logs) pick between hypotheses before changing things.

**Q: How do you avoid clashing with another Postgres on the same machine?**
A: Publish the container on a different host port, e.g. `5434:5432`. Inside the container Postgres still listens on 5432.

---

## 6. Docker and Docker Compose

**Q: What's the difference between an image and a container?**
A: An image is a read-only template (like a class). A container is a running or stopped instance created from it (like an object). Many containers can come from one image.

**Q: Why can't you delete an image that's "in use"?**
A: Every container, even a stopped one, keeps a reference to its image, like a foreign key. Docker won't delete the image while anything references it. Remove the containers first (`docker ps -a` shows all of them, including stopped ones), or force it with `docker rmi -f`.
*In this project:* Docker Desktop's hidden Kubernetes containers held the `registry.k8s.io/*` images. Disabling Kubernetes and force-removing fixed it.

**Q: What is the Docker architecture? What does "failed to connect to the docker API" mean?**
A: Docker is client-server. The `docker` CLI is only a client: it sends API requests to the Docker daemon (engine), which actually builds images and runs containers. On Windows the daemon lives inside Docker Desktop's WSL2 VM and the CLI reaches it through a named pipe (`npipe://./pipe/dockerDesktopLinuxEngine`). "Failed to connect" / "cannot find the file specified" means the client can't reach the daemon, almost always because Docker Desktop isn't running yet. Start it, wait for "Engine running", retry.
*In this project:* hit this on the first `docker compose up` because Docker Desktop wasn't running.

**Q: Why use a named volume for a database container?**
A: Containers are disposable, data shouldn't be. A volume stores data outside the container's lifecycle, so recreating or upgrading the container keeps the data.

**Q: `docker compose down` vs `docker compose down -v`?**
A: `down` removes containers and networks but keeps named volumes, so the data survives. `down -v` also deletes the volumes, wiping the data.

**Q: Inside a container, what does `localhost` mean?**
A: The container itself, not your laptop and not other containers. Containers on the same Compose network reach each other by service name, e.g. `postgres:5432`.

**Q: What does a healthcheck add?**
A: It tells Docker when the service is actually ready (e.g. `pg_isready`), not just started. Other services can wait for `service_healthy` before starting.

**Q: What does `$$` mean in a Compose file?**
A: Compose substitutes `${VAR}` from `.env` when it reads the file. `$$` escapes that and passes a literal `$` through, so the variable is expanded later by the shell inside the container (e.g. in a healthcheck command). `docker compose config` shows the file after substitution.

**Q: Why cap Docker Desktop's memory on Windows?**
A: Docker runs inside a WSL2 VM that can take up to half the RAM by default and is slow to release it. On an 8 GB machine that starves the IDE and browser. `.wslconfig` sets limits (`memory=2GB` here).

---

## 7. Git and configuration

**Q: How do you keep secrets out of Git but still document required settings?**
A: Put real values in `.env`, listed in `.gitignore`. Commit a `.env.example` with the same keys and placeholder values, so a fresh clone shows exactly what to configure.

**Q: What does "LF will be replaced by CRLF" mean in Git on Windows?**
A: Windows ends lines with CRLF (`\r\n`), Linux/macOS with LF (`\n`). With `core.autocrlf=true` (the Git for Windows default), Git stores LF in the repo and converts to CRLF in your working folder. The warning just reports that conversion and is harmless. A `.gitattributes` file pins endings per file type, e.g. shell scripts like `mvnw` must stay LF or they break on Linux and in Docker.
*In this project:* Spring Initializr's `backend/.gitattributes` keeps `mvnw` as LF, which is why it was the one file without a warning on the first commit.

**Q: You staged a file by mistake (a log, a secret). How do you fix it, and does adding it to `.gitignore` help?**
A: Unstage it with `git restore --staged <file>` (it stays on disk). `.gitignore` only affects *untracked* files: it doesn't unstage anything, and a file already committed keeps being tracked until you run `git rm --cached <file>` and commit. If a secret was already pushed, removing it isn't enough: rotate the secret, because the old commit still has it.
*In this project:* `logs/log1` got staged on 2026-11-24; unstaged, then `logs/` and `*.log` added to `.gitignore`.

---

## 8. Troubleshooting habits

**Q: Walk me through how you debug an error you haven't seen before.**
A:
1. Read the error literally and find the key phrase ("in use", "port already allocated", "checksum mismatch").
2. Identify the dependency: what is holding or conflicting with the thing that failed?
3. Don't trust the GUI alone. Use the CLI for the full picture (`docker ps -a`, logs).
4. Remove the cause, then retry.
5. Use force or reset only once you know what you're throwing away.
6. Read the **last** `Caused by:` in a Java stack trace first: it's the root cause. Everything above it shows how that failure spread.

---

## 9. Unit testing

**Q: Unit test, slice test, integration test: what's the difference?**
A: A **unit test** checks one class in isolation, with its dependencies replaced by mocks. No Spring, no database, runs in milliseconds. A **slice test** starts only one layer of Spring: `@WebMvcTest` loads controllers and the MVC setup (services are mocked), `@DataJpaTest` loads JPA and repositories against a database. An **integration test** (`@SpringBootTest`) starts the whole application, usually with real infrastructure such as Postgres in Testcontainers. Moving from unit to integration, tests get slower but give more confidence that the pieces work together.
*In this project:* the generated `BackendApplicationTests.contextLoads()` is an integration test. It starts everything, so it fails if Postgres isn't running.

**Q: What is the test pyramid?**
A: Many fast unit tests at the bottom, fewer slice and integration tests in the middle, very few end-to-end tests at the top. Fast tests give quick feedback and pinpoint failures; slow tests prove the wiring. An "ice-cream cone" (mostly slow end-to-end tests) is slow and flaky, and a failure doesn't tell you where the bug is.

**Q: Why write tests alongside the code instead of at the end?**
A: The design is still cheap to change, so a hard-to-test class gets fixed straight away. Hard to test usually means too many responsibilities or hidden dependencies (`new` inside methods, static calls). Tests written at the end tend to be shallow and just confirm whatever the code already does. Writing them together also makes the tests act as documentation of the intended behaviour.
*In this project:* decision D16. Every feature counts as done only with its tests and a green `mvnw test`.

**Q: Why does constructor injection make code easier to test?**
A: Dependencies come in through the constructor, so a plain unit test can pass mocks directly (`new VideoService(mockRepo, mockStorage)`) with no Spring context. Field injection (`@Autowired` on a private field) hides the dependencies and needs reflection or Spring to set them. Constructor injection also allows `final` fields and makes too many dependencies obvious.

**Q: JUnit 5 vs JUnit 6?**
A: JUnit 6 (2025) keeps the JUnit 5 "Jupiter" programming model (`@Test`, `@BeforeEach`, `@ParameterizedTest`, `@Nested`). It raises the baseline to Java 17, gives all JUnit modules one shared version number and removes deprecated APIs. Spring Boot 4 / Spring Framework 7 use JUnit 6. JUnit 4 is in maintenance mode, and its support is deprecated in Spring 7.

**Q: Where do test files go, and why?**
A: In `src/test/java`, in the same package as the class under test (a mirror of `src/main/java`), named `<ClassName>Test`. Same package means the test is easy to find and can reach package-private members. Maven compiles and runs everything under `src/test` during `mvn test` but leaves it out of the packaged app.
*In this project:* `PingController` is in `...backend.ping` under `src/main/java`; `PingControllerTest` and `PingControllerWebMvcTest` are in `...backend.ping` under `src/test/java`.

**Q: Why don't JUnit 5/6 test classes and methods need to be `public`?**
A: JUnit finds and calls tests through reflection, which can invoke non-public methods. JUnit 4 required `public` as a rule of its own design; JUnit 5 dropped that and only requires test classes and methods to be **not private** (and test methods non-static, returning `void`). Package-private is the recommended style: less noise, and it signals that nothing else should call the test.

**Q: What does Arrange / Act / Assert mean?**
A: The three parts of a test. Arrange: set up the object and its inputs. Act: call the one thing being tested. Assert: check the result. Keeping them visibly separate makes a test easy to read and keeps it focused on one behaviour. A useful habit: break the expected value once and watch the test fail, to prove it really checks something.

**Q: A controller has a plain unit test and a `@WebMvcTest`. Isn't one redundant?**
A: They catch different bugs. A plain unit test calls the method directly, so it checks the logic, fast, with no Spring. `@WebMvcTest` sends a mock HTTP request through Spring MVC, so it checks the wiring: URL and HTTP method mapping, status codes, request validation, how the return value becomes the response body. A typo in `@GetMapping` passes the plain test and fails the slice test. In real code, controllers stay thin: the logic lives in a service, which gets the plain unit tests (many cases, fast, precise failures), while the controller gets a `@WebMvcTest` with the service mocked.
*In this project:* `PingController` has both only as a learning exercise; its method has no logic, so the plain test adds little. From Phase 2, `VideoService` gets plain unit tests and `VideoController` gets `@WebMvcTest`.

**Q: What is the generated `contextLoads()` test for?**
A: start.spring.io generates `@SpringBootTest class ...ApplicationTests { @Test void contextLoads() {} }`. The body is empty, but `@SpringBootTest` starts the whole application context first: all beans, the datasource, Flyway, Hibernate validation. If any of that fails, the test fails. It's a smoke test for "does the app start at all?" It's the slowest test and needs the real infrastructure (here, Postgres) running.
*In this project:* `mvnw test` reports 3 tests: the two `PingController` tests plus `contextLoads()`.
