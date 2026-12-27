# ShrutaBodha: Interview Prep

Questions and answers that came up while building ShrutaBodha, grouped by topic.
Each answer is short enough to say out loud in an interview. "In this project" notes tie the answer to real code you can talk about.

**How to revise:** cover the answer, say it out loud, then check. Add new questions to the right section as the project grows.

**Want to go deeper?** Answers marked 📖 link to a detailed explanation in [`CONCEPT_NOTES.md`](CONCEPT_NOTES.md) (what it is, why, how it works, at scale, common mistakes).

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
10. [Most-asked questions: follow-ups and at scale](#10-most-asked-questions-follow-ups-and-at-scale)
11. [Design and file storage](#11-design-and-file-storage)
12. [Web layer and patterns in use](#12-web-layer-and-patterns-in-use)
13. Later sections (added as we reach them): more LLD and design patterns, Messaging (RabbitMQ), Security (Spring Security + JWT), System design (HLD), RAG and AI integration, Deployment and performance

**Priorities:** the revision notes page marks every question Must know, Good to know or Rarely asked. Section 10 covers the ones to prepare first.

---

## 1. Java

**Q: Which Java versions are LTS, and which did you use?**
A: Recent LTS releases are 17, 21 and 25. The project uses Java 21: it's LTS, fully supported by Spring Boot 4, and has records, pattern matching, sealed classes and virtual threads. Java 25 adds scoped values, flexible constructor bodies and a fix for virtual threads pinning inside `synchronized` blocks (from Java 24).

**Q: What are virtual threads and why do they matter for a web backend?**
A: Lightweight threads managed by the JVM instead of the OS. You can have millions of them, so blocking I/O (DB calls, HTTP calls) no longer ties up a scarce platform thread. A thread-per-request server can scale much further without switching to reactive code.

**Q: What's the difference between a normal import and a static import?**
A: A normal import (`import org.assertj.core.api.Assertions;`) lets you use a class without its package name, so you still write `Assertions.assertThat(x)`. A static import (`import static org.assertj.core.api.Assertions.assertThat;`) imports a static member itself, so you write just `assertThat(x)`. It's only a compile-time shortcut; the bytecode is identical. Common in tests because assertions read like sentences. Overused in normal code, it hides where a method comes from.
*In this project:* the tests statically import AssertJ's `assertThat`.

**Q: How do you decide which access modifier to use?**
A: Start at `private` and widen only for a caller you can name, stopping at the narrowest level that serves it. Exposing things that can't break the object's rules (getters, a validating factory) is fine; hide anything that could (setters, raw constructors, a repository). Frameworks use reflection, so they can reach private and package-private members, except where they generate subclasses (Hibernate and Spring proxies), which need non-private constructors and non-final classes and methods. With package-by-feature, package-private means "internal to this feature".
*In this project:* `Video` fields `private`, no-arg constructor `protected` (proxies), factory and getters `public`, no setters, `VideoRepository` package-private so other features must go through `VideoService`.
📖 [Concept notes: Access modifiers cheat sheet](CONCEPT_NOTES.md#6-access-modifiers-cheat-sheet)

**Q: What does `protected` actually allow in Java?**
A: Access from subclasses **and** from any class in the same package. The second part is often forgotten: `protected` is wider than package-private, not narrower.
*In this project:* `Video`'s `protected` no-arg constructor can still be called by other classes in the `video` package, so "use the factory" is partly a convention there.
📖 [Concept notes: The four levels](CONCEPT_NOTES.md#61-the-four-levels)

**Q: Checked vs unchecked exceptions: what's the difference, and which do you use?**
A: Checked exceptions (`IOException`, `SQLException`) must be caught or declared with `throws`; the compiler enforces it. Unchecked ones (`RuntimeException`, `Error` and their subclasses) have no such rule. At runtime they behave the same. I use checked only when the direct caller can really recover. For failures it can only report, such as a full disk, I wrap the original in an unchecked exception and handle it in one global handler.
*In this project:* `StorageException` is unchecked and wraps `IOException`, so `StorageService` doesn't reveal that it uses a disk.
*Follow-up:* `@Transactional` rolls back on unchecked exceptions by default but commits on checked ones, unless you set `rollbackFor`.
📖 [Concept notes: Checked and unchecked exceptions](CONCEPT_NOTES.md#8-checked-and-unchecked-exceptions)

**Q: Why pass the original exception as the cause when you wrap it?**
A: It keeps the original stack trace, printed as `Caused by:`. Without it, the log says "Could not store file" but not why (disk full, no permission).
📖 [Concept notes: How it works](CONCEPT_NOTES.md#83-how-it-works)

**Q: What is a static factory method, and why is it static?**
A: A method whose job is to create an object in a correct state. It's static because no object exists yet to call it on, so you call it on the class. Compared with setters, it can't leave a required field empty; compared with a constructor, it has a name that says what you get.
*In this project:* `Video.uploaded(originalFilename, contentType, fileSizeBytes, storageKey)` always sets the status to `UPLOADED`. With `new Video()` and setters, forgetting `setStatus` would only show up when the insert fails. `UUID.randomUUID()` is a static factory too, while `video.getStatus()` is an instance method because each video has its own status.
📖 [Concept notes: Entity and service roles](CONCEPT_NOTES.md#93-entity-and-service-roles)

**Q: What does Java generate for a record?**
A: A `private final` field per component, a constructor taking all of them, an accessor per component named after it (`root()`, not `getRoot()`), and `equals`, `hashCode` and `toString`. Records suit immutable data carriers. They can't be JPA entities.
*In this project:* `record StorageProperties(Path root)` holds the storage folder; the service reads it with `properties.root()`.

**Q: Why are methods `public` inside a package-private class?**
A: Interface methods are implicitly public, and an implementation can't reduce visibility, so the compiler requires it. It's also useful: other packages can't name the class, but they call its methods through the public interface.
*In this project:* `LocalDiskStorageService` is package-private and `VideoService`, in another package, calls `store` through `StorageService`. The helper `resolve` isn't in the interface, so it's `private`.
📖 [Concept notes: Access modifiers cheat sheet](CONCEPT_NOTES.md#6-access-modifiers-cheat-sheet)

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
📖 [Concept notes: Persistence context, at scale](CONCEPT_NOTES.md#25-at-scale)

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

**Q: Why doesn't `@Transactional` work when one method calls another `@Transactional` method in the same class?**
A: Spring implements `@Transactional` (and `@Cacheable`, `@Async`) by wrapping the bean in a proxy, a generated subclass or interface implementation that starts the transaction and then calls your method. Other beans call the proxy. A call from inside the same class goes through `this`, the real object, so it skips the proxy and no transaction starts. For the same reason, `final` and `private` methods aren't intercepted. Fixes: move the method to another bean, or put `@Transactional` on the outer method.
📖 [Concept notes: Same mechanism in Spring](CONCEPT_NOTES.md#36-same-mechanism-in-spring)

**Q: How do you bind your own settings from `application.yml` to a Java object?**
A: Put `@ConfigurationProperties(prefix = "...")` on a class or record and register it, for example with `@EnableConfigurationProperties`. Spring matches keys to names, converts types and makes the object a bean you can inject. The annotation alone doesn't register it. It's better than many `@Value` fields when settings belong together.
*In this project:* `storage.root` → `StorageProperties(Path root)`, registered by `StorageConfig`, passed into the constructor of `LocalDiskStorageService`.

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

**Q: Does `ddl-auto: validate` catch every mismatch between entities and tables?**
A: No. It checks that every mapped table and column exists and that column types are compatible. It doesn't check nullability, lengths, defaults, constraints or indexes, and it ignores extra columns in the table. So a column that's wrongly `NOT NULL` passes validation and only fails on the first insert. Repository tests against the real database (with Flyway applied) close that gap.
*In this project:* V2 accidentally kept `error_message TEXT NOT NULL`; the app started fine. Separately, a field named `originalFileName` maps to `original_file_name` (Spring's naming strategy adds `_` before each capital), which validate *did* catch as a missing column.

**Q: What is the persistence context?**
A: Hibernate's per-session map of the entities it's managing: `(type, id)` → the object plus a snapshot of its loaded state. It gives three things: identity (one row = one Java object per session, so loading the same ID twice returns the same instance), fewer queries (`findById` checks it before running SQL), and dirty checking. In Spring it lives as long as the transaction. It isn't shared between requests; the cache shared across sessions is the opt-in second-level cache.
📖 [Concept notes: Persistence context](CONCEPT_NOTES.md#2-persistence-context)

**Q: You changed a field on an entity but never called `save()`. Does it reach the database?**
A: Yes, if the entity is **managed** (loaded inside the current transaction). At flush, which happens before commit, before affected queries, or on `em.flush()`, Hibernate compares each managed entity with its snapshot and issues `UPDATE`s for changes. That's dirty checking. If the entity is **detached** (its transaction already ended), the change is ignored unless you `save()`/merge it.
*In this project:* status changes like `video.markProcessing()` inside a `@Transactional` service method are saved automatically on commit.
📖 [Concept notes: How it works](CONCEPT_NOTES.md#23-how-it-works)

**Q: A batch job loads a million rows in one transaction and runs out of memory. Why, and how do you fix it?**
A: Every loaded entity stays in the persistence context with a snapshot of its state, so memory grows with every row, and each flush dirty-checks all of them. Fixes: process in pages and call `flush()` + `clear()` every few hundred entities; use `@Transactional(readOnly = true)` (no snapshots) or a read-only stream for reads; use a `StatelessSession` or plain JDBC for bulk writes.
📖 [Concept notes: Persistence context, at scale](CONCEPT_NOTES.md#25-at-scale)

**Q: Why does a JPA entity need a no-arg constructor, and why make it `protected`?**
A: When Hibernate loads a row it creates the object by reflection through the no-arg constructor, then sets the fields. Hibernate also creates lazy-loading **proxies**: generated subclasses of the entity whose constructor must call `super()`. The JPA spec therefore requires the constructor to be `public` or `protected`. `protected` is the narrowest level that meets the spec and works for proxies, and it stops code outside the package from creating half-initialised entities. Public is Lombok's default and common in tutorials, but it lets anyone bypass the factory or constructor that enforces the entity's rules. Private breaks proxy subclasses. Package-private isn't allowed by the spec, and proxies may live in a different class loader.
*In this project:* `Video` has `@NoArgsConstructor(access = AccessLevel.PROTECTED)` and a static factory `Video.uploaded(...)` that always starts a video as `UPLOADED`.
📖 [Concept notes: Hibernate proxies](CONCEPT_NOTES.md#33-how-it-works)

**Q: What is a Hibernate proxy?**
A: A runtime-generated subclass of an entity (built with ByteBuddy) that stands in for an entity not loaded yet. It holds only the ID and runs the `SELECT` on the first call that needs real data, then delegates to a separate real object. It's how lazy `@ManyToOne` / `@OneToOne` works. Because it's a subclass, entities can't be `final` (so records can't be entities), methods shouldn't be `final`, and `proxy.getClass()` isn't `Video.class`. `getReferenceById(id)` returns a proxy with no SQL at all.
📖 [Concept notes: Hibernate proxies and lazy loading](CONCEPT_NOTES.md#3-hibernate-proxies-and-lazy-loading)

**Q: What causes `LazyInitializationException: could not initialize proxy - no Session`?**
A: A lazy proxy or collection was touched after its session (transaction) closed, typically in a controller or during JSON serialization. Fix it by loading what's needed inside the transaction (`JOIN FETCH`, entity graph) or returning a DTO built in the service. Keeping the session open for the whole request (open-in-view) hides the problem and holds DB connections longer.
📖 [Concept notes: Problems in practice](CONCEPT_NOTES.md#34-problems-in-practice)

**Q: What is the N+1 query problem and how do you fix it?**
A: One query loads N rows, then each row's lazy (or eager) relationship triggers one more query: N+1 in total. 100 chunks → 101 queries instead of 1–2. Fixes: `JOIN FETCH` in JPQL, `@EntityGraph` on the repository method, batch fetching (`hibernate.default_batch_fetch_size`, which loads proxies in `IN (...)` groups), or DTO projections for read-heavy endpoints. Spot it by logging SQL or counting queries in tests.
📖 [Concept notes: Problems in practice](CONCEPT_NOTES.md#34-problems-in-practice)

**Q: Does `FetchType.EAGER` mean Hibernate uses a JOIN? What are the default fetch types?**
A: No. EAGER only says *when* (immediately), not *how*. `findById` uses a JOIN, but your own JPQL or derived queries load the main rows first and then run a separate `SELECT` per distinct related entity, an N+1 you never asked for. Defaults: `@ManyToOne` and `@OneToOne` are EAGER; `@OneToMany` and `@ManyToMany` are LAZY. Common practice is to make every to-one LAZY and fetch eagerly per query.
📖 [Concept notes: How it works](CONCEPT_NOTES.md#33-how-it-works)

**Q: How does Hibernate generate UUID primary keys, and which kind do you use?**
A: With `@Id @UuidGenerator(style = UuidGenerator.Style.VERSION_7)` (or `@GeneratedValue(strategy = GenerationType.UUID)` for random v4), Hibernate creates the UUID in the application during `persist`, writes it into the `id` field, and includes it in the `INSERT` at flush. So the ID is known before any SQL runs, and inserts can be batched. With `IDENTITY` (auto-increment) the database creates the ID, so Hibernate must run each `INSERT` immediately to read it back, which prevents batching. I use **v7**: its first 48 bits are a millisecond timestamp, so new IDs are roughly increasing and inserts land at the end of the index like sequential IDs, while staying globally unique and unguessable.
*Common mistake:* setting the ID yourself in the constructor. Spring Data's `save()` treats a non-null ID as an existing row and calls `merge`, which costs an extra `SELECT` before every insert.
*In this project:* `Video.id` uses UUID v7 (D18).

**Q: `EnumType.STRING` or `EnumType.ORDINAL`?**
A: `STRING`. `ORDINAL` (the default) stores the enum's position (0, 1, 2…). Inserting or reordering a constant silently changes the meaning of every existing row. `STRING` stores the name, so it's readable in SQL and only renaming a constant needs a migration.
*In this project:* `Video.status` uses `@Enumerated(EnumType.STRING)` in a `VARCHAR(30)` column.

**Q: Why avoid Lombok `@Data` on entities?**
A: It generates setters (breaking encapsulation), plus `equals`/`hashCode` over all fields (the ID changes from null to a value on save, so an entity can get "lost" inside a `HashSet`) and `toString` over all fields (it can touch lazy relationships, triggering extra queries or a `LazyInitializationException`, and loops forever on bidirectional relationships). Use `@Getter` and write the rest deliberately.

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
*In this project:* V2 first failed with `syntax error at or near "NOT"` (a stray comma: `error_message TEXT, NOT NULL`). Postgres rolled the `CREATE TABLE` back and Flyway recorded nothing, so fixing the file and restarting was enough. `Position: 372` in the error is the character offset in the statement; `Line: 1` is useless because the whole file is one statement.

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

**Q: UUID or auto-increment `BIGINT` as primary key, and does the answer change at scale?**
A: `BIGINT` is 8 bytes, sequential and compact, but guessable in URLs, and a single database sequence becomes a bottleneck and clashes once data is sharded across databases. `UUID` is 16 bytes, can be generated anywhere without coordination, and can't be guessed. At scale the size matters less than you'd think: with 2 billion chunk rows the extra 8 bytes per foreign key is ~16 GB, under 1% next to each chunk's 1.5 KB embedding. The real cost is **random v4 UUIDs**: inserts land on random B-tree index pages, which at billions of rows aren't in memory, so inserts slow down and the index bloats. **UUID v7** fixes that with a timestamp prefix (roughly increasing, like a sequence). Twitter-style **Snowflake IDs** give a time-ordered 64-bit ID but need a coordinating generator. Postgres's `uuid` type stores 16 raw bytes, not the 36-character text.
*In this project:* `videos.id` is a UUID v7 (D18): it appears in URLs, will be shared with the Python worker, and stays index-friendly at scale.

**Q: What is TOAST in Postgres?**
A: The Oversized-Attribute Storage Technique. Rows must fit in an 8 KB page, so when a row is bigger than about 2 KB, Postgres compresses its largest variable-length values (`TEXT`, `BYTEA`, `JSONB`…) and, if still too big, moves them into a hidden TOAST table in ~2 KB pieces, leaving an 18-byte pointer in the row. Queries that don't select those columns never read the TOAST data, so the main table stays fast to scan. `SELECT *` (and JPA loading a whole entity) detoasts everything. The limit is 1 GB per value.
*In this project:* transcripts (~50 KB each) get TOASTed, and they live in their own `video_transcripts` table so loading or listing videos never touches them.
📖 [Concept notes: TOAST](CONCEPT_NOTES.md#1-toast)

**Q: Should large files (videos) be stored in the database as BLOBs?**
A: Usually no. Store the file in object storage (S3, MinIO, or disk) and keep only its key and metadata in the database. In Postgres a `bytea` value is TOASTed into thousands of ~2 KB pieces (a 500 MB video becomes ~250,000 rows), capped at 1 GB, and through JPA arrives as one `byte[]` in heap memory. Large blobs also bloat backups and replicas (at 10M videos, petabytes), use the most expensive storage tier, and can't serve byte ranges for video streaming. Object storage is cheap, built for big files, and supports range requests. The price is consistency across two systems (orphan files if the DB insert fails), which you handle in code plus a cleanup job. BLOBs are reasonable for small files that must change atomically with their row (thumbnails, small documents).
*In this project:* files go on local disk behind `StorageService` (D6), later MinIO; `videos.storage_key` points to the file.
📖 [Concept notes: TOAST, at scale](CONCEPT_NOTES.md#16-at-scale)

**Q: Why store a video's file size in the database, and why as `BIGINT` bytes?**
A: So the size is answerable without touching storage: per-user quota or stats is one `SUM(file_size_bytes)` query instead of one storage API call per file (thousands of HEAD requests on S3); the worker can compare it with the downloaded file to detect truncation; and the API can return it directly. Bytes are the exact base unit (no rounding, no MB = 1000² vs 1024² ambiguity) and are what `MultipartFile.getSize()` returns as a `long`. `INTEGER` is 32-bit and maxes out at ~2 GB, so `BIGINT` (64-bit, matching Java `long`) is needed, and Hibernate's `validate` checks that the types match.
*In this project:* `videos.file_size_bytes BIGINT`. The upload limit check in step 2.6 uses the incoming request's size; the column serves everything after the upload.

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
*In this project:* the generated `BackendApplicationTests.contextLoads()` is an integration test. It starts everything, against a Testcontainers Postgres, so it needs Docker Desktop running.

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
A: start.spring.io generates `@SpringBootTest class ...ApplicationTests { @Test void contextLoads() {} }`. The body is empty, but `@SpringBootTest` starts the whole application context first: all beans, the datasource, Flyway, Hibernate validation. If any of that fails, the test fails. It's a smoke test for "does the app start at all?" It's the slowest test and needs the real infrastructure (here, Postgres in a container).
*In this project:* it imports `TestcontainersConfiguration`, so it runs on a throwaway Postgres (D20). `mvnw test` reports 6 tests after step 2.2.

**Q: Why not use H2 for repository tests?**
A: You'd be testing a different database from production. H2 has a different SQL dialect, types and behaviour, and it lacks Postgres features like extensions (pgvector), so tests can pass on H2 and fail on Postgres, or the reverse. Testcontainers runs the real engine, same image and version as production, in a throwaway container.
*In this project:* V1 runs `CREATE EXTENSION vector`, which H2 can't do at all (D20).
📖 [Concept notes: Where the test database comes from](CONCEPT_NOTES.md#53-where-the-test-database-comes-from)

**Q: What is Testcontainers and how does it plug into Spring Boot?**
A: A Java library that starts real dependencies (Postgres, RabbitMQ, Redis…) in Docker containers for the duration of the tests, on random ports, and removes them afterwards (a helper container, Ryuk, cleans up even after a crash). In Spring Boot you declare the container as a `@Bean` with `@ServiceConnection`; Boot reads the container's URL and credentials and builds the `DataSource` from them, so no properties are needed. Putting the container in a shared `@TestConfiguration` and relying on Spring's test-context cache means it starts once per cached context, not once per test.
📖 [Concept notes: How Testcontainers works](CONCEPT_NOTES.md#54-how-testcontainers-works)

**Q: What does `@DataJpaTest` give you?**
A: A slice test with only the JPA layer: entities, repositories, `EntityManager`, `DataSource`, Flyway. No web layer or services. Each test runs in a transaction that's rolled back afterwards, so tests are isolated. It can replace the datasource with an embedded database. Since Spring Boot 3.4 the default (`Replace.NON_TEST`) leaves a `@ServiceConnection` container alone; `@AutoConfigureTestDatabase(replace = NONE)` turns replacement off completely, and older versions needed it for Testcontainers.
📖 [Concept notes: @DataJpaTest](CONCEPT_NOTES.md#55-datajpatest)

**Q: Your repository test saves an entity and reads it back, and passes. Why might it still be testing nothing?**
A: In one transaction, `save()` only queues the `INSERT` and `findById()` returns the same object from the persistence context, so no SQL runs at all, and the rolled-back transaction never flushes. Use `saveAndFlush()` (forces the `INSERT`, so constraint errors surface) and `entityManager.clear()` before reading, then assert the loaded object `isNotSameAs` the saved one.
📖 [Concept notes: The persistence-context trap](CONCEPT_NOTES.md#56-the-persistence-context-trap-saveandflush--clear)

**Q: How does Spring Data JPA implement a repository you only declared as an interface?**
A: At startup it finds interfaces extending `Repository` and generates a proxy backed by `SimpleJpaRepository`, which uses the `EntityManager`. CRUD methods come from there; derived query methods (`findByStatus`) are parsed from the method name into JPQL; `@Query` covers the rest. Its methods are transactional, and `save()` picks `persist` or `merge` based on whether the ID is null.
📖 [Concept notes: What a Spring Data repository is](CONCEPT_NOTES.md#51-what-a-spring-data-repository-is)

**Q: What happens when you run `mvnw test`?**
A: Maven compiles the main code, then the test code, then its Surefire plugin starts JUnit. JUnit finds the `@Test` methods, creates a new instance of the test class for each one, lets Spring prepare a context if the class asks for one, and runs the method. Returning normally is a pass, an `AssertionError` is a failure, and any other exception is an error.
📖 [Concept notes: What `mvnw test` does](CONCEPT_NOTES.md#72-what-mvnw-test-does)

**Q: What is a mock, and when don't you need one?**
A: A mock is a programmable stand-in for a **dependency** of the class under test. You need one when the real dependency is slow, external or hard to control. A class with no dependencies is tested with a real object.
*In this project:* `VideoTest` uses a real `Video`, so nothing is mocked. `VideoService` (step 2.4) will get a mocked repository and storage.
📖 [Concept notes: Mock or real object](CONCEPT_NOTES.md#74-mock-or-real-object)

**Q: Why does Spring cache test contexts?**
A: Starting a context is the slow part, so Spring reuses one for every test class with the same configuration. Different annotations, properties or mocked beans create a new context. For fast suites, keep configurations few and shared.
*In this project:* the JPA slice and the full app are two contexts, so one run starts two Postgres containers.
📖 [Concept notes: Contexts and containers](CONCEPT_NOTES.md#75-contexts-and-containers)

**Q: How do you test a private method?**
A: Through the public method that uses it. Tests should check what a class does, not how, so you can rename or rewrite private code without breaking them. If a private method seems to need its own tests, it may belong in its own class.
*In this project:* the root-folder check in `resolve` is tested by calling `load("../secret.txt")`.

**Q: How do you test that a method throws, and what can go wrong?**
A: Catch the exception in the Act step and check it in the Assert step, or use `assertThatThrownBy`. An exception that leaves the test method marks the test as an error. Check the message as well as the type, or the test can pass for the wrong reason.
*In this project:* without the check in `resolve`, `load("../secret.txt")` would still throw a `StorageException` because the file is missing. Asserting on `"Invalid storage key"` proves it was the check.

**Q: In Mockito, what's the difference between `when` and `verify`?**
A: `when(...)` goes before the call and sets a rule: if this is called, return or throw that. `verify(...)` goes after it and checks that a method was called a given number of times with given arguments. A mock is a log of calls, not a real object with state, so ask "which calls were made?", not "what's the state now?".
*In this project:* when `save` fails, `VideoServiceTest` verifies `delete("videos/abc.mp4")` was called once. `verify(storageService, times(0)).store(...)` would fail, because the file was stored before it was deleted and the log keeps both calls. That the file is really gone is proved with real storage in `LocalDiskStorageServiceTest`.
📖 [Concept notes: Mock or real object](CONCEPT_NOTES.md#74-mock-or-real-object)

**Q: Why avoid wildcard (`*`) imports?**
A: Explicit imports show where each name comes from and avoid clashes, such as `List` in both `java.util` and `java.awt`. It's about readability; wildcards don't slow the app down.

---

## 10. Most-asked questions: follow-ups and at scale

The main answers are in the sections above, or on the revision notes page for topics not built yet. These are the questions an interviewer is likely to ask next.

### Project in 2 minutes
Say "I'm building" for any part that isn't done yet.
1. **Problem:** finding one explanation in a long video means scrubbing through it; ShrutaBodha answers questions from the transcript, with timestamps.
2. **Flow:** upload stores the file, saves a row, queues a job, returns 202. A Python worker transcribes, chunks and embeds. A question is embedded with the same model, the closest chunks come from pgvector, and the LLM answers only from them.
3. **Decisions:** modular monolith by feature; a queue because transcription takes minutes; Postgres for data and vectors; storage and AI behind interfaces.
4. **Hard part:** two systems staying consistent (duplicate messages, a crash between saving and publishing), so the worker is idempotent.
5. **Next:** outbox, workers scaled on queue length, direct uploads to object storage.

### Background jobs
- **Why not `@Async`?** The job lives in memory, so a restart loses it. A durable queue keeps it and workers scale separately.
- **Polling or WebSockets?** Polling is fine for minutes-long jobs; server-sent events or WebSockets for live updates.
- **At scale:** more workers as the queue grows, per-user limits, pre-signed URLs so files skip the API.

### Modular monolith
- **When to split?** When a module must scale, deploy or fail independently, or another team owns it.
- **What gets harder?** Network calls, eventual consistency, tracing across services.
- **At scale:** many stateless copies behind a load balancer; the database is usually the first bottleneck.

### Virtual threads
- **Faster code?** No, they help when threads wait on I/O. CPU work is still limited by cores.
- **Pinning?** On Java 21, blocking inside `synchronized` holds the OS thread; use `ReentrantLock`. Java 24 fixed most cases.
- **At scale:** the database connection pool becomes the limit.

### UUID keys
- **Why are random ones slow?** A B-tree is sorted, so each insert hits a different page: disk reads and page splits once the index outgrows memory.
- **Is an unguessable ID enough security?** No, still check authorization.

### Files outside the database
- **File saved but insert failed?** Delete it straight away if possible, plus a scheduled orphan cleanup.
- **Why save the file first?** An orphan file wastes space; a row with no file is a broken video.
- **At scale:** multipart uploads to object storage, a CDN for playback.

### `@SpringBootApplication` and auto-configuration
- **`@Component` vs `@Bean`?** On your own class, found by scanning, vs on a method for classes you can't annotate or need to configure.
- **Are beans thread-safe?** Not automatically: singletons are shared by all requests, so keep them stateless.
- **Override an auto-configured bean?** Define your own; `@ConditionalOnMissingBean` backs off.

### `@Transactional`
- **What rolls back?** Unchecked exceptions and errors by default; checked ones need `rollbackFor`.
- **`REQUIRED` vs `REQUIRES_NEW`?** Join or start one, vs pause the current one and commit separately.
- **At scale:** keep it short, no slow API calls or uploads inside, or the connection pool runs out.

### Persistence context and dirty checking
- **Flush vs commit?** Flush sends SQL and can be rolled back; commit is permanent.
- **Two users update the same row?** Last write wins. A `@Version` column makes the second one fail, so retry or return 409.
- **At scale:** page, `flush()` + `clear()`, `readOnly = true` for reads.

### N+1 and lazy loading
- **How do you detect it?** SQL logs, a query-count test, or one short query repeated in a request.
- **`JOIN FETCH` with paging?** For collections, Hibernate may load everything and page in memory. Page the IDs first, or use batch fetching.
- **Why not EAGER to fix `LazyInitializationException`?** Every query pays for it and it can cause N+1. Map to a DTO inside the transaction.
- **At scale:** 100 extra queries at 500 requests/s is 50,000 extra queries/s.

### Flyway
- **Rename a column with no downtime?** Add new, write both, copy old data, switch reads, drop the old one in a later release.
- **Roll back?** Usually a new migration that reverses the change.
- **At scale:** `CREATE INDEX CONCURRENTLY` (outside a transaction), batched data copies.

### Testing and injection
- **Mock vs spy?** Full stand-in vs a wrapper around a real object.
- **100% coverage?** Not the goal: it shows lines ran, not that results were checked.
- **Two beans of one type?** `@Primary` or `@Qualifier`.
- **At scale:** fast tests on every push, slow ones in a separate CI stage, reuse Spring contexts.

### Idempotency and the outbox
- **Why not exactly-once delivery?** A consumer can finish and crash before acknowledging, and the broker can't tell.
- **Two workers, same video?** Claim it in one statement: `UPDATE ... WHERE id = ? AND status = 'QUEUED'`; continue only if one row changed. Add a timeout for a worker that dies.
- **Why not publish inside the transaction?** The message can go out and the commit then fail.
- **Can an outbox send duplicates?** Yes, so the consumer must be idempotent.
- **At scale:** `FOR UPDATE SKIP LOCKED` for several publishers, or Debezium.

---

## 11. Design and file storage

**Q: Why put file storage behind an interface?**
A: The caller depends on "something that stores files", not on a disk. A new implementation can replace the old one without changing the caller. That's the Strategy pattern plus Dependency Inversion, and it makes the caller easy to test with a mock.
*In this project:* `VideoService` only knows `StorageService`. `LocalDiskStorageService` can later be replaced by a MinIO or S3 version. No `Path`, `File` or `IOException` appears in the interface.
📖 [Concept notes: Storing files](CONCEPT_NOTES.md#9-storing-files-storageservice-and-videoservice)

**Q: What is path traversal and how do you prevent it?**
A: An attack where a file name such as `../../secret.txt`, or a full path, escapes the intended folder. Generate file names yourself, and before touching a file, normalize the path and check it's still inside the root folder.
*In this project:* `resolve` does `root.resolve(key).normalize()` and then `startsWith(root)`. Java's `Path.resolve` ignores the root completely if the key is an absolute path, so starting from the root isn't enough.
📖 [Concept notes: Path traversal](CONCEPT_NOTES.md#94-path-traversal)

**Q: The file and the database row must both be saved. What if one fails?**
A: A disk and a database can't share one transaction, so choose the order and clean up. Save the file first: if that fails, no row is written. If the insert then fails, delete the file and rethrow.
*In this project:* `VideoService.upload` calls `store`, then `save`, with a `catch` that deletes the file.
*Follow-up:* if the app crashes in between, the `catch` never runs, so large systems also run a job that removes files with no row.
📖 [Concept notes: Two systems, no shared transaction](CONCEPT_NOTES.md#95-two-systems-no-shared-transaction)

**Q: `Video.uploaded(...)` and `videoService.upload(...)`: why both?**
A: The entity method creates a correct object in memory and touches nothing else. The service method coordinates the steps: store the file, create the object, save the row, handle failure. Entities protect their own rules; services coordinate.
📖 [Concept notes: Entity and service roles](CONCEPT_NOTES.md#93-entity-and-service-roles)

**Q: Why does the service take an `InputStream` and plain values instead of `MultipartFile`?**
A: `MultipartFile` is a web class. With plain values the service works the same for a controller, a test or a queue consumer. A stream also keeps memory flat, while a `byte[]` would load a whole 2 GB video.
*In this project:* the controller (2.5) will call `upload(file.getInputStream(), file.getOriginalFilename(), file.getContentType(), file.getSize())`.

**Q: What is a content type, and can you trust it?**
A: The MIME type of the data, such as `video/mp4`. The browser sends it with the upload, and you send it back when serving the file. The client can send any value, so treat it as a first check, not proof.
*In this project:* `videos.content_type`, passed through from the caller and never hard-coded.

**Q: Tell me about a small bug that gave no error.**
A: `store(content, extension)` was called twice in `VideoService.upload`. The first call read the stream to the end, so the second wrote an empty file that no row pointed to. Nothing failed. A stream can normally be read only once, and a mock test that checks `store` was called exactly once would catch it.

---

## 12. Web layer and patterns in use

📖 Details for this section: [Concept notes: The upload API](CONCEPT_NOTES.md#10-the-upload-api-and-patterns-in-use)

**Q: Which design patterns have you used so far?**
A: Strategy (`StorageService`), Dependency Injection (constructors), static factory methods (`Video.uploaded`, `VideoResponseDTO.from`), Repository (`VideoRepository`), DTO (`VideoResponseDTO`) and Proxy (Spring builds the repository).
*Trap:* a static factory method isn't the classic Factory Method pattern, where subclasses decide which object to create.

**Q: What is a DTO, and why not return the entity?**
A: A class that only carries data between two places. Returning the entity exposes internal fields and ties the API to the table, so renaming a field breaks clients.
*In this project:* `VideoResponseDTO` sends `id`, `originalFilename` and `status`, and hides `storageKey` and `errorMessage`. It's a record: immutable and no boilerplate. `Video` stays a class because JPA entities can't be records.

**Q: `@Controller` vs `@RestController`, and what does `@ResponseBody` do?**
A: `@RestController` is `@Controller` plus `@ResponseBody`. `@ResponseBody` writes the returned object into the reply as JSON; without it, Spring treats a returned string as a page name. `@ResponseStatus` sets the status number, and `@RequestBody` turns incoming JSON into an object.

**Q: What is `multipart/form-data`?**
A: A request format with several parts, used for file uploads. Spring gives each file as a `MultipartFile` with its stream, name, type and size. Read it with `getInputStream()`; `getBytes()` loads the whole file into memory.
*In this project:* the upload comes in as multipart and the reply goes out as JSON.

**Q: 200, 201 or 202 for an upload?**
A: 200 means finished, 201 means created and ready, 202 means received while work continues. Upload returns 202 because transcription runs in the background.

**Q: Why start API addresses with `/api`?**
A: It's a convention. It separates the API from web pages and lets security and routing use one rule, `/api/**`. Use plural nouns and let the HTTP method say the action: `POST /api/videos`. Add `/v1` when outside clients depend on it.

**Q: An upload fails with 413. What do you check?**
A: The size limits, `spring.servlet.multipart.max-file-size` (default 1 MB) and `max-request-size` (default 10 MB), and then any proxy in front.
*In this project:* the limit was set but ignored, because `servlet:` was at the left edge of the YAML instead of under `spring:`.

**Q: `@Mock` or `mock(...)` vs `@MockitoBean`?**
A: `mock(...)` creates a fake you pass in yourself. `@MockitoBean` also puts it into the Spring context, so Spring can inject it.
*In this project:* `VideoServiceTest` builds the service with `new`, so it uses `mock(...)`. In `VideoControllerTest`, Spring builds the controller, so it uses `@MockitoBean`.

**Q: What is separation of concerns?**
A: Each part of the code has one kind of job and doesn't know how the others do theirs. A quick test: if one thing changes, you should open one class.
*In this project:* the controller handles HTTP, `VideoService` the rules, `StorageService` files, `VideoRepository` the database. The controller unpacks `MultipartFile` into plain values on the way in and turns `Video` into `VideoResponseDTO` on the way out, so web types never reach the service.
📖 [Concept notes: Separation of concerns](CONCEPT_NOTES.md#111-separation-of-concerns)

**Q: How do you handle errors in a REST API?**
A: The service throws exceptions named after the problem. One `@RestControllerAdvice` class maps each to a status code and a consistent body, such as Spring's `ProblemDetail`. Controllers need no `try/catch`.
*In this project:* `InvalidVideoException` → 400, `UnsupportedVideoTypeException` → 415, in `GlobalExceptionHandler`.
*Follow-up:* `@ResponseStatus` on the exception is quicker, but it puts HTTP into business code and spreads the status codes over many classes.
📖 [Concept notes: Global exception handling](CONCEPT_NOTES.md#112-global-exception-handling)

**Q: Does a global exception handler cover exceptions from the service and storage layers?**
A: Yes, if they started from a web request. The exception travels up from storage to service to controller, and Spring gives it to the handler. A lower layer catches it itself only when it can do something useful, such as wrapping it or cleaning up. Background jobs have no controller, so they need their own handling.
*In this project:* `LocalDiskStorageService` wraps `IOException`, `VideoService` deletes the orphan file and rethrows, and everything else lets it go up.

**Q: Which error details do you send to the client?**
A: For a user error (4xx), the message, because it helps them fix it. For a server error (5xx), a general message, with the full exception in the log, so internals don't leak.
*In this project:* an empty file returns "The file is empty"; a `StorageException` returns a general 500 and is logged with its cause.

**Q: When do you use `verifyNoInteractions`?**
A: When nothing at all should be called on a mock, for example when bad input is rejected early. To check one particular call, use `verify` with `times(n)`.
*In this project:* `rejectsEmptyFile` checks that neither the storage nor the repository was touched.

**Q: When does an exception need a cause, and when an empty constructor?**
A: Pass the cause when you throw inside a `catch`, because there's an original error to keep. Inside an `if` there isn't one, so a message is enough. An empty constructor isn't useful for exceptions, because it says nothing about what went wrong. JPA entities do need one.
*In this project:* `StorageException` has both constructors, because `store` throws from a `catch` and `resolve` from an `if`. `InvalidVideoException` only has the message one.

**Q: How do you avoid over-engineering?**
A: Add a layer only when it solves a problem you can name. Unused code and options wait until something needs them (YAGNI, "You Aren't Gonna Need It").
*In this project:* `StorageService` is an interface because S3 is planned. `VideoService` has no interface, because it has one implementation and no reason for another. The app is one deployable, not microservices.

**Q: What is a guard clause?**
A: A check at the top of a method that leaves early on bad input, so the main logic isn't nested and nothing needs undoing.
*In this project:* `upload` checks for an empty file and a non-video before `store` runs. A *missing* file is already rejected by Spring with 400; an *empty* one (0 bytes) isn't, so we check it.

**Q: How do you design a list endpoint?**
A: Always paged, with a page number, a size with a maximum, a fixed sort order and the totals in the reply. Offset is `page × size`. An unlimited list works in testing and fails when the data grows.
*In this project:* `GET /api/videos?page=0&size=20` uses `PageRequest.of(page, size, Sort.by("id").descending())`. UUID v7 IDs start with the time, so that's newest first. `VideoPageDTO` carries the videos, `totalVideos` and `totalPages`.
*At scale:* a large offset is slow, because Postgres reads and discards the skipped rows. Keyset paging ("20 videos older than this ID") stays fast.
📖 [Concept notes: Pagination](CONCEPT_NOTES.md#122-pagination)

**Q: What is `Optional` and why does `findById` return it?**
A: A box that holds a value or is empty. It makes "not found" visible in the type, so the caller has to deal with it instead of hitting a `NullPointerException`.
*In this project:* `getVideo` checks `found.isEmpty()` and throws `VideoNotFoundException`, which becomes 404.

**Q: `@PathVariable` vs `@RequestParam`?**
A: `@PathVariable` reads part of the address and usually identifies one thing: `/api/videos/{id}`. `@RequestParam` reads `?name=value` or form data and usually filters or pages: `?page=0&size=20`.

**Q: A user asks for someone else's video. 403 or 404?**
A: 404. A 403 confirms that the video exists. Take the user's ID from the token, never from the request.
*In this project:* planned for the login step. An empty list, on the other hand, is a normal 200 with `[]`.

**Q: The service test and the controller test both cover "not found". Isn't that a duplicate?**
A: No. The service test proves the exception is thrown. The controller test proves it becomes a 404. Remove the check in the service and only the first fails; remove the handler method and only the second fails.
