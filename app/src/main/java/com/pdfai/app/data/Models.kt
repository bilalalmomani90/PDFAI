package com.pdfai.app.data

data class DocumentEntity(
    val id: Long,
    val sha256: String,
    val uri: String,
    val name: String,
    val sizeBytes: Long,
    val pageCount: Int,
    val addedAt: Long,
    val lastUsedAt: Long,
)

data class LibraryItem(
    val doc: DocumentEntity,
    val resultCount: Int,
    val stagesDone: Int,
)

enum class StageStatus { PENDING, RUNNING, DONE, FAILED, UNAVAILABLE }

data class StageRecord(
    val stage: String,
    val status: String,
    val unitsDone: Int,
    val unitsTotal: Int,
)

/** Every result card of the app. [available] is true only when this build can really produce it. */
enum class ResultKind(val key: String, val available: Boolean) {
    STRUCTURE("structure", true),
    SUMMARY("summary", false),
    CHAPTER_SUMMARIES("chapter_summaries", false),
    TEXT("text", true),
    TRANSLATION("translation", false),
    KEY_IDEAS("key_ideas", false),
    INFO("info", false),
    QA("qa", false),
    QUIZ("quiz", false),
    FLASHCARDS("flashcards", false),
    MIND_MAP("mind_map", false),
    NOTES("notes", false),
    REPORT("report", false);

    companion object {
        fun fromKey(key: String): ResultKind? = entries.firstOrNull { it.key == key }
    }
}

data class ResultRecord(
    val kind: ResultKind,
    val method: String,
    val payload: String,
    val createdAt: Long,
)

/** Text of one page as saved after extraction (already cleaned). */
data class PageText(
    val page: Int,
    val text: String,
    val presentationForms: Int,
)
