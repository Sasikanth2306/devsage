# DevSage

**An AI technical support and knowledge assistant for software engineers.** DevSage answers questions using a company's own runbooks, troubleshooting guides and incident history, and shows the exact passages behind every answer. When the knowledge base doesn't contain the answer, it says so instead of guessing.

> *"Our payment service is returning HTTP 503 errors after deployment. What should I check first?"*
>
> DevSage retrieves the payment-service runbook, the deployment guide and a past incident with the same symptoms, answers with numbered citations (`[1]`, `[2]`), and offers to open an incident if the problem is still unresolved.

## Screenshots

**Assistant: a grounded answer with cited sources**

![Assistant answer with cited sources](docs/screenshots/assistant.png)

**Troubleshoot: similar past incidents, likely causes and a cited plan**

![Troubleshooting plan](docs/screenshots/troubleshoot.png)

**Knowledge base: uploaded documents and their processing status**

![Knowledge base](docs/screenshots/knowledge-base.png)

## Features

| Module | What it does |
|---|---|
| Document management | Upload PDF, TXT and Markdown. Visibility is per document: organization, team or private. |
| Document processing | Async pipeline: Apache Tika extraction (keeps PDF page numbers), token chunking with overlap, batched embeddings, status tracking, retries with exponential backoff, duplicate detection by SHA-256. |
| Knowledge retrieval | **Hybrid search**: pgvector cosine similarity plus PostgreSQL full-text search, merged with Reciprocal Rank Fusion. It catches exact error codes, exception names and endpoints that embeddings blur. |
| AI response engine | Spring AI `ChatClient` with a grounded prompt. Works with Ollama (default, local and free) or OpenAI. |
| Source citations | Each answer stores which chunks were provided and which were actually cited, with file name, page number and passage. |
| Conversation management | Conversations and messages in MySQL. Short follow-up questions borrow context from the previous question for retrieval. |
| Access control | JWT with roles (`ADMIN`, `ENGINEER`, `VIEWER`). **Authorization is enforced inside the retrieval SQL**, so unauthorized text never reaches ranking, the prompt or the response. |
| Hallucination control | Two gates: no LLM call unless retrieval clears a relevance threshold, and the model must emit a refusal token when the sources don't answer. Uncited answers are flagged. |
| Feedback & evaluation | Thumbs up/down with reasons. An admin dashboard shows the grounded-answer rate and satisfaction. A labelled evaluation set measures retrieval hit rate, MRR, citation precision, keyword coverage, correct refusals and the unsupported-answer rate. |
| **Incident troubleshooting** | Paste an error: DevSage retrieves similar past incidents and relevant runbooks *separately*, then returns a structured plan (likely causes, ordered steps, escalation) where every item cites its source. Resolved incidents are indexed back into the knowledge base. |

## Architecture

```mermaid
flowchart LR
  UI[React + TypeScript + MUI<br/>React Query] -->|JWT| API[Spring Boot 4 API]
  API --> MySQL[(MySQL<br/>users, documents, conversations,<br/>messages, sources, feedback,<br/>incidents, evaluations)]
  API --> PG[(PostgreSQL + pgvector<br/>document_chunks:<br/>embedding + tsvector + access columns)]
  API --> LLM[Spring AI<br/>Ollama or OpenAI]

  subgraph Ingestion ["Async ingestion (@Async + sweeper)"]
    U[Upload] --> T[Tika extract] --> C[Chunk] --> E[Embed in batches] --> S[Store chunks]
  end
  API -.-> Ingestion
```

**Why two databases?** MySQL holds relational application data with foreign keys and constraints. PostgreSQL with pgvector holds only the knowledge base, so the vector index and full-text index sit together and one SQL statement can combine similarity, keyword rank and access filtering. The two schemas are versioned independently by separate Liquibase changelogs.

### Answer pipeline

1. **Retrieve.** Embed the question, then run the vector query and the keyword query under the same access predicate.
2. **Fuse.** Combine both result lists with RRF (`score = Σ 1/(60 + rank)`). This needs no score normalization, which matters because cosine similarity and `ts_rank_cd` use unrelated scales.
3. **Gate.** Keep only passages with similarity ≥ `min-similarity`, or ≥ `keyword-supported-similarity` if a keyword also matched. If none pass, return the "not enough information" answer **without calling the LLM**.
4. **Generate.** Send a system prompt with numbered sources and strict rules: cite with `[n]`, reply `INSUFFICIENT_CONTEXT` if unsupported, and add follow-up questions.
5. **Verify.** Parse the citations and drop any that point to sources that don't exist. Mark which sources were cited, and flag answers with no citations as not grounded.
6. **Persist.** Save the message, its `message_sources` and its latency. The LLM call runs outside any database transaction.

### Document-level authorization

Each chunk row copies its source's `owner_id`, `team` and `visibility`. Every retrieval query includes:

```sql
(c.visibility = 'ORGANIZATION' OR c.owner_id = :userId OR (c.visibility = 'TEAM' AND c.team = :team))
```

Changing a document's visibility updates its chunk rows in the same request. The integration test checks that another user's question never puts a private document's text into the LLM prompt.

## Data model

```mermaid
erDiagram
  users ||--o{ documents : owns
  users ||--o{ conversations : owns
  conversations ||--o{ messages : contains
  messages ||--o{ message_sources : cites
  messages ||--o{ feedback : rated_by
  users ||--o{ feedback : gives
  users ||--o{ incidents : reports
  conversations |o--o{ incidents : escalated_to
  eval_runs ||--o{ eval_results : has
  documents ||..o{ document_chunks : "chunks (pgvector DB)"
  incidents ||..o{ document_chunks : "chunks (pgvector DB)"
```

Tables: `users`, `documents`, `conversations`, `messages`, `message_sources`, `feedback`, `incidents`, `eval_runs` and `eval_results` in MySQL, and `document_chunks` in PostgreSQL. See [`backend/src/main/resources/db/changelog`](backend/src/main/resources/db/changelog).

## Tech stack

| Layer | Technology |
|---|---|
| Frontend | React 19, TypeScript, Material UI, TanStack React Query, Vite |
| Backend | Java 21, Spring Boot 4.1, Spring Security (stateless JWT, BCrypt), virtual threads |
| AI | Spring AI 2.1 (Ollama llama3.1:8b + nomic-embed-text by default, OpenAI optional), Apache Tika |
| Knowledge base | PostgreSQL 17 + pgvector (HNSW, cosine) + full-text search (GIN) |
| Application data | MySQL 8.4, Liquibase migrations |
| API docs | springdoc OpenAPI + Swagger UI |
| Testing | JUnit 5, Mockito, Testcontainers (real MySQL + pgvector) |
| Delivery | Docker, Docker Compose, GitHub Actions |

## Running it

DevSage runs fully locally and for free with [Ollama](https://ollama.com). OpenAI is optional.

### Windows 11 (PowerShell)

**1. Install the tools:** [Docker Desktop](https://www.docker.com/products/docker-desktop/), [Ollama for Windows](https://ollama.com/download/windows) and [Git](https://git-scm.com/download/win). For development you also need [JDK 21](https://adoptium.net/) and [Node.js 22](https://nodejs.org/). Running the 8B model comfortably takes at least 16 GB of RAM. Give Docker Desktop at least 6 GB of memory (*Settings → Resources*), and stop other Docker stacks while building.

**2. Pull the models** (one time, about 5 GB):

```powershell
ollama pull llama3.1:8b
ollama pull nomic-embed-text
ollama list    # both should be listed
```

**3. Configure:**

```powershell
cd devsage
Copy-Item .env.example .env
notepad .env
```

In `.env`, set `JWT_SECRET` to a long random string and `DEVSAGE_ADMIN_PASSWORD` to a password you choose. Leave `AI_PROVIDER=ollama`. To generate a secret:

```powershell
[Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Maximum 256 }))
```

**4. Start everything:**

```powershell
docker compose up --build
```

Open **http://localhost:3000** and sign in as `admin` with your password. The sample runbooks take a minute or two to process; their status shows on the *Knowledge base* page. Swagger UI is at http://localhost:8080/swagger-ui.html (or the `BACKEND_PORT` you set in `.env`).

The backend container reaches the Ollama app on your PC through `host.docker.internal:11434`. Make sure Ollama is running (it has a tray icon).

To stop the stack, run `docker compose down`. Add `-v` to also delete the data.

### Development mode on Windows (hot reload)

Run only the databases in Docker, and run the backend and frontend directly:

```powershell
docker compose up -d mysql pgvector

# terminal 1: backend on http://localhost:8080
cd backend
$env:DEVSAGE_ADMIN_PASSWORD = "admin-password-here"
.\mvnw.cmd spring-boot:run      # or: mvn spring-boot:run

# terminal 2: frontend on http://localhost:5173
cd frontend
npm install
npm run dev
```

Outside Docker, the backend's defaults already point at the compose databases (`localhost:3307` for MySQL, `localhost:5433` for pgvector) and at Ollama on `localhost:11434`, so no other variables are needed.

### macOS / Linux

The same steps work; use `cp .env.example .env` instead of `Copy-Item`.

### Using OpenAI instead

Set `AI_PROVIDER=openai` and `OPENAI_API_KEY=sk-...` in `.env`. The account needs API credit. Both providers use 768-dimension embeddings, so they share one schema. Re-upload your documents after switching, because vectors from different models can't be compared.

### Ollama inside Docker (no Ollama app)

```powershell
# in .env: OLLAMA_URL=http://ollama:11434
docker compose --profile local-llm up --build
docker compose exec ollama ollama pull llama3.1:8b
docker compose exec ollama ollama pull nomic-embed-text
```

### Postman

Import [`docs/postman/DevSage.postman_collection.json`](docs/postman/DevSage.postman_collection.json), set the `adminPassword` collection variable, and run **Auth / Login as admin**. The token, plus the ids of anything you create, are saved for the following requests automatically. Running *Register engineer* or *Login* switches the saved token to that user, so the Admin folder then returns 403. Run *Login as admin* again to switch back.

### Troubleshooting

| Symptom | Fix |
|---|---|
| Chat returns *"The AI provider is unavailable"* (HTTP 503) | Ollama isn't running or isn't reachable. Run `ollama list` and check that http://localhost:11434 answers. |
| Documents stay *failed* with an embedding error | Run `ollama pull nomic-embed-text`, then use the retry button on the document. |
| Answers are slow | That's normal for an 8B model on CPU. A first answer can take 30 to 150 seconds. For speed, run `ollama pull llama3.2:3b` and set `OLLAMA_CHAT_MODEL=llama3.2:3b` (about 10x faster, but it adds citations less reliably). |
| *ports are not available* / *port is already allocated* | Another program uses that port. DevSage publishes MySQL on **3307** and pgvector on **5433** to avoid local installs. Change `MYSQL_PORT`, `PGVECTOR_PORT`, `BACKEND_PORT` or `FRONTEND_PORT` in `.env`. Find the culprit with `netstat -ano \| findstr :8080`. |
| Build fails with `EOF` or the backend container is killed | Docker Desktop is out of memory. Give it at least 6 GB (*Settings → Resources*, or `memory=6GB` in `%UserProfile%\.wslconfig`, then `wsl --shutdown`), and stop other stacks first with `docker compose down` in their folder. The Ollama app runs outside Docker, so it doesn't count against this limit. |

## API

The interactive docs are at **http://localhost:8080/swagger-ui.html**. The main endpoints:

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/v1/auth/register`, `/api/v1/auth/login` | Get a JWT |
| POST | `/api/v1/documents` | Upload a knowledge document (202, processed asynchronously) |
| GET | `/api/v1/documents/{id}/status` | Check processing status |
| POST | `/api/v1/documents/{id}/retry` | Retry a failed document |
| PATCH | `/api/v1/documents/{id}` | Change visibility or team (re-scopes its chunks) |
| POST | `/api/v1/conversations` | Create a conversation |
| POST | `/api/v1/conversations/{id}/messages` | Ask a technical question |
| GET | `/api/v1/conversations/{id}/messages` | Get conversation history with sources |
| POST | `/api/v1/feedback` | Submit feedback on a response |
| POST | `/api/v1/troubleshoot` | Get a cited troubleshooting plan for an error |
| POST/GET/PATCH | `/api/v1/incidents` | Open, list and resolve incidents |
| POST/GET | `/api/v1/admin/evaluations` | Run and inspect evaluations (admin) |
| GET | `/api/v1/admin/feedback/summary` | Answer-quality dashboard (admin) |

## Evaluation

[`eval/devsage-eval.json`](backend/src/main/resources/eval/devsage-eval.json) contains 14 labelled questions: 11 answerable from the sample data, each with its expected sources and key facts, and 3 that are deliberately unanswerable. A run sends each question through the real pipeline and records:

- **Retrieval hit rate** and **MRR**: whether an expected source was retrieved, and how high it ranked.
- **Citation precision**: the share of cited sources that were expected sources.
- **Keyword coverage**: the share of expected facts that appear in the answer.
- **Correct refusals**: whether unanswerable questions were declined.
- **Unsupported-answer rate**: answers to unanswerable questions, plus answers with no citation.

## Tests

```bash
cd backend && ./mvnw verify      # Windows: .\mvnw.cmd verify   (Docker Desktop must be running for the Testcontainers tests)
```

There are 44 tests. The unit tests cover rank fusion, access rules, citation parsing, evaluation metrics, PDF page extraction and retry backoff. The Mockito tests cover the answer service's refusal paths and upload rules. Six Testcontainers integration tests run against real MySQL 8.4 and pgvector. They cover private-document isolation (including what reaches the LLM prompt), duplicate uploads, the no-guess fallback, feedback, the incident-to-troubleshooting loop and role checks. The LLM and embedding model are replaced with deterministic fakes, so CI needs no API key.

## Acknowledgements

The initial idea came from [RAG_Spring_AI](https://github.com/srujanreddynadipi/RAG_Spring_AI) by srujanreddynadipi, a Spring Boot, pgvector and React RAG chatbot. DevSage is a separate implementation written from scratch, with a different architecture and feature set.
