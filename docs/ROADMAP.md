# Roadmap (what is done / what remains)

## Done (v0.5.0+5)
1 Skeleton + identity | 2 Data layer | 3 PDF read + text extraction | 4 OCR | 5 Language, Arabic normalization, type/topic, chapters

## Remaining (proposed order)
6  Extractive content (no model): overall summary, per-chapter summaries, key ideas, important info,
   names/dates/numbers, tables.
7  Workflow engine + one-tap "Start full processing" button + progress screen
   (ring %, stage list with check / spinner / pending, retry, pause/resume, foreground service).
   Replaces the temporary per-step buttons.
8  Translation (ML Kit on-device, model download, chunked, target-language setting).
9  Results screens: one card per result, detail view, previous/next/back, no re-processing.
10 Local model tier (llama.cpp): device capability check, model download manager,
   Q&A, quizzes (levels), flashcards, mind map, notes, glossary, conclusions/recommendations, final report.
11 Settings + library polish (OCR languages, target language, models, export PDF/Markdown).
12 Usage credit (Keystore storage, expiry, countdown, clock-rollback detection, DB migration v3).
13 Start.io: SDK, manifest App ID placeholder, rewarded flow, no ad during processing, consent.
14 Release prep: bundled fonts, adaptive icon, error/warning colors, privacy policy,
   signing keystore, real-device tests (Arabic PDFs, scanned PDFs, large files).

## Open decisions / required inputs
- Approve error color #C98A8A and warning color #D4A86A (or choose others).
- Add ara/eng traineddata to assets/tessdata/ and Noto Sans Arabic fonts to assets/fonts/.
- Ask Start.io support whether server-side reward verification exists.
- Send real-device results for stages 3-5 (build errors, Arabic quality).
