# Data model (SQLite, schema v1)
documents -> pages, stages, chunks, results (all ON DELETE CASCADE); settings (key/value).
- Imported PDF is copied to <app documents>/pdfs/<id>.pdf (path derived from id).
- stages: one row per (document, stage_key): status, progress, attempts, error.
- chunks: a row exists only for a finished chunk -> resume inside a stage.
- results: one JSON per (document, result_key) -> opening results never re-processes.
- Startup: recoverInterrupted() turns "running" into "paused" (resume later).
- Migrations: append-only list in lib/data/app_database.dart. Never edit old entries.
- Not stored here yet: usage credit (added in the ads/usage stage as migration v2).
