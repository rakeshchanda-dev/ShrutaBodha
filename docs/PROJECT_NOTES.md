# ShrutaBodha: Project Notes

Last updated: 2026-12-24

## 1. What this is
A learning project built from scratch. A video-to-knowledge app: upload a video, transcribe it, chunk and embed the transcript, then ask questions about it through a RAG chatbot.

The detailed original idea, data model and API ideas live in `ShrutaBodha_From_Scratch_Build_Blueprint.md` (written earlier in ChatGPT). This file records the decisions we made after reviewing it. Where the two differ, this file wins.

## 2. Learning goals
- Spring Boot topics that come up in interviews
- LLD: SOLID, design patterns implemented in real code, clean code
- HLD: architecture, queues, scaling, failure handling
- Unit testing, written alongside every feature (JUnit 6 via Spring Boot 4, Mockito, AssertJ, JaCoCo) (D16)
- AI integration: Python worker, RAG, possibly LangGraph later
- Deployment to a free cloud tier, then performance testing

## 3. About me
- Comfortable with Java, some Spring Boot exposure
- Windows 11 laptop: HP, Intel i5-1135G7 (4 cores / 8 threads), 8 GB RAM, no dedicated GPU, 512 GB SSD
- JDK 21 active (Microsoft Build of OpenJDK 21.0.13). Older JDKs (11, 17) still installed.
- Git and Docker Desktop already installed
- Study time: a few hours daily, more on weekends, possibly more later
- Tools: IntelliJ IDEA (free edition) for the Java backend, VS Code for Python, Docker Compose, config and frontend. Claude Pro planned once daily study starts.
- Terminal: prefers Command Prompt (cmd) over PowerShell. Give cmd commands.

## 3a. How to teach me (set 2026-12-10, follow in every chat)
Act as a technical mentor, not just an answer generator. Goal: I understand a concept well enough to explain it to another developer and apply it, not memorise it.

**Level.** I have programming experience and am building strong fundamentals. Don't talk down (no childish analogies like "a table is an Excel sheet"), and don't assume advanced terminology either: explain a new term briefly the first time.

**Explaining a concept**, using judgment (not every step every time):
1. What it means, in simple words
2. Why we need it, what problem it solves
3. How it works internally, only as deep as needed
4. A practical example (from this project where possible)
5. Real-world use case where relevant
6. Common mistakes or misconceptions

**Design for scale (added 2026-12-16).** Don't justify a design choice only with "it's fine at our size". Always also explain how it behaves at large scale (millions of users, videos and rows) and what would change there, because interviews ask about large systems. Use rough numbers to show where a cost becomes real. The project may never reach that scale, but the reasoning must cover it.

**Code and problem-solving.** Walk through the logic step by step and say why the approach works. Explain the important lines, skip the obvious ones. Basic approach before the optimised one. Mention time/space complexity when relevant. When debugging: find the actual cause first and explain why it happens.

**Length.** Concise but meaningful: short paragraphs, meaningful headings, no repeating a point in different words. No textbook answer to a simple question, no two-line answer to a deep one. Depth matches the question.

**Analogies** only when they genuinely help. Connect new ideas to things I already know (Java, earlier phases).

**Interaction.** Answer the exact question first. Don't pile on things I didn't ask for; mention the important next thing briefly. Correct my misunderstandings honestly instead of agreeing. I clear all doubts before writing code, so expect follow-up questions on a step before I implement it.

**Feedback history:** 2026-12-08: "not understandable, explain more clearly". 2026-12-10: the next answer overcorrected (too basic, Excel analogy) while the Phase 2 kickoff was still too long. Aim for the middle. 2026-12-16: "don't assume thousands, explain for millions too".

## 4. Environment approach
- **Local first.** Start on the laptop. Move a piece to GitHub Codespaces only if the laptop struggles.
- Codespaces (free personal account): 120 core hours a month, about 60 hours on a 2-core machine. It is a fallback, so stop the codespace when done.
- Docker Desktop memory capped through `C:\Users\<name>\.wslconfig` (start with memory=2GB, processors=2, swap=2GB). Docker Desktop's built-in Kubernetes is disabled.
- Postgres runs in Docker on host port 5434, reached at `127.0.0.1` not `localhost` (D13), nothing installed natively. RabbitMQ is added later.
- Never run the whole stack and a Whisper job together.
- Avoid running IntelliJ and VS Code's Java extension at the same time (RAM).
- Everything is driven by Git, `.env` files and `docker-compose.yml`, so any piece can move to Codespaces without code changes.
- Office laptop: only through Codespaces in the browser, personal GitHub account, no company material, check company policy.

## 4a. Local tooling checklist
- IntelliJ IDEA (free edition), Project SDK set to JDK 21, Lombok annotation processing enabled
- VS Code with: Docker, Python (Java extensions not needed while IntelliJ is used)
- JDK 21, Git for Windows. Maven comes through the Maven Wrapper (`mvnw`).
- Spring Boot 4.2.0 (from start.spring.io)
- Repo location: `C:\projects\ShrutaBodha` (backend in `C:\projects\ShrutaBodha\backend`). Claude can access this folder through the desktop app when it is connected to the chat.
- Verify (cmd): `java -version`, `git --version`, `docker --version`, `mvnw -version`

## 4b. Artifacts (claude.ai, under Artifacts in the sidebar, not inside the Project)
- Whiteboard: [ShrutaBodha: why .env wasn't loaded](https://claude.ai/artifact/3UqVVw3bQyW3giJSMrauXK): before/after flow of the 2026-11-24 `.env` / password bug (D13)
- Web page: [ShrutaBodha revision notes](https://claude.ai/artifact/SzndZDJgrwQWiJhwuX7114) (2026-12-11): mobile-friendly study notes built from INTERVIEW_PREP.md plus blueprint concepts, in learning order (big picture → Java → Docker → Git → Postgres → Spring Boot → JPA → Flyway → testing → troubleshooting → system design ahead). Tap-to-reveal Q&A cards, "Got it" ticks saved per device, search. Updated 2026-12-22: all Q&As up to step 2.2, "Deep dive" notes from CONCEPT_NOTES placed in their chapters, and an Access modifiers cheat sheet chapter. Ticks are stored by position within each chapter, so new Q&As are always appended at the end of a chapter (never inserted), to keep saved ticks valid. Updated 2026-12-23: most-asked cards have a "Likely follow-ups" and "At scale" block, every card has a priority (Must know / Good to know / Rarely asked) set by the `MUST` and `RARE` lists in the page's script, matched on how the question starts, and a "Must know" filter. When adding a card, use this format and add it to a list if it isn't "Good to know".

## 5. Architecture (target)
- **Spring Boot backend**, modular monolith first: upload, validation, metadata, status tracking, chat orchestration. Code organised **by feature** (`video/`, `transcript/`, `chat/`, `common/`) under `com.shrutabodha.backend` (D17)
- **PostgreSQL + pgvector** for metadata, transcripts and embeddings. Schema through Flyway migrations. Primary keys are UUID v7 generated by Hibernate (D18).
- **RabbitMQ** for background jobs, added after the core works
- **Python worker + FastAPI service** for FFmpeg, transcription, chunking, embeddings and RAG
- **Storage** on local disk behind a `StorageService` interface first, later MinIO (S3-compatible). Video files never go in the database (no `bytea`).
- **Frontend** minimal and last. Swagger UI until then.
- No Kubernetes. Deployment is Docker Compose on one small VM or free-tier managed services.

## 6. AI components

| Part | Choice | Cost |
|---|---|---|
| Transcription | faster-whisper, small model, local, CPU | Free |
| Embeddings | MiniLM (Sentence Transformers), local | Free |
| LLM answers | Ollama, small quantized model, local | Free |
| Fallback | Hosted API behind the same interface | Free tier or small cost |

- Whisper on CPU is slow. Use small models and 2 to 5 minute test clips. Store each transcript once and reuse it.
- Every provider sits behind an interface (`TranscriptionProvider`, `EmbeddingProvider`, `LlmClient`) with model name and URL in config.
- LLM answer quality will be improved later (better model, prompts, reranking or a hosted API).
- Ollama is installed directly on Windows (not in Docker) to avoid Docker memory overhead.

## 7. Build order
1. Foundation: GitHub repo, README, `.gitignore`, `.env.example`, Spring Boot skeleton, `docker-compose.yml` with Postgres and pgvector
2. Core backend: `Video` entity, repository, upload API, validation, exception handling, Flyway, status endpoint
3. LLD in code: State (video status lifecycle), Strategy (storage, transcription, LLM), Factory/Builder (DTOs, messages), Template Method (processing pipeline), SOLID throughout
4. Testing deep dive: JaCoCo coverage report and threshold, parameterized tests, test data builders, cleaning up tests. (Unit tests themselves are written in every phase from Phase 1, see D16.)
5. Messaging: RabbitMQ producer, Python consumer, retries, idempotency
6. Python worker: audio extraction, Whisper, chunking with timestamps, embeddings
7. RAG: retrieval, then LLM, then FastAPI endpoint and Spring Boot chat endpoint
8. Hardening: Spring Security with JWT, failure handling, structured logging
9. Minimal frontend
10. Deployment: Docker Compose, GitHub Actions CI/CD, free cloud tier
11. Performance testing on the deployed app (k6 or JMeter), plus Testcontainers integration tests, with a short findings report

Phases 1 to 4 need only Spring Boot and Postgres (plus Docker for Testcontainers).

From Phase 1 on, every feature ships with its tests (D16, rule 8c).

## 8. How each session works
1. Design first: short LLD or HLD discussion with a diagram and trade-offs, covering both our scale and large scale (3a)
2. I write the code **and its unit tests** (IntelliJ for Java, VS Code for the rest), run `mvnw test`, then Claude reviews both
3. Claude explains the why behind each decision and the interview angle
4. End with a short interview-style quiz
5. Update the context files (PROGRESS.md, DECISIONS.md, PROJECT_NOTES.md, INTERVIEW_PREP.md, CONCEPT_NOTES.md) in **both** places (see 8b), then commit to Git

## 8a. Rule: interview prep file
- `INTERVIEW_PREP.md` is the single revision file for interview questions and answers.
- **Whenever a topic, decision, bug or concept with an interview angle comes up, add a Q&A to it** in the right section (Java, Spring Boot, JPA and Hibernate, Flyway, PostgreSQL, Docker, Git and configuration, Troubleshooting, and later: LLD and design patterns, Unit testing, Messaging, Security, System design, RAG and AI, Deployment and performance). Create a new section when a new topic starts.
- Keep answers short enough to say out loud. Add an "In this project" note where the answer maps to real code or a real problem we hit.
- **When a matching section exists in `CONCEPT_NOTES.md`, end the answer with a 📖 link to it** (relative link with the section anchor, e.g. `📖 [Concept notes: TOAST](CONCEPT_NOTES.md#1-toast)`). If a topic was explained in depth in chat but has no note yet, add the note too (8d).
- **Every concept question the user asks gets recorded without being asked (set 2026-12-26):** a short answer here, the detail in CONCEPT_NOTES.md, and a card on the revision page, each with an example from the existing code. Do it at the latest when the current small step finishes, so no question is lost. "Why" questions such as "why is `uploaded` static?" are exactly the kind to keep.
- Don't duplicate questions: refine an existing answer instead.
- If the repo folder is connected to the chat, Claude edits the file directly. If not, Claude gives the new Q&As in the reply for the user to paste in.
- The file is committed with the code.

## 8b. Rule: context files live in two places, kept in sync
- **Context files:** PROJECT_NOTES.md, DECISIONS.md, PROGRESS.md, INTERVIEW_PREP.md, CONCEPT_NOTES.md and the blueprint.
- **Place 1, the Claude Project "SrutaBodha":** every chat in the project can read these, so this copy is the **source of truth**. (INTERVIEW_PREP.md and CONCEPT_NOTES.md sit under `claude/` in the Project.)
- **Place 2, the repo folder `C:\projects\ShrutaBodha\docs\`:** a mirror, committed with the code, so the context travels with the project.
- **Whenever Claude changes a context file, it updates both places in the same turn**, without being asked. At the start of a session, Claude reads the Project copies.
- If the repo folder isn't connected to the chat, Claude updates the Project copy and says the repo mirror needs syncing next time the folder is connected.
- If the user edits a repo copy by hand, tell Claude so it can copy the change back to the Project.
- Note: the Project's doc list shows each file's *created* date, not when it was last edited, so an updated file can look old there.

## 8c. Rule: tests are part of every feature (D16)
- **Done means:** code + tests + `mvnw test` green. A feature without tests isn't finished.
- **Which kind of test:**
  - Plain unit tests (JUnit + Mockito, no Spring context) for services, domain logic and anything with branches. Fast, the bulk of the suite.
  - Slice tests for the edges: `@WebMvcTest` for controllers (HTTP mapping, validation, error responses), `@DataJpaTest` for repositories with custom queries.
  - `@SpringBootTest` (whole app) sparingly. The generated `contextLoads` test is one. It runs on Testcontainers, so it needs Docker Desktop running.
- **Style:** AssertJ assertions, test names that state the behaviour (`returnsNotFoundWhenVideoMissing`), Arrange / Act / Assert.
- **Claude's part:** design each feature with its tests in mind, review tests as strictly as code, and add a testing Q&A to INTERVIEW_PREP.md when a new technique comes up.
- **Database tests use Testcontainers (D20):** `@DataJpaTest` and `@SpringBootTest` import the shared `TestcontainersConfiguration` (throwaway `pgvector/pgvector:pg17`). `mvnw test` needs Docker Desktop running, not `docker compose up`. No H2.

## 8e. Rule: revision notes web page
- The [revision notes page](https://claude.ai/artifact/SzndZDJgrwQWiJhwuX7114) (4b) is built from INTERVIEW_PREP.md and CONCEPT_NOTES.md.
- **Claude republishes it at the end of every step** (when the step's commit is prepared), adding the new Q&As and concept notes, and records the date in 4b. If it can't, it says so and lists it in PROGRESS open items.
- **No longer paused during the sprint (changed 2026-12-26):** the user wants every question on the page as the project goes (8a).

## 8d. Rule: concept notes (D19)
- `CONCEPT_NOTES.md` holds detailed explanations of concepts, one numbered section each. INTERVIEW_PREP.md stays short and links to them.
- **Each note follows:** what it is → why it exists → how it works → in this project → at scale → common mistakes. Subsections are numbered (e.g. 2.3) so links and references stay stable.
- **Add a note** when a concept gets an in-depth explanation in chat or the user asks for notes on it. Then link it from every related Q&A with 📖.
- When adding a note, update the Contents list at the top, and don't renumber existing sections (links depend on the anchors). New notes go at the end.
- **§6 Access modifiers cheat sheet is living:** whenever a new kind of class or member appears (service, controller, DTO, config, constant…), add a row with the template Element | Choice | Who needs access | Why not narrower | Why not wider, and move "planned" rows to confirmed once written.

## 8f. Rule: every answer covers the interview angle (set 2026-12-23)
- Whenever the user asks a technical question, answer it first, then add a short interview part:
  1. **How to say it:** a 2-3 sentence answer to say out loud, using this project as the example
  2. **Likely follow-ups:** the 1-3 questions an interviewer would ask next, with brief answers
  3. **At scale:** what changes at millions of users or rows, when relevant
- Keep it proportionate: a quick syntax or error question gets one line or nothing extra.
- Say when a topic is rarely asked, so time isn't spent on it.
- **Name the design pattern (set 2026-12-26):** whenever code uses one, say which it is, the problem it solves, what the code would look like without it, and how to say it in an interview. Say so when no pattern is involved rather than forcing one.
- Add good questions to INTERVIEW_PREP.md (8a).
- During the sprint (see PROGRESS.md), keep the interview part short so building stays on schedule.

## 9. Out of scope for now
- Load and performance testing (phase 11)
- Broad end-to-end integration tests (phase 11). Testcontainers itself is already used from Phase 2 (D20).
- Kubernetes
- Fancy frontend
