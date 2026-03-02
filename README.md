# CodeQnA - Local Codebase Q&A Tool

A fully local, AI-powered tool for asking natural language questions about any codebase. Built with Spring Boot and Spring AI, powered by local LLMs via Ollama. No external API calls - everything runs on your machine.

---

## What it does

Point it at a Java, JavaScript/TypeScript, or Python project, ingest the source files, then ask questions in plain English:

- *"How is the booking flow handled?"*
- *"What are the main entities in this project?"*
- *"How is error handling done?"*
- *"Is this a good design pattern?"*

The app chunks your source files, generates embeddings, stores them in a vector store, and uses RAG (Retrieval-Augmented Generation) to retrieve relevant code and answer questions grounded in your actual codebase.

---

## Architecture

```
POST /api/ingest                          POST /api/qna
      │                                         │
      ▼                                         ▼
IngestionService                          QnaService
      │                                         │
      │  walk files                             │  embed question
      │  chunk text                             │  similarity search
      │  embed chunks          ┌────────────────┤
      └──────────────────────► │  VectorStore   │
                               │  (chunks +     │  retrieve top-K chunks
                               │   vectors)     │  build prompt
                               └────────────────┤
                                                │  send to LLM
                                                ▼
                                         qwen2.5-coder:7b
                                         (via Ollama)
                                                │
                                                ▼
                                            answer
```

This pattern is called **RAG — Retrieval-Augmented Generation**:
1. At ingest time: source files → chunks → embeddings → vector store
2. At query time: question → embedding → similarity search → relevant chunks → LLM → answer

---

## Prerequisites

- Java 21
- Maven
- [Ollama](https://ollama.com/download) installed and running
- Vector DB - PostgreSQL with pgvector
- AMD, NVIDIA, or Apple Silicon GPU recommended (CPU works but is slow)

Pull the required models before running:

```bash
ollama pull qwen2.5-coder:7b
ollama pull nomic-embed-text
```

Create a DB in your local PostgreSQL for CodeQnA to use and create pgvector extension:
```postgresql
CREATE EXTENSION IF NOT EXISTS vector;
```

---

## Running the App

```bash
./mvnw spring-boot:run
```

The app starts on `http://localhost:8080`. Ollama must be running on `http://localhost:11434`.

The app can be used through API clients like Postman, CLI tools like curl or through the Swagger client at `http://localhost:8080/swagger-ui.html` 

---

## API

### Ingest a project

```http
POST /api/ingest
Content-Type: application/json

{
  "path": "/absolute/path/to/your/project"
}
```

**Response:**
```json
{
  "status": "success",
  "chunksStored": 142,
  "path": "/absolute/path/to/your/project"
}
```

### Ask a question

```http
POST /api/qna
Content-Type: application/json

{
  "question": "How is error handling done in this project?"
}
```

**Response:**
```json
{
  "question": "How is error handling done in this project?",
  "answer": "Based on the code, error handling is done via..."
}
```

---

## Supported File Types

| Language | Extensions |
|---|---|
| Java | `.java` |
| JavaScript / React | `.js`, `.jsx` |
| TypeScript / Angular | `.ts`, `.tsx` |
| Python | `.py` |
| Config | `.yml`, `.yaml`, `.properties`, `.json` |
| Web | `.html`, `.css` |

Excluded directories: `target`, `build`, `node_modules`, `dist`, `__pycache__`, `.venv`

---

## Configuration

All configuration lives in `src/main/resources/application.yml`:

```yaml
spring:
  ai:
    ollama:
      base-url: http://localhost:11434
      chat:
        model: qwen2.5-coder:7b
        options:
          temperature: 0.1
          num-ctx: 8192
      embedding:
        model: nomic-embed-text
```

Key settings:
- `temperature: 0.1` — low value keeps answers deterministic and factual
- `num-ctx: 8192` — context window size; each request uses ~2000-2500 tokens for 4 retrieved chunks

---

## Known Limitations

- **Structured file chunking** — files like `package.json` and `pom.xml` may be split across chunk boundaries, limiting dependency version analysis.
- **Retrieval coverage** — only the top 4 most semantically similar chunks are sent to the LLM per question. A concept spread across many files may not be fully captured.
- **Model knowledge cutoff** — the LLM's training data has a cutoff date; questions about latest framework versions or recent APIs may not be accurate.

---

## Hardware Notes (AMD GPU)

- Can set `OLLAMA_KEEP_ALIVE=60m` as a system environment variable to keep models warm in VRAM
- The `qwen2.5-coder:7b` model uses ~5-6GB VRAM