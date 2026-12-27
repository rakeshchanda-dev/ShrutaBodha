# ShrutaBodha: Concept Notes

Detailed notes on concepts that came up while building ShrutaBodha. `INTERVIEW_PREP.md` holds the short, say-it-out-loud answers; each one links here (📖) when there's a deeper explanation.

Each note follows the same order: what it is → why it exists → how it works → in this project → at scale → common mistakes.

## Contents
1. [TOAST: how Postgres stores large values](#1-toast)
2. [Persistence context (Hibernate's first-level cache)](#2-persistence-context)
3. [Hibernate proxies and lazy loading](#3-hibernate-proxies-and-lazy-loading)
4. [Command reference: Docker, Postgres, Maven, Git, Windows](#4-command-reference)
5. [Spring Data repositories and testing them with Testcontainers](#5-spring-data-repositories-and-testcontainers)
6. [Access modifiers cheat sheet (living)](#6-access-modifiers-cheat-sheet)
7. [How a test run works](#7-how-a-test-run-works)
8. [Checked and unchecked exceptions](#8-checked-and-unchecked-exceptions)
9. [Storing files: StorageService and VideoService](#9-storing-files-storageservice-and-videoservice)
10. [The upload API and patterns in use](#10-the-upload-api-and-patterns-in-use)
11. [Layers, errors and validation](#11-layers-errors-and-validation)
12. [Reading videos: get by ID and pagination](#12-reading-videos-get-by-id-and-pagination)

---

## 1. TOAST

### 1.1 What it is
TOAST (The Oversized-Attribute Storage Technique) is how PostgreSQL stores column values that are too big to fit in a normal row: long `TEXT`, `VARCHAR`, `BYTEA`, `JSONB`, arrays. It happens automatically. You never write SQL for it.

### 1.2 Why it exists
Postgres stores table data in **pages** of 8 KB, and a row must fit inside one page. Without TOAST, no row could ever be bigger than 8 KB, so a 50 KB transcript couldn't be stored at all.

TOAST also keeps the main table **small**. If big values sat inside the rows, every query scanning the table would have to read those bytes too, even queries that never look at them.

### 1.3 How it works
1. When a row is bigger than about **2 KB** (the TOAST threshold), Postgres tries to make it smaller.
2. **Step one: compress.** The largest variable-length values are compressed (`pglz` by default; `lz4` is available from Postgres 14 and is faster).
3. **Step two: move out of line.** If the row is still too big, the largest values are moved into a hidden side table, `pg_toast.pg_toast_<table oid>`. There, each value is cut into pieces of about 2 KB, and each piece is one row in the TOAST table.
4. The main row keeps only an **18-byte pointer** to those pieces.
5. When a query selects that column, Postgres fetches the pieces, joins them back together and decompresses them. This is called **detoasting**.

```
videos_with_blob (main table)             pg_toast_16384 (TOAST table)
+------+---------+---------------+        +----------+-----------+--------------+
| id   | name    | data          |        | chunk_id | chunk_seq | chunk_data   |
| 3f2a | talk.mp4| → pointer ────┼──────► | 9001     | 0         | ~2 KB bytes  |
+------+---------+---------------+        | 9001     | 1         | ~2 KB bytes  |
                                          | ...      | ...       | ...          |
                                          | 9001     | 249999    | ~2 KB bytes  |
                                          +----------+-----------+--------------+
```
A 500 MB video in a `bytea` column becomes about **250,000 TOAST rows**.

**Storage strategies per column** (`\d+ table` shows them in the "Storage" column):

| Strategy | Compress? | Move out of line? | Default for |
|---|---|---|---|
| `PLAIN` | no | no | fixed-size types (`INTEGER`, `UUID`, `TIMESTAMPTZ`) |
| `MAIN` | yes | only as a last resort | rare |
| `EXTERNAL` | no | yes | useful for data that doesn't compress (already-compressed media) |
| `EXTENDED` | yes | yes | `TEXT`, `VARCHAR`, `BYTEA`, `JSONB` |

You can change it: `ALTER TABLE t ALTER COLUMN c SET STORAGE EXTERNAL;`

**Hard limit:** 1 GB per value.

### 1.4 What it means for queries
- **A query that doesn't select a TOASTed column never touches the TOAST table.** `SELECT id, status FROM video_transcripts` stays fast even if every `full_text` is 100 KB.
- **`SELECT *` detoasts everything.** That's one reason to avoid `SELECT *` on tables with big columns.
- **An `UPDATE` that doesn't change the big column** reuses the same TOAST pointer, so the 100 KB isn't rewritten.
- **JPA/Hibernate loads every mapped column of an entity.** Loading an entity with a big `TEXT` field always detoasts it. That's a design reason to put big values in their own table (see 1.5).

Useful checks:
```sql
SELECT pg_column_size(full_text) FROM video_transcripts;        -- stored size of one value (after compression)
SELECT pg_size_pretty(pg_total_relation_size('video_transcripts')); -- table + indexes + TOAST
```

### 1.5 In this project
- `videos` has no big columns (`error_message` is `TEXT` but usually short), so its rows stay small and fast to scan.
- `video_transcripts.full_text`: a one-hour talk is about 9,000 words ≈ **50 KB**, so it will be compressed and TOASTed. The blueprint puts transcripts in **their own table** rather than as a column on `videos`. Listing videos, or loading a `Video` entity, never touches the transcript.
- Video files are **not** stored in Postgres at all (no `bytea`). They go to storage behind `StorageService` (D6).

### 1.6 At scale
- 10 million transcripts × 50 KB ≈ **500 GB**, almost all of it in TOAST tables. The main `video_transcripts` table stays small, so lookups by ID stay fast.
- Storing videos as `bytea` at that scale would mean petabytes inside the database: every backup, replica and restore carries them. That's why media goes to object storage (S3/MinIO) and the database keeps a key.
- Compression costs CPU on every write and detoast. For hot, frequently read large values, teams sometimes switch to `lz4` or `EXTERNAL`.

### 1.7 Common mistakes and misconceptions
- **"`TEXT` is slower than `VARCHAR(n)`."** Not in Postgres: both use the same storage. `VARCHAR(n)` only adds a length check.
- **"Big columns slow down every query."** Only queries that select them.
- **Storing files as `bytea` through JPA.** The whole value is detoasted on the server and arrives in Java as one `byte[]`, all in memory at once.
- **Forgetting TOAST in size estimates.** `pg_relation_size` excludes TOAST, while `pg_total_relation_size` includes it.

---

## 2. Persistence context

### 2.1 What it is
The persistence context is Hibernate's **in-memory record of the entities it's currently managing**, for one session (one unit of work). It's often called the **first-level cache**. It's basically a map:

```
(entity type, id)  →  the Java object  +  a snapshot of its state when it was loaded
(Video, 3f2a…)     →  Video@1a2b        +  {status=UPLOADED, size=1000, ...}
```

In JPA you reach it through the `EntityManager`. In Spring you normally don't touch it directly: repositories use it for you.

### 2.2 Why it exists
It solves three problems:
1. **Identity:** within one session, one database row maps to exactly one Java object. Load video `3f2a` twice and you get the same instance (`a == b` is `true`), so two copies can't drift apart.
2. **Fewer queries:** `findById` for an ID that's already loaded returns the cached object with no SQL.
3. **Automatic change tracking (dirty checking):** you change fields on a loaded entity, and Hibernate works out the `UPDATE` itself. You don't write SQL or call `save()`.

### 2.3 How it works

**Entity states.** Every entity object is in one of four states:

| State | Meaning | Example |
|---|---|---|
| **Transient** | New object, Hibernate doesn't know it | `Video.uploaded(...)` before saving |
| **Managed** | In the persistence context, changes are tracked | after `save()` or after loading |
| **Detached** | Was managed, but the session closed or it was evicted; changes are ignored | the `Video` a controller gets back after the service's transaction ended |
| **Removed** | Scheduled for `DELETE` at the next flush | after `delete()` |

**Loading:**
- `em.find` / `findById` **checks the persistence context first**. If found, no SQL runs.
- A query (JPQL, derived methods like `findByStatus`, native SQL) **always runs SQL**. For each returned row, if that entity is already managed, Hibernate keeps the **existing object and its current in-memory state** rather than overwriting it with the row from the database.

**Dirty checking and flush.** When an entity is loaded, Hibernate stores a snapshot of its field values. At **flush** time, it compares every managed entity with its snapshot and generates an `UPDATE` for each one that changed.

A flush happens:
- just before the transaction **commits**,
- before a query whose results could be affected by pending changes (flush mode `AUTO`),
- when you call `em.flush()` (or `saveAndFlush`).

**Write-behind.** `persist`/`save` doesn't necessarily run the `INSERT` immediately. Hibernate queues it and sends the SQL at flush. That's what makes JDBC batching possible.

**Scope in Spring.** The persistence context lives as long as the **transaction**:
- With `@Transactional` on a service method, everything inside that method shares one persistence context.
- **Without** `@Transactional`, each repository call runs in its own short transaction (Spring Data's repository methods are transactional themselves). So two repository calls in one service method get **two different persistence contexts**. The entity you got from the first call is already **detached**, and changing it does nothing.

```java
@Transactional
public void startProcessing(UUID id) {
    Video video = videoRepository.findById(id).orElseThrow(); // SELECT, now managed
    video.markProcessing();                                   // only changes a field
}   // commit → flush → dirty check sees status changed → UPDATE videos SET status=... 
    // no save() call needed
```

### 2.4 In this project
- **Status updates** (Phase 3 onwards): load the `Video`, call `markProcessing()` / `markCompleted()`, and let the transaction commit. Dirty checking writes the `UPDATE`.
- **Loading many chunks of one video**: all chunks point to the **same** `Video` instance, because of identity (one object per row per session).
- **`Video.getId()` after `save()`** is already filled in: the UUID was assigned during `persist`, before any SQL ran.

### 2.5 At scale
- **It's per transaction, not shared.** Each request (thread) has its own persistence context. It isn't a cache between users. A cache shared across sessions is the **second-level cache**: it's opt-in, and with several app instances it needs a distributed cache or has to accept stale data. It's used only for read-mostly data.
- **Memory grows with every managed entity.** Each one is kept together with its snapshot, so roughly twice the memory. A batch job that loads 1 million rows in one transaction can run out of heap, and each flush gets slower because dirty checking compares every managed entity.
  - **Fix:** process in pages and call `em.flush(); em.clear();` every N entities (e.g. 500), or stream with a read-only query, or use a `StatelessSession` / plain JDBC for bulk work.
- **Read-only endpoints:** `@Transactional(readOnly = true)` tells Hibernate not to keep snapshots or dirty-check, which saves memory and CPU on high-traffic reads.
- **Keep transactions short.** A transaction holds a database connection from the pool (HikariCP's default is 10 connections). Long transactions mean big persistence contexts **and** requests waiting for a free connection.

### 2.6 Common mistakes
- **Expecting changes to a detached entity to be saved.** If the transaction is over, nothing tracks it. Call `save()`, which merges it back, or make the change inside a transaction.
- **Surprise updates.** Changing a managed entity "just to compute something" gets written to the database at commit.
- **Bulk queries bypass it.** `@Modifying @Query("update Video v set v.status = ...")` runs SQL directly. Entities already in the persistence context keep their old values. Use `@Modifying(clearAutomatically = true)` or reload them.
- **Calling `save()` on an already managed entity** is harmless but unnecessary, and it hints that the developer doesn't know about dirty checking.
- **Stale reads inside a long transaction.** `findById` returns the cached object even if another transaction changed the row since. Use `em.refresh(entity)` when you need the latest data.

---

## 3. Hibernate proxies and lazy loading

### 3.1 What it is
A **proxy** is a stand-in object Hibernate puts in place of an entity it hasn't loaded yet. It holds only the ID, looks like the real entity to your code, and runs the `SELECT` the first time you ask it for real data. This is how **lazy loading** works for `@ManyToOne` / `@OneToOne` relationships.

### 3.2 Why it exists
Without it, the choice is **eager loading**: loading an entity immediately loads everything it points to.
- You pay for data you don't use (the RAG search needs chunk text, not the video row).
- It cascades: chunk → video → user → subscription…
- Eager collections explode: 50 videos × 200 chunks = 10,000 chunk rows (~15 MB with embeddings) for one list page.

### 3.3 How it works
```java
@ManyToOne(fetch = FetchType.LAZY)
Video video;
```
```java
VideoChunk chunk = chunkRepository.findById(id).get(); // SELECT only from video_chunks
Video v = chunk.getVideo();   // returns the proxy, no SQL
v.getId();                    // no SQL: the proxy knows the ID
v.getStatus();                // first real access → SELECT * FROM videos WHERE id = ?
```

**If you wrote a proxy by hand**, it would be plain Java: a subclass that overrides the getters and loads the real object on first use.

```java
class LazyVideo extends Video {
    private final UUID id;
    private final Session session;
    private Video real;                       // null until first needed

    LazyVideo(UUID id, Session session) {
        super();                              // calls Video(): must not be private
        this.id = id;
        this.session = session;
    }

    private Video real() {
        if (real == null) {
            real = loadFromDb(session, id);   // SELECT * FROM videos WHERE id = ?
        }
        return real;
    }

    @Override public UUID getId()                { return id; }                         // no SQL
    @Override public VideoStatus getStatus()     { return real().getStatus(); }         // SQL on first call
    @Override public String getOriginalFilename(){ return real().getOriginalFilename(); }
}
```

Hibernate can't ship a hand-written `LazyVideo` for every entity, because it doesn't know your classes in advance. So **at runtime** it generates this same kind of class for each entity with ByteBuddy, a library that writes `.class` bytecode in memory and loads it into the JVM (what `javac` would have produced, just created while the app runs). Java's built-in `java.lang.reflect.Proxy` can't be used: it only works for interfaces, and `Video` is a class.

**Runtime flow:**
1. Hibernate loads a chunk row and sees `video_id = 3f2a…`.
2. It creates an instance of the generated subclass. Its constructor calls `super()`, which is `Video()`, so that constructor must be `protected` or `public`.
3. It stores the ID (and a link to the session) in the proxy, then sets `chunk.video = proxy`.
4. You call `getStatus()`. The overridden method sees "not loaded", runs the `SELECT`, builds a **separate, real** `Video` the normal way, keeps it, and returns `real.getStatus()`.
5. Later calls reuse the stored real object, with no more SQL.

Simplified shape of what Hibernate generates:

```java
class Video$HibernateProxy$x7Kq extends Video implements HibernateProxy {
    private final LazyInitializer initializer;     // ID + the open session
    Video$HibernateProxy$x7Kq() { super(); }       // needs a non-private Video()
    @Override public VideoStatus getStatus() {
        return initializer.getImplementation()      // loads the real Video once
                          .getStatus();             // then delegates to it
    }
}
```

Key facts:
- **It `extends` the entity**, which is why it fits in a `Video` field.
- **Its constructor calls `super()`**, which is why the entity's no-arg constructor must be **`public` or `protected`** (JPA spec). We use `protected`, the narrowest level that works.
- **It delegates to a separate real object.** The proxy's own fields stay `null` forever.
- So: **the entity class can't be `final`** (records can't be entities), and **methods shouldn't be `final`**, or calls skip the proxy's logic and read its empty fields.

**Default fetch types:**

| Annotation | Default | Lazy mechanism |
|---|---|---|
| `@ManyToOne`, `@OneToOne` | **EAGER** | entity proxy (subclass) |
| `@OneToMany`, `@ManyToMany` | LAZY | collection wrapper (`PersistentBag` / `PersistentSet`) |

Professional rule: put `fetch = FetchType.LAZY` on **every** `@ManyToOne` / `@OneToOne`, and fetch eagerly per query where needed.

**EAGER doesn't mean JOIN.** `findById` loads an eager relationship with a JOIN. Your own queries load the chunks first, then run **one extra `SELECT` per distinct related entity**, even if you never call `getVideo()`.

### 3.4 Problems in practice
- **`LazyInitializationException: could not initialize proxy - no Session`.** The proxy was touched after the transaction ended (in a controller, or during JSON serialization). Fix: load what you need inside the transaction, or return a DTO.
- **N+1 queries.** Lazy loading defers each query; it doesn't remove it. The problem appears when code **touches the lazy relationship of every item in a list**:
  ```java
  List<VideoChunk> chunks = chunkRepository.search(question);   // query 1: 100 chunks
  for (VideoChunk c : chunks) {
      show(c.getChunkText(), c.getVideo().getOriginalFilename()); // each proxy loads → 1 query
  }
  ```
  ```sql
  SELECT * FROM video_chunks WHERE ...;      -- 1
  SELECT * FROM videos WHERE id = 'a1...';   -- 2
  SELECT * FROM videos WHERE id = 'b7...';   -- 3
  ...                                        -- up to 101
  ```
  N = the number of **distinct** videos (the persistence context reuses a video already loaded). Each query is a separate network round trip (~1 ms), so 101 trips instead of 1. The code looks innocent, and in tests with 3 rows nobody notices. Under load it's 100× the database work. With `EAGER` the same extra queries run even without touching `getVideo()`.

  The idea behind every fix: tell Hibernate **up front** that the videos are needed, so it fetches them together instead of one at a time. Fixes:
  - `JOIN FETCH` in JPQL: `SELECT c FROM VideoChunk c JOIN FETCH c.video`
  - `@EntityGraph(attributePaths = "video")` on the repository method
  - batch fetching: `spring.jpa.properties.hibernate.default_batch_fetch_size: 50` (proxies load in groups with `WHERE id IN (...)`)
  - DTO projections for read-heavy endpoints (no entities, no proxies)
- **Type checks:** `proxy.getClass() == Video.class` is false. Use `instanceof` or `Hibernate.getClass(obj)`.
- **`equals` / `toString`:** reading the other object's fields directly on a proxy gives `null`, and `toString` over lazy fields triggers loading or throws. This is one reason not to use Lombok `@Data` on entities.

**Tools:** `Hibernate.isInitialized(obj)`, `Hibernate.initialize(obj)`, `Hibernate.unproxy(obj)`, and `repository.getReferenceById(id)`, which returns a proxy with **no SQL** (useful for setting a relationship when you only have the ID).

### 3.5 At scale
- N+1 is one of the most common production performance bugs: 100 queries instead of 2 per request, multiplied by the request rate.
- Many high-scale codebases **don't map relationships between aggregates at all**. They store `UUID videoId` instead of `Video video`: no proxies, no N+1, and features can later move to separate services (a foreign key can't cross databases, but an ID can).
- **Bytecode enhancement** (a Hibernate Maven plugin) builds lazy loading into the entity class at compile time, so no subclass is needed, and it allows even single columns to be lazy. The cost is an extra build step.

### 3.6 Same mechanism in Spring
`@Transactional`, `@Cacheable` and `@Async` also work by wrapping your bean in a **proxy** (a CGLIB subclass, or a JDK interface proxy). The proxy runs the extra logic and then calls your method. So:
- **Self-invocation doesn't work.** Calling a `@Transactional` method from another method in the **same class** goes through `this`, not the proxy, so no transaction starts.
- **`final` or `private` methods aren't intercepted.**

### 3.7 In this project
- `Video` has a `protected` no-arg constructor and isn't `final`, so it can be proxied.
- Nothing proxies `Video` yet (it has no relationships). That changes when transcripts or chunks reference videos, or the first time `getReferenceById` is used.
- Open decision for later: map `VideoChunk → Video` as `@ManyToOne(fetch = LAZY)` or store a plain `UUID videoId`.

---

## 4. Command reference

Every command used in this project so far, grouped by tool. Commands are for Windows cmd unless noted. Container, database and user names are this project's (`shrutabodha-postgres`, `shrutadb`, `shrutauser`).

### 4.1 Docker: the mental model
- **Image**: a read-only template (`pgvector/pgvector:pg17` = Postgres 17 with pgvector installed). Like a class.
- **Container**: a running (or stopped) instance of an image, with its own filesystem, processes and network. Like an object. Ours is `shrutabodha-postgres`.
- **Volume**: storage that lives outside the container, so data survives when the container is deleted. Ours is `pgdata`, mounted at `/var/lib/postgresql/data`.
- **Port mapping** `5434:5432`: traffic to port 5434 on the laptop goes to port 5432 inside the container.
- **Client/server**: the `docker` command is only a client. It sends requests to the Docker engine running inside Docker Desktop's WSL2 VM. If Docker Desktop isn't running, every command fails with "failed to connect to the docker API".

### 4.2 Docker Compose (run from `C:\projects\ShrutaBodha`, where `docker-compose.yml` is)
Compose describes containers in a YAML file instead of long `docker run` commands, and reads variables from `.env`.

| Command | What it does |
|---|---|
| `docker compose up -d` | Create and start every service in `docker-compose.yml` (only Postgres for now). `-d` = detached: runs in the background and gives the prompt back. Without `-d`, logs stream in the window and Ctrl+C stops the containers. If the container already exists and nothing changed, it just starts it. |
| `docker compose down` | Stop and **delete** the containers and the network Compose created. **Keeps volumes**, so the database data survives. |
| `docker compose down -v` | Same, plus **deletes the volumes**: the database is wiped. Next `up` starts with an empty database and Flyway reapplies all migrations. We use it when an already-applied migration is edited (D14). |
| `docker compose stop` / `start` | Stop or start the containers without deleting them. |
| `docker compose ps` | List this project's containers and their state (look for `healthy`). |
| `docker compose logs postgres` | Show the Postgres container's log. Add `-f` to follow it live. This log proved the 2026-11-24 password bug was on the client side. |
| `docker compose config` | Print the YAML after `.env` substitution: shows exactly what Compose will use. |

### 4.3 Plain Docker commands
| Command | What it does |
|---|---|
| `docker ps` | List **running** containers. `docker ps -a` lists **all**, including stopped ones (needed to find containers blocking an image delete). |
| `docker images` | List downloaded images. |
| `docker rmi <image>` | Delete an image. Fails while any container (even a stopped one) uses it. `-f` forces it. |
| `docker logs <container>` | Same as `docker compose logs`, but by container name. |
| `docker exec -it <container> <command>` | Run a command **inside** a running container (see 4.4). |
| `docker --version` | Check the Docker client is installed. |

### 4.4 `docker exec -it shrutabodha-postgres psql -U shrutauser -d shrutadb -c "\d videos"`, piece by piece
| Part | Meaning |
|---|---|
| `docker exec` | Run a command inside a container that's already running. Nothing new is started. |
| `-i` | Interactive: keep input (stdin) open, so you can type into the program. |
| `-t` | Allocate a terminal (TTY), so output is formatted like a normal console (tables, colours, prompts). `-it` is always used together for interactive programs. |
| `shrutabodha-postgres` | Which container: the `container_name` from `docker-compose.yml`. |
| `psql` | The program to run inside it: Postgres's command-line client. It's installed in the container, so you don't need Postgres on Windows. |
| `-U shrutauser` | Connect as this database user. |
| `-d shrutadb` | Connect to this database. |
| `-c "\d videos"` | Run one command and exit. Without `-c`, you get an interactive `shrutadb=#` prompt. |
| `\d videos` | A psql **meta-command** (starts with a backslash, handled by psql itself, not SQL): **d**escribe table `videos`, i.e. columns, types, nullability, defaults, indexes. |

Why no password? Inside the container, psql connects through a local Unix socket, and the official Postgres image trusts local connections. From outside (the app on port 5434), a password is required.

Useful psql meta-commands (inside `psql` without `-c`): `\dt` list tables, `\d+ t` describe with storage details (see TOAST, §1.3), `\dx` list extensions (pgvector should show `vector`), `\l` list databases, `\du` list users, `\q` quit. Normal SQL also works there, ending with `;`, e.g. `SELECT version, description, success FROM flyway_schema_history;`.

### 4.5 Maven Wrapper (run from `C:\projects\ShrutaBodha\backend`, where `pom.xml` is)
`mvnw` is a small script committed with the project. It downloads the exact Maven version the project expects, so nobody needs Maven installed and everyone uses the same version.

| Command | What it does |
|---|---|
| `mvnw test` | Runs the Maven lifecycle up to `test`: copy resources → compile `src/main/java` → compile `src/test/java` → run all tests (Surefire). Any earlier phase failing (e.g. a compile error) stops it before tests run. |
| `mvnw spring-boot:run` | Build and start the app from the command line (same as the Run button in IntelliJ). |
| `mvnw clean` | Delete `target/` (compiled classes, copied resources). `mvnw clean test` rebuilds from scratch. |
| `mvnw package` | Build the runnable jar in `target/` (runs tests first). |
| `mvnw -version` | Show the Maven and Java versions the wrapper uses. |

Reading the output: `Tests run: X, Failures: F, Errors: E` (failure = an assertion failed; error = the test threw an unexpected exception), then `BUILD SUCCESS` or `BUILD FAILURE`. The real cause is in the first `[ERROR]` lines.

### 4.6 Git (run from `C:\projects\ShrutaBodha`)
| Command | What it does |
|---|---|
| `git status` | What's changed, staged (green) and untracked. `--short` for a compact view. |
| `git add <path>` | Stage changes for the next commit (`git add .` = everything under the current folder). |
| `git restore --staged <file>` | Unstage a file; the file itself is unchanged. |
| `git commit -m "message"` | Record the staged changes as a commit. |
| `git push` | Send local commits to GitHub. |
| `git log --oneline -5` | Last 5 commits, one line each. |
| `git rm --cached <file>` | Stop tracking a file that's already committed (keeps it on disk). Needed after adding it to `.gitignore`. |

### 4.7 Windows diagnostics
| Command | What it does |
|---|---|
| `netstat -ano \| findstr :5434` | Which process IDs (PID, last column) listen on or use port 5434. |
| `tasklist \| findstr <PID>` | Which program a PID belongs to (that's how we found `wslrelay.exe`). |
| `java -version`, `git --version` | Check installed versions. |

### 4.8 Kubernetes: not used
Kubernetes is a system for running containers across **many machines**: it schedules containers onto servers, restarts failed ones, scales the number of copies up and down, and does rolling deployments. Docker runs containers on **one** machine; Kubernetes orchestrates them across a cluster.

This project doesn't use it (PROJECT_NOTES §5). One app plus a few services on one small VM doesn't need an orchestrator, and Kubernetes would cost memory the 8 GB laptop doesn't have. Docker Desktop ships with an optional built-in Kubernetes; we **disabled** it on 2026-11-22 and removed its leftover images. Compose plays the same "describe my containers in a file" role at single-machine scale.

At scale, Kubernetes (or a managed service like ECS or Cloud Run) becomes relevant when you need many app instances behind a load balancer, auto-scaling (e.g. more transcription workers when the queue grows), and zero-downtime deploys. Actuator's `/actuator/health/liveness` and `/readiness` endpoints exist for exactly that.

---

## 5. Spring Data repositories and Testcontainers

### 5.1 What a Spring Data repository is
```java
interface VideoRepository extends JpaRepository<Video, UUID> { }
```
You write only an interface. At startup, Spring Data scans for interfaces extending `Repository` (under the main class's package) and **generates an implementation**: a proxy backed by `SimpleJpaRepository`, which calls the `EntityManager`. The type parameters are the entity and its ID type.

You get for free: `save`, `saveAndFlush`, `saveAll`, `findById`, `findAll` (with paging and sorting), `existsById`, `count`, `deleteById` and more. You add queries by **naming methods** (`findByStatus(VideoStatus s)` is parsed into JPQL), with `@Query` for anything more complex.

Two details worth knowing:
- `SimpleJpaRepository`'s methods are `@Transactional` themselves, so each call outside your own transaction gets its own transaction and its own persistence context (§2.3).
- `save()` decides between `persist` (new) and `merge` (existing) by checking whether the ID is `null`. That's why we never set IDs manually (D18).
- The interface can be **package-private** (no `public`), so only classes in `video/` can use it (D17).

### 5.2 Why test a repository that has no custom queries?
Testing `findById` would only test Spring. What the test proves is **our mapping against the real database**:
- the `INSERT` succeeds: catches constraint mismatches (`NOT NULL`, lengths, check constraints) that `ddl-auto: validate` ignores,
- the ID is generated (UUID v7),
- `@CreationTimestamp` / `@UpdateTimestamp` fill in,
- the enum is stored as text (`EnumType.STRING`),
- every Flyway migration runs on a fresh database.

### 5.3 Where the test database comes from
| Option | Verdict |
|---|---|
| **H2** (in-memory Java DB) | Rejected. No pgvector (V1's `CREATE EXTENSION vector` fails), different SQL dialect and behaviour, so tests pass on H2 and fail on Postgres (or the reverse). |
| **Local Docker Postgres** | Works, but depends on someone having run `docker compose up`, shares the dev database, and isn't reproducible in CI. |
| **Testcontainers** | **Chosen (D20).** Each test run starts a throwaway Postgres container from the same image as production, runs Flyway on it, and removes it afterwards. |

### 5.4 How Testcontainers works
1. Testcontainers (a Java library) talks to the Docker engine through its API, the same way the `docker` CLI does.
2. It starts a container from the image you name (`pgvector/pgvector:pg17`), mapping Postgres's 5432 to a **random free host port**, so it never clashes with your dev database on 5434.
3. It waits until the database accepts connections.
4. Spring Boot's **`@ServiceConnection`** reads the container's real URL, username and password and builds the `DataSource` from them, overriding `spring.datasource.*` from `application.yml`. No properties to write.
5. Flyway runs V1, V2, … on the empty database, then Hibernate validates, then the tests run.
6. At the end, Testcontainers stops and removes the container. A small helper container called **Ryuk** also starts; it removes leftover containers even if the JVM crashes. You'll see it in `docker ps` while tests run.

Declaring the container as a `@Bean` in a shared `@TestConfiguration` (imported with `@Import`) lets every test class reuse it. Spring caches the test application context, so the container starts once per context, not once per test.

Image compatibility: `PostgreSQLContainer` checks that the image is a Postgres image. `pgvector/pgvector` isn't named `postgres`, so it needs `DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres")`.

Testcontainers 2.x (used by Spring Boot 4) renamed modules and packages: Maven artifact `testcontainers-postgresql`, class `org.testcontainers.postgresql.PostgreSQLContainer`. Older tutorials show `org.testcontainers:postgresql` and `org.testcontainers.containers.PostgreSQLContainer<?>`.

### 5.5 `@DataJpaTest`
A **slice test**: it starts only JPA-related beans (entities, repositories, `EntityManager`, Flyway, `DataSource`), not controllers or services. So it's faster than `@SpringBootTest`.
- **Each test runs in a transaction that is rolled back at the end**, so tests don't leave data behind and don't affect each other.
- It can swap your `DataSource` for an embedded one. The default since Spring Boot 3.4 is `Replace.NON_TEST`: replace it **unless** it already points to a test database, and a `@ServiceConnection` container counts as one. So `@AutoConfigureTestDatabase(replace = Replace.NONE)` ("never replace") is optional in our setup. We keep it because it's explicit; older versions and tutorials need it.

### 5.6 The persistence-context trap: `saveAndFlush` + `clear`
```java
Video saved = repo.save(video);
Video loaded = repo.findById(saved.getId()).get();
```
Inside one test transaction, this can pass **without ever touching the database**: `save` queues the `INSERT` (write-behind), and `findById` returns the same object straight from the persistence context (§2.3). A broken `INSERT` would never be noticed, because the transaction rolls back before any flush.

The fix:
```java
Video saved = repo.saveAndFlush(video);   // runs the INSERT now: constraint errors surface here
entityManager.clear();                    // empty the persistence context
Video loaded = repo.findById(saved.getId()).orElseThrow();  // real SELECT from Postgres
assertThat(loaded).isNotSameAs(saved);    // proof it's a fresh object from the DB
```

### 5.7 At scale (teams and CI)
- Every developer and every CI run gets an identical, empty database with the production engine and extensions. No "works on my machine", no tests failing because someone's local data is in a strange state.
- Containers start in seconds, and the context cache means once per context, not once per test. Large suites also use Testcontainers' **reusable containers** or one shared container per suite.
- The same approach covers RabbitMQ, Redis, Kafka and MinIO later: one container per dependency, wired with `@ServiceConnection`.
- Costs: Docker must be available (GitHub Actions' Linux runners have it), the first run pulls the image, and each container uses RAM while tests run.

### 5.8 Common mistakes
- Using H2 "because it's faster" and testing a different database than production.
- Asserting on the object you just saved instead of reloading it after `flush` + `clear` (5.6).
- Forgetting `asCompatibleSubstituteFor("postgres")` for a non-official Postgres image.
- Starting a new container per test class with no shared configuration: slow suites.
- Docker Desktop not running: Testcontainers fails with "Could not find a valid Docker environment".

### 5.9 In this project
- `VideoRepository` (package-private) in `video/`, `TestcontainersConfiguration` in the test root package, `VideoRepositoryTest` as a `@DataJpaTest`.
- `contextLoads()` also imports `TestcontainersConfiguration`, so `mvnw test` no longer needs `docker compose up`, only Docker Desktop running.

---

## 6. Access modifiers cheat sheet

A **living** reference: every time a new kind of class or member appears in the project, it gets a row here with the same template.

### 6.1 The four levels
| Modifier | Same class | Same package | Subclass in another package | Everyone |
|---|---|---|---|---|
| `private` | ✅ | ❌ | ❌ | ❌ |
| *(none)* package-private | ✅ | ✅ | ❌ | ❌ |
| `protected` | ✅ | ✅ | ✅ | ❌ |
| `public` | ✅ | ✅ | ✅ | ✅ |

`protected` is **wider** than package-private: it's "package + subclasses", not "subclasses only". Java has no "subclasses only" level.

### 6.2 How to choose (the rule)
1. **Start at `private`.**
2. **Widen only for a caller you can name** ("VideoService needs this", "Hibernate's proxy needs this").
3. **Stop at the narrowest level that serves that caller.**
4. **Exposing something is fine if it can't break the object's rules** (a getter, a factory that validates). Hide anything that could (setters, raw constructors, the repository).

Every widening is a promise: once other packages use something, narrowing it later breaks them. Narrow is cheap to widen; wide is expensive to narrow.

### 6.3 Frameworks and access modifiers
- **Reflection ignores access modifiers** (`setAccessible(true)`). That's how Hibernate fills `private` fields, Spring injects into package-private test fields, and JUnit runs package-private tests. Modifiers protect your code from **other developers' code**, not from frameworks.
- **Proxies are the exception.** Hibernate (lazy loading) and Spring (`@Transactional`, `@Configuration`) generate **subclasses**. A subclass can't call a `private` constructor or override a `private`/`final` method, and can't extend a `final` class. So anything a framework proxies needs non-private constructors and non-final classes and methods (§3.3, §3.6).
- **Package-by-feature (D17) is what makes package-private useful**: one feature = one package, so package-private means "internal to this feature".

### 6.4 Template
| Element | Choice | Who needs access | Why not narrower | Why not wider |
|---|---|---|---|---|

### 6.5 Rows in this project
| Element | Choice | Who needs access | Why not narrower | Why not wider |
|---|---|---|---|---|
| Entity fields (`Video.status`, …) | `private` | The class itself; Hibernate (reflection) | Already the narrowest | Any wider lets other code set `status = COMPLETED` directly, skipping the rules. Hibernate doesn't need it wider |
| Entity no-arg constructor | `protected` | Hibernate (reflection) and its proxy **subclasses** | `private`: the proxy subclass can't call `super()`. Package-private: not allowed by the JPA spec, breaks if the proxy lives in another class loader | `public`: anyone could create a half-empty `Video` with `status = null` |
| Static factory `Video.uploaded(...)` | `public static` | `VideoService` (2.4), tests, other features later | Package-private would work today, but this is the **safe** way to create a video (always starts `UPLOADED`), so exposing it costs nothing | n/a |
| Getters (`@Getter`) | `public` | DTO mapping, tests, other features | Callers outside the package couldn't read the state | n/a: reading can't break invariants |
| Setters | **none** | Nobody | n/a | A setter lets any caller skip the business rules. State changes go through intention-revealing methods (`markProcessing()`, Phase 3) |
| Entity class `Video` | `public` | Other features (transcripts, chunks) will reference it | Package-private works today but would block cross-feature references | n/a |
| Enum `VideoStatus` | `public` | Anyone calling `getStatus()` | `getStatus()` would be unusable outside the package | n/a |
| `VideoRepository` interface | package-private | `VideoService` (same package); Spring Data (reflection) | Already the narrowest a top-level type can be | `public`: other features could write to `videos` directly and bypass `VideoService`'s rules, breaking the module boundary |
| Methods of an interface | implicitly `public` | n/a | Java rule: interface methods are always public (only `private` helper methods are allowed, Java 9+) | n/a |
| `BackendApplication` + `main` | `public` / `public static` | The JVM launcher | The classic `main` must be `public static` | n/a |
| Test classes and `@Test` methods | package-private | JUnit (reflection) | `private`: JUnit 5/6 refuses to run private tests | `public`: noise, a JUnit 4 leftover |
| `@Autowired` fields in tests | package-private | Spring (reflection) | `private` also works; package-private is the common test style | `public`: noise. Production code uses constructor injection with `private final` fields instead |
| `TestcontainersConfiguration` class | `public` | Test classes in **other** packages (`video/`) via `@Import` | Package-private: `VideoRepositoryTest` (package `video`) couldn't reference it | n/a |
| `StorageService` interface | `public` | `VideoService`, in another package | Package-private: `video` couldn't use it | n/a |
| `LocalDiskStorageService` class | package-private | Spring only; callers use the interface | Already the narrowest for a top-level type | `public`: others could depend on the disk version directly |
| Its `store`, `load`, `delete` | `public` | Callers, through the interface | The compiler refuses: interface methods are public | n/a |
| Its helper `resolve` | `private` | Only this class | Already the narrowest | Wider would expose real disk paths |
| `StorageProperties`, `StorageConfig` | package-private | Spring; `LocalDiskStorageService` | Already the narrowest for a top-level type | `public`: other features could read storage settings |
| `StorageException` class | `public` | `VideoService`, global handler (2.6) | Other packages couldn't catch it | n/a |
| `VideoService` class | package-private | `VideoController`, same package | Already the narrowest for a top-level type | Widen only when another feature needs it |
| Service dependencies | `private final` | The class itself | Already the narrowest | Wider or non-final: others could replace them |
| `@Bean` methods | package-private | Spring (reflection) | `private` `@Bean` methods aren't allowed in proxied `@Configuration` classes; package-private is the narrowest safe choice everywhere | `public`: noise |

**Planned (rows get confirmed when we write them):**
| Element | Expected choice | Reason |
|---|---|---|
| `VideoController` + handler methods (2.5) | package-private | Only Spring MVC calls them (reflection); no Java code should |
| DTOs (2.5) | decided per DTO | `public` only if they cross package boundaries |

### 6.6 Related keywords
| Keyword | On a field | On a method | On a class |
|---|---|---|---|
| `final` | Reference can't be reassigned (`private final VideoRepository repo`) | Can't be overridden. Avoid on entities and on Spring-proxied beans | Can't be subclassed. Never on entities (proxies) or on classes Spring proxies with CGLIB |
| `static` | One value shared by the class (constants: `private static final`) | Belongs to the class, not an instance (`Video.uploaded`) | Only for nested classes |

Lombok `AccessLevel` (`PUBLIC`, `PROTECTED`, `PACKAGE`, `PRIVATE`, `NONE`) sets the modifier of what Lombok generates, e.g. `@NoArgsConstructor(access = AccessLevel.PROTECTED)`.

### 6.7 Common mistakes
- Making everything `public` "to be safe": the opposite of safe, because every class becomes part of the API.
- Thinking `protected` means "subclasses only": it also opens the whole package.
- `private` no-arg constructor on an entity: lazy-loading proxies break.
- `final` on an entity class or on a `@Transactional` service method: the proxy can't override it, so lazy loading or transactions silently don't apply.
- A `public` repository in a package-by-feature app: other features start querying your tables directly.

---

## 7. How a test run works

### 7.1 What a test is
A method that either returns normally or throws. Returns = **passed**. `AssertionError` = **failure** (the check didn't hold). Any other exception = **error** (something broke before or during the check).

### 7.2 What `mvnw test` does
1. Compile `src/main/java`, then `src/test/java`. A compile error stops everything here.
2. Maven's **Surefire** plugin starts JUnit and picks up classes such as `*Test` and `*Tests`.
3. For **each** `@Test` method, JUnit creates a **new instance** of the class, so tests can't share state through fields.
4. If the class has a Spring test annotation, Spring prepares a context and fills the `@Autowired` fields.
5. The method runs and the result is recorded. Details go to `backend/target/surefire-reports/`.

### 7.3 The four levels in this project
| Test | What starts | What it proves |
|---|---|---|
| `VideoTest`, `PingControllerTest` | Nothing, plain Java | The class's own logic |
| `PingControllerWebMvcTest` (`@WebMvcTest`) | Web layer and one controller, no real network | URL mapping, status, response body |
| `VideoRepositoryTest` (`@DataJpaTest`) | JPA, Flyway, Postgres container | The mapping works against real Postgres |
| `BackendApplicationTests` (`@SpringBootTest`) | The whole app and a container | The app starts |

Use the lowest level that can catch the bug: lower is faster and points more precisely at the cause.

### 7.4 Mock or real object
A **mock** replaces a *dependency* of the class under test. `Video` has no dependencies, so `VideoTest` uses a real one. `status` is `UPLOADED` as soon as the factory runs; `id` stays `null` until Hibernate persists the object.

**Using a mock** (from `VideoServiceTest`):
```java
when(storageService.store(content, "mp4")).thenReturn("videos/abc.mp4");   // before: set a rule
videoService.upload(content, "Talk.MP4", "video/mp4", 10L);                // the real service runs
verify(storageService, times(1)).store(content, "mp4");                    // after: check the calls
```
- A call that matches no rule returns `null` (or `0`, `false`, an empty list).
- `verify` counts calls **with those exact arguments**. `times(0)` means it must never happen.
- A mock keeps a log of calls. `delete` doesn't erase an earlier `store`.
- `when(...)` without `thenReturn` or `thenThrow` compiles but fails with `UnfinishedStubbingException`.
- `mock(StorageService.class)` needs the type name, not the variable `storageService`.

### 7.5 Contexts and containers
- `@ServiceConnection` points the `DataSource` at the **container's** own database, user, password and random port. It is not `shrutadb` on 5434, so tests never touch dev data.
- No test line runs Flyway. Auto-configuration does, because the Flyway starter is on the classpath and there is a `DataSource`. It applies V1 and V2 before Hibernate validates.
- Spring caches contexts by configuration. The JPA slice and the full app differ, so one run uses two contexts and two containers. Another `@DataJpaTest` class with the same setup reuses the first.
- Each `@DataJpaTest` method runs in a transaction that is rolled back.

| To run | Docker Desktop | `docker compose up -d` |
|---|---|---|
| `mvnw test` | required | not needed |
| The app | required | required |

### 7.6 At scale
With hundreds of developers, one shared test database means tests overwriting each other's data, waiting on locks, breaking when someone's migration runs, and all stopping when it goes down. A container per run gives everyone a clean, private database. The price is startup time, memory and Docker on every CI machine. Keep it cheap with few distinct contexts, mostly plain unit tests, and slow tests in a separate CI stage.

### 7.7 Common mistakes
- Calling any test data "mock data". A mock is a fake dependency.
- Trusting a passing plain unit test to prove the database mapping.
- Slightly different annotations on every test class: each one costs a new context and container.
- Committing without running `mvnw test`, or without `git add`: Git commits what was **staged**, not what's on disk.

---

## 8. Checked and unchecked exceptions

### 8.1 What they are
```
Throwable
├── Error                      unchecked: the JVM is in trouble (OutOfMemoryError)
└── Exception                  checked
    ├── IOException            checked
    ├── SQLException           checked
    └── RuntimeException       unchecked
        ├── NullPointerException
        ├── IllegalArgumentException
        └── StorageException   (ours)
```
- **Checked:** `Exception` and its subclasses, except the `RuntimeException` branch. The compiler makes every caller catch it or declare `throws`.
- **Unchecked:** `RuntimeException`, `Error` and their subclasses. The compiler requires nothing.

The difference exists **only at compile time**. At runtime both are thrown, travel up the call stack and get caught in the same way.

### 8.2 Why both exist
- **Checked** was meant for failures outside the program's control that a caller can recover from (file missing, network down). The compiler makes sure they aren't forgotten.
- **Unchecked** was meant for bugs (null, bad argument), which should be fixed in code rather than caught.

In layered applications most callers can't recover from an I/O failure, so modern frameworks use unchecked exceptions for those too. Spring turns the checked `SQLException` into its unchecked `DataAccessException`.

### 8.3 How it works
```java
// Checked: each layer must react, even though none can fix a full disk
String store(...) throws IOException
void upload(...)  throws IOException   // the service only passes it on
void handle(...)  throws IOException   // so does the controller

// Unchecked: wrap once at the edge, handle once at the top
try {
    Files.copy(content, target);
} catch (IOException e) {
    throw new StorageException("Could not store " + key, e);   // e is the cause
}
```
- **Always pass the cause.** It becomes the `Caused by:` part of the stack trace. Without it, "disk full" is lost.
- **Overriding rule:** an implementation can't throw a checked exception that its interface method doesn't declare. `StorageService` declares none, so the compiler makes `LocalDiskStorageService` wrap `IOException`.
- **Lambdas:** `Function`, `Supplier` and similar declare no checked exceptions, so code that throws one needs a `try/catch` inside the lambda.

### 8.4 Which one to choose
| Question | Choose |
|---|---|
| Can the direct caller realistically recover, and must it not forget to? | Checked |
| Is it a bug or a bad argument? | Unchecked |
| Is it an infrastructure failure that callers can only report? | Unchecked, wrapping the original |

### 8.5 `@Transactional`
By default Spring **rolls back** on unchecked exceptions and errors, but **commits** on checked ones. A checked exception thrown halfway through a service method can leave half the work saved. Use `@Transactional(rollbackFor = Exception.class)` if you must throw one.

### 8.6 In this project
- `StorageException extends RuntimeException`. `LocalDiskStorageService` wraps `IOException` in it, so no disk detail leaks through the interface.
- Planned: `VideoService` (2.4) catches a failed insert on purpose to delete the orphan file, then rethrows. The global handler (2.6) turns exceptions into HTTP responses.

### 8.7 At scale
- Log each failure **once**, at the top. If every layer logs and rethrows, one error becomes several log entries and false alerts.
- Creating an exception records the stack trace, which costs far more than a normal return. Don't use exceptions for expected results on busy paths; return an `Optional` or a result object.
- Separate temporary failures (timeout: retry) from permanent ones (corrupt file: dead-letter queue). Different exception types make that decision simple.

### 8.8 Common mistakes
- Thinking unchecked means "can't be caught" or "less serious".
- Saying `Error` is checked. It's unchecked, and normally you don't catch it.
- An empty `catch` block: the failure disappears.
- Wrapping without the cause.
- `catch (Exception e)` everywhere, which hides bugs such as `NullPointerException`.

---

## 9. Storing files: StorageService and VideoService

### 9.1 The flow
```
App start:  application.yml (storage.root) → StorageProperties → StorageConfig registers it
            → LocalDiskStorageService constructor saves root

Upload:     VideoController (2.5) → videoService.upload(content, filename, contentType, size)
              1. extensionOf("Talk.MP4")      → "mp4"
              2. storageService.store(...)    → file on disk, returns "videos/3f2a.mp4"
              3. Video.uploaded(...)          → object in memory, status UPLOADED
              4. videoRepository.save(video)  → row in Postgres
```

### 9.2 Inside `store`
- **Check the extension** (`[a-z0-9]{1,10}`): it comes from the user's file name.
- **Generate the name** with `UUID.randomUUID()`: no clashes, and no user text in the path.
- **Return a relative key**, not `C:\...`, so the row stays valid if the folder moves or storage becomes S3.
- **Copy from an `InputStream`** in small chunks, so memory stays flat for a 2 GB video.
- **Wrap `IOException`** in `StorageException` with the cause (§8).

### 9.3 Entity and service roles
| | `Video.uploaded(...)` | `videoService.upload(...)` |
|---|---|---|
| Job | Create a correct `Video` in memory | Run the whole upload |
| Touches disk or database | No | Yes, both |
| Kind | Static factory method | Instance method on a Spring bean |

`uploaded` is **static** because no `Video` exists yet to call it on:
```java
Video video = Video.uploaded(...);   // called on the class: creates the object
video.getStatus();                   // called on the object: each video has its own status
```
It replaces `new Video()` plus setters, where forgetting `setStatus` would only fail at the insert. Write `Video.uploaded(...)` rather than a static import: `uploaded(...)` alone looks like a method of `VideoService`.

### 9.4 Path traversal
```
root       C:\Users\you\shrutabodha-storage
key        ../secret.txt
normalize  C:\Users\you\secret.txt          ← outside root, rejected
```
- **Normalize first, then check.** Before normalizing, the path still starts with the root.
- **An absolute key ignores the root:** `root.resolve("C:\\Windows\\x")` returns `C:\Windows\x`.
- `store` builds its own key, so the check matters for `load` and `delete`, whose key comes from outside the class.

### 9.5 Two systems, no shared transaction
| What fails | Result | Handling |
|---|---|---|
| `store` | No row, because the exception stops the method | The user retries |
| `save` | File without a row (orphan) | `catch`: delete the file, rethrow |
| App crashes between them | Orphan file | Scheduled cleanup job |

The file goes first because an orphan only wastes space, while a row without a file is a broken video.

### 9.6 At scale
- With several app servers, a file on one server's disk is invisible to the others, so storage moves to S3 or MinIO.
- Clients upload straight to object storage with a pre-signed URL, so large files skip the backend.
- Object storage keeps several copies, so a dead disk doesn't lose videos.

### 9.7 Common mistakes
- **Reading a stream twice.** A second `store(content, ...)` writes an empty file and gives no error, because the first call read everything.
- Catching the `save` failure without rethrowing: the caller thinks the upload worked.
- Hard-coding `"video/mp4"` instead of passing `contentType` through.
- Using the user's file name as the file's name on disk.
- Passing `MultipartFile` into the service, which ties it to the web layer.

---

## 10. The upload API and patterns in use

### 10.1 One request, step by step
```
POST /api/videos (multipart: file)
  → Spring checks the size limit (413 if too big)
  → finds VideoController.upload and fills MultipartFile file (400 if "file" is missing)
  → videoService.upload(stream, name, type, size)
  → VideoResponseDTO.from(video)
  → 202 + JSON { id, originalFilename, status }
```

### 10.2 The annotations
| Annotation | Job |
|---|---|
| `@RestController` | `@Controller` + `@ResponseBody`: returned objects become JSON |
| `@RequestMapping("/api/videos")` | Address for the whole class |
| `@PostMapping` | Handles POST |
| `@ResponseStatus(HttpStatus.ACCEPTED)` | Reply with 202 |
| `@RequestParam("file")` | The part named `file` |
| `@RequestBody` (chat API, later) | JSON in, turned into an object |

### 10.3 Patterns in use
| Pattern | Code | Problem it solves |
|---|---|---|
| Strategy | `StorageService` | Swap disk for S3 without `if/else` in the caller |
| Dependency Injection | constructors | Classes are given what they need, so tests can pass mocks |
| Static factory method | `Video.uploaded`, `VideoResponseDTO.from` | Objects start in a correct state |
| Repository | `VideoRepository` | Database code stays out of business logic |
| DTO | `VideoResponseDTO` | The API doesn't expose the entity |
| Proxy | behind `VideoRepository` | Spring supplies the code for an interface |

### 10.4 Testing the web layer
- `@WebMvcTest(VideoController.class)` starts only the web part. `VideoService` is a `@MockitoBean`: for this input, give this output.
- It proves the address, the order of the four values, the status and the JSON. It doesn't prove that a file is saved.
- A client sees a **status**, not a Java exception, so check `hasStatus(HttpStatus.BAD_REQUEST)`.
- If one argument uses a matcher (`any`), all must (`eq`).
- `thenThrow` with a checked exception fails if the method doesn't declare it.

### 10.5 At scale
Large files go straight from the client to object storage with a pre-signed URL. The API then handles only small JSON requests.

### 10.6 Common mistakes
- `servlet:` at the left edge of the YAML: the setting is ignored and uploads over 1 MB give 413.
- Sending GET instead of POST: 405.
- Returning the entity, which exposes `storageKey`.
- Asserting only `isNotNull()` on a reply: it passes for any status.

---

## 11. Layers, errors and validation

### 11.1 Separation of concerns
| Layer | Its only job | Must not know |
|---|---|---|
| `VideoController` | Addresses, multipart, JSON, status codes | How files or rows are saved |
| `VideoService` | The rules: check, save, clean up | HTTP, JSON, status codes |
| `StorageService` | Files | What a video is |
| `VideoRepository` | The database | Anything above it |

```
MultipartFile ── controller unpacks ──► InputStream, String, String, long ──► service
VideoResponseDTO ◄── controller converts ── Video ◄────────────────────────── service
```
A folder import or a queue message has no `MultipartFile` and no status codes, so a service without them can be reused.

### 11.2 Global exception handling
```
VideoService throws InvalidVideoException("The file is empty")
  → passes through the controller (unchecked, no try/catch)
  → GlobalExceptionHandler → 400 + { "detail": "The file is empty" }
```
```java
@RestControllerAdvice                                   // for all controllers
class GlobalExceptionHandler {
    @ExceptionHandler(InvalidVideoException.class)      // runs for this exception
    ProblemDetail handleInvalidVideo(InvalidVideoException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}
```
| | `@ResponseStatus` on the exception | Global handler |
|---|---|---|
| Effort | One line | One class |
| Status codes | Spread over many classes | In one place |
| Business code knows HTTP | Yes | No |

Different exception types exist so that each can have its own status: 400 for an empty file, 415 for a non-video.

### 11.3 Which constructor does an exception need?
Write the `throw` first, then the constructor it needs.

| Where you throw | Constructor | Example |
|---|---|---|
| Inside a `catch` | message and cause | `throw new StorageException("Could not store " + key, e);` |
| Inside an `if` | message only | `throw new InvalidVideoException("The file is empty");` |

Empty constructors are for JPA entities (`protected`), not exceptions. Java adds one only when you write no constructor at all.

### 11.4 Missing file or empty file
| Case | Caught by |
|---|---|
| No `file` part in the request | Spring → 400 |
| `file` is there with 0 bytes | Our check in `upload` → 400 |
| Too big | Spring → 413 |

Guard clauses go first in `upload`, before `store`, so there's nothing to clean up.

### 11.5 Enough separation, not too much
Ask what real problem a split solves. Worth it here: controller and service, the DTO, the global handler, the `StorageService` interface. Skipped on purpose: an interface for `VideoService`, microservices, unused constructors (YAGNI).

### 11.6 Common mistakes
- Putting `HttpStatus` into service code or exceptions.
- `@ResponseStatus(reason = "...")` on an exception: the same text every time, and your own message is lost.
- Checking `contentType.startsWith(...)` before checking for `null`.
- Trusting the content type as proof: the client can send any value.

---

## 12. Reading videos: get by ID and pagination

### 12.1 Get by ID
```
GET /api/videos/{id}
  found      → 200 + { id, originalFilename, status }
  not found  → service throws VideoNotFoundException → GlobalExceptionHandler → 404
  id is "abc" → Spring replies 400 (not a UUID)
```
```java
Optional<Video> found = videoRepository.findById(id);   // a box: a video, or empty
if (found.isEmpty()) {
    throw new VideoNotFoundException("Video not found with id: " + id);
}
return found.get();                                      // safe: just checked
```

### 12.2 Pagination
`offset = page × size`. With 3 videos and `size=2`:
```
page=0 → skip 0, take 2 → c, b
page=1 → skip 2, take 2 → a
totalVideos = 3, totalPages = 2
```
```java
Pageable pageable = PageRequest.of(page, size, Sort.by("id").descending());
Page<Video> found = videoRepository.findAll(pageable);
```
- Spring runs two queries: `SELECT ... ORDER BY id DESC LIMIT 2 OFFSET 0` and `SELECT count(*)`.
- **Always sort.** Without `ORDER BY`, rows can come in any order, so one could appear on two pages.
- `@Min(0) page`, `@Min(1) @Max(100) size`: bad values get 400.
- In `VideoPageDTOTest` there's no database, so the total is given by hand: `new PageImpl<>(videosOnThisPage, PageRequest.of(0, 2), 3)`.

### 12.3 At scale
- `OFFSET 1000000` makes Postgres read and discard a million rows. Keyset paging avoids it: `WHERE id < :lastSeenId ORDER BY id DESC LIMIT 20`.
- `count(*)` is also slow on huge tables, so many APIs return only "is there a next page?".

### 12.4 Common mistakes
- Swapping `getTotalElements()` and `getTotalPages()`: it compiles, because `int` widens to `long`.
- An endpoint with no limit. `/api/videos/all` is for learning only and should go before deployment.
- Two methods with the same address: the app doesn't start (`Ambiguous mapping`).
- Test code directly in the class body: actions such as `assertThat(...)` need a method, and `@Test` goes on that method.
- Putting a service test in another class: the fakes are created in that class's `setup()`.
