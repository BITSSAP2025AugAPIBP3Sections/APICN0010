# VoxQuery — Intelligent Voice-Based Document Assistant

VoxQuery is a voice-enabled Retrieval-Augmented Generation (RAG) application. Users can upload PDF documents, ask questions using text or speech, receive answers grounded in document content, inspect retrieved source snippets, and listen to generated audio.

## Features

- PDF upload, text extraction, chunking, and embedding generation
- Multiple document ingestion (documents are stored independently)
- Semantic retrieval using PostgreSQL and pgvector
- Local LLM responses through Ollama
- Voice input through a Whisper-powered Python sidecar and browser MediaRecorder
- Spoken answers through a Piper-powered Python sidecar and browser audio playback
- Angular interface with document upload and text chat
- Health endpoints for backend services

> This repository is an educational implementation. It is designed for local development and demonstration, not production deployment. Authentication, authorization, malware scanning, rate limiting, and robust multi-tenant isolation are not included.

## Architecture

```text
Angular 17 (4200)
   |-- upload PDF ----------------------> document-service (8081)
   |                                        |-- PDFBox extraction
   |                                        |-- chunking
   |                                        |-- Ollama embeddings
   |                                        '-- PostgreSQL + pgvector
   |
   |-- ask question -------------------> rag-service (8083)
   |                                        |-- question embedding
   |                                        |-- vector retrieval
   |                                        '-- Ollama chat generation
   |
   |-- audio input --------------------> stt-service (8082) --> Whisper sidecar (5001)
   |
   '-- answer audio ------------------> tts-service (8084) --> Piper sidecar (5002)
```

## Technology stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.4 |
| Frontend | Angular 17 |
| Database | PostgreSQL 16, pgvector |
| LLM | Ollama, `llama3.2:1b` |
| Embeddings | Ollama, `nomic-embed-text` |
| PDF extraction | Apache PDFBox |
| Speech-to-Text | OpenAI Whisper (local Python package) |
| Text-to-Speech | Piper |
| Infrastructure | Docker Compose |

## Prerequisites (macOS)

Install Java 21, Maven (or use the Maven wrapper if added), Node.js 20+, Angular CLI 17, Python 3.10+, Docker Desktop, and ffmpeg.

```bash
brew install openjdk@21 maven node python@3.11 ffmpeg
brew install --cask docker
npm install -g @angular/cli@17
```

Start Docker Desktop before continuing.

## Run locally

### 1. Start PostgreSQL and Ollama

```bash
docker compose up -d
```

Pull the local models:

```bash
docker exec -it voxquery-ollama ollama pull nomic-embed-text
docker exec -it voxquery-ollama ollama pull llama3.2:1b
```

### 2. Start the backend services

Open four terminal tabs from the repository root. For each service:

```bash
cd services/document-service && mvn spring-boot:run
cd services/stt-service && mvn spring-boot:run
cd services/rag-service && mvn spring-boot:run
cd services/tts-service && mvn spring-boot:run
```

The services use the following ports:

- Document service: `8081`
- STT service: `8082`
- RAG service: `8083`
- TTS service: `8084`

The STT and TTS services proxy requests to local Python sidecars. Start those before using voice features.

### 3. Start the Python speech sidecars

Create a virtual environment and install dependencies:

```bash
python3 -m venv .venv
source .venv/bin/activate
pip install -r speech/requirements.txt
```

Whisper sidecar (terminal tab 5):

```bash
python speech/stt_server.py
```

Piper sidecar (terminal tab 6):

```bash
python speech/tts_server.py
```

The sidecars listen on ports `5001` and `5002`. The first Whisper request may download its model. Piper downloads its voice model on first run.

### 4. Start Angular

```bash
cd frontend
npm install
ng serve
```

Open [http://localhost:4200](http://localhost:4200).

## First-time usage

1. Upload a text-based PDF using the Documents panel.
2. Wait for the ingestion response to confirm the number of indexed chunks.
3. Enter a question in the chat panel.
4. Review the answer and retrieved source excerpts.
5. Use the microphone/audio controls after the Python sidecars are running.

Scanned PDFs need OCR, which is not included in this version.

## API endpoints

| Service | Method | Endpoint | Purpose |
|---|---|---|---|
| document | GET | `/health` | Health check |
| document | POST | `/api/documents/upload` | Upload and index a PDF (`file` form field) |
| document | GET | `/api/documents` | List indexed documents |
| rag | GET | `/health` | Health check |
| rag | POST | `/api/rag/answer` | Ask a question |
| stt | GET | `/health` | Health check |
| stt | POST | `/api/stt/transcribe` | Transcribe uploaded audio (`audio` form field) |
| tts | GET | `/health` | Health check |
| tts | POST | `/api/tts/synthesize` | Convert JSON text to WAV audio |

Example RAG request:

```bash
curl -X POST http://localhost:8083/api/rag/answer \
  -H 'Content-Type: application/json' \
  -d '{"query":"Summarize the uploaded document","debugMode":true}'
```

Example upload:

```bash
curl -X POST http://localhost:8081/api/documents/upload \
  -F 'file=@./sample.pdf'
```

## Configuration

Services can be configured using environment variables:

| Variable | Default | Used by |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/voxquery` | document, rag |
| `DB_USERNAME` | `voxuser` | document, rag |
| `DB_PASSWORD` | `voxpass` | document, rag |
| `OLLAMA_URL` | `http://localhost:11434` | document, rag |
| `OLLAMA_CHAT_MODEL` | `llama3.2:1b` | rag |
| `OLLAMA_EMBED_MODEL` | `nomic-embed-text` | document, rag |
| `STT_SIDECAR_URL` | `http://localhost:5001` | stt |
| `TTS_SIDECAR_URL` | `http://localhost:5002` | tts |

## Database

The `database/init.sql` script enables the pgvector extension and creates a `document_chunks` table with a 768-dimensional embedding column. The embedding model configured above must therefore return 768-dimensional vectors.

## Troubleshooting

| Symptom | Possible fix |
|---|---|
| Ollama connection refused | Ensure Docker Desktop and `docker compose up -d` are running |
| Model not found | Pull both models using the commands above |
| Empty retrieval results | Upload a text-based PDF with enough content and check that ingestion completed |
| PDF has no extracted text | It may be scanned; OCR is not included |
| STT endpoint unavailable | Start `speech/stt_server.py` and check port 5001 |
| TTS endpoint unavailable | Start `speech/tts_server.py` and check port 5002 |
| First answer is slow | Ollama may be loading the model into memory |

## Stop services

Stop each Java/Python process with `Ctrl+C`, then run:

```bash
docker compose down
```

## Future improvements

- User accounts and document-level access control
- OCR support for scanned PDFs
- Persistent chat sessions and conversation history
- Document deletion and re-indexing
- Streaming responses and live microphone capture
- Automated integration tests and CI pipeline
