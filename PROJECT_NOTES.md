# VoxQuery implementation notes

## Implemented in this starter

- Four Spring Boot services with independent ports.
- PDF ingestion with PDFBox extraction, page-aware chunking, Ollama embeddings, and PostgreSQL pgvector storage.
- Semantic retrieval and Ollama chat generation with source metadata returned to the caller.
- STT/TTS Spring endpoints that proxy to Python sidecars.
- Whisper and Piper local sidecar examples.
- Angular 17 interface for PDF upload, document listing, and text-based RAG questions.

## Important scope notes

This is a starter implementation, not a verified production release. Run the services locally and validate the exact library/runtime versions in your environment. The first iteration does not yet include frontend microphone recording/playback controls, persisted conversation sessions, document deletion, authentication, OCR, or automated end-to-end tests. The README lists only the implemented basic flow and future enhancements separately.

## Suggested next implementation tasks

1. Add exception handlers that return consistent JSON errors.
2. Add integration tests with Testcontainers or a disposable PostgreSQL instance.
3. Add a browser MediaRecorder workflow and connect it to `/api/stt/transcribe`.
4. Add answer audio playback by calling `/api/tts/synthesize`.
5. Add chat session persistence and document deletion.
6. Add request validation, upload limits, and per-user document authorization before any public deployment.
