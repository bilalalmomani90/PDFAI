package com.pdfai.app.data

import android.content.ContentValues
import android.database.Cursor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

class DocumentRepository(private val helper: PdfaiDb) {

    private val _version = MutableStateFlow(0L)

    /** Incremented after every write, so screens can reload. */
    val version: StateFlow<Long> = _version.asStateFlow()

    private fun bump() {
        _version.update { it + 1 }
    }

    suspend fun upsertDocument(
        sha256: String,
        uri: String,
        name: String,
        sizeBytes: Long,
        pageCount: Int,
    ): Long = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        val now = System.currentTimeMillis()
        val existing: Long? = db.rawQuery("SELECT id FROM documents WHERE sha256 = ?", arrayOf(sha256)).use { c ->
            if (c.moveToFirst()) c.getLong(0) else null
        }
        val id: Long
        if (existing != null) {
            val values = ContentValues()
            values.put("uri", uri)
            values.put("name", name)
            values.put("size_bytes", sizeBytes)
            values.put("page_count", pageCount)
            values.put("last_used_at", now)
            db.update("documents", values, "id = ?", arrayOf(existing.toString()))
            id = existing
        } else {
            val values = ContentValues()
            values.put("sha256", sha256)
            values.put("uri", uri)
            values.put("name", name)
            values.put("size_bytes", sizeBytes)
            values.put("page_count", pageCount)
            values.put("added_at", now)
            values.put("last_used_at", now)
            id = db.insertOrThrow("documents", null, values)
        }
        bump()
        id
    }

    suspend fun get(id: Long): DocumentEntity? = withContext(Dispatchers.IO) {
        helper.readableDatabase.rawQuery(
            "SELECT id, sha256, uri, name, size_bytes, page_count, added_at, last_used_at FROM documents WHERE id = ?",
            arrayOf(id.toString()),
        ).use { c -> if (c.moveToFirst()) readDoc(c) else null }
    }

    suspend fun touch(id: Long) = withContext(Dispatchers.IO) {
        val values = ContentValues()
        values.put("last_used_at", System.currentTimeMillis())
        helper.writableDatabase.update("documents", values, "id = ?", arrayOf(id.toString()))
        bump()
    }

    suspend fun libraryItems(limit: Int?): List<LibraryItem> = withContext(Dispatchers.IO) {
        val sql = "SELECT d.id, d.sha256, d.uri, d.name, d.size_bytes, d.page_count, d.added_at, d.last_used_at, " +
            "(SELECT COUNT(*) FROM results r WHERE r.doc_id = d.id) AS result_count, " +
            "(SELECT COUNT(*) FROM stages s WHERE s.doc_id = d.id AND s.status = 'DONE') AS stages_done " +
            "FROM documents d ORDER BY d.last_used_at DESC" +
            (if (limit != null) " LIMIT $limit" else "")
        helper.readableDatabase.rawQuery(sql, null).use { c ->
            val list = ArrayList<LibraryItem>()
            while (c.moveToNext()) {
                list.add(LibraryItem(readDoc(c), c.getInt(8), c.getInt(9)))
            }
            list
        }
    }

    suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        val arg = arrayOf(id.toString())
        db.delete("results", "doc_id = ?", arg)
        db.delete("page_texts", "doc_id = ?", arg)
        db.delete("stages", "doc_id = ?", arg)
        db.delete("documents", "id = ?", arg)
        bump()
    }

    // ---- stages ----

    suspend fun loadStages(docId: Long): Map<String, StageRecord> = withContext(Dispatchers.IO) {
        helper.readableDatabase.rawQuery(
            "SELECT stage, status, units_done, units_total FROM stages WHERE doc_id = ?",
            arrayOf(docId.toString()),
        ).use { c ->
            val map = HashMap<String, StageRecord>()
            while (c.moveToNext()) {
                map[c.getString(0)] = StageRecord(c.getString(0), c.getString(1), c.getInt(2), c.getInt(3))
            }
            map
        }
    }

    suspend fun saveStage(docId: Long, stage: String, status: String, done: Int, total: Int) =
        withContext(Dispatchers.IO) {
            val values = ContentValues()
            values.put("doc_id", docId)
            values.put("stage", stage)
            values.put("status", status)
            values.put("units_done", done)
            values.put("units_total", total)
            values.put("updated_at", System.currentTimeMillis())
            helper.writableDatabase.replace("stages", null, values)
            bump()
        }

    suspend fun clearStages(docId: Long) = withContext(Dispatchers.IO) {
        helper.writableDatabase.delete("stages", "doc_id = ?", arrayOf(docId.toString()))
        bump()
    }

    // ---- results ----

    suspend fun saveResult(docId: Long, kind: String, method: String, payload: String) =
        withContext(Dispatchers.IO) {
            val values = ContentValues()
            values.put("doc_id", docId)
            values.put("kind", kind)
            values.put("method", method)
            values.put("payload", payload)
            values.put("created_at", System.currentTimeMillis())
            helper.writableDatabase.replace("results", null, values)
            bump()
        }

    suspend fun loadResults(docId: Long): List<ResultRecord> = withContext(Dispatchers.IO) {
        helper.readableDatabase.rawQuery(
            "SELECT kind, method, payload, created_at FROM results WHERE doc_id = ?",
            arrayOf(docId.toString()),
        ).use { c ->
            val list = ArrayList<ResultRecord>()
            while (c.moveToNext()) {
                val kind = ResultKind.fromKey(c.getString(0)) ?: continue
                list.add(ResultRecord(kind, c.getString(1), c.getString(2), c.getLong(3)))
            }
            list.sortedBy { it.kind.ordinal }
        }
    }

    suspend fun hasResults(docId: Long): Boolean = withContext(Dispatchers.IO) {
        helper.readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM results WHERE doc_id = ?",
            arrayOf(docId.toString()),
        ).use { c -> c.moveToFirst() && c.getInt(0) > 0 }
    }

    suspend fun clearResults(docId: Long) = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        db.delete("results", "doc_id = ?", arrayOf(docId.toString()))
        db.delete("page_texts", "doc_id = ?", arrayOf(docId.toString()))
        bump()
    }

    // ---- extracted page texts (one row per page, so no row gets too big) ----

    suspend fun savePageText(docId: Long, page: Int, text: String, presentationForms: Int) =
        withContext(Dispatchers.IO) {
            val values = ContentValues()
            values.put("doc_id", docId)
            values.put("page", page)
            values.put("text", text)
            values.put("pf_count", presentationForms)
            helper.writableDatabase.replace("page_texts", null, values)
        }

    suspend fun countPageTexts(docId: Long): Int = withContext(Dispatchers.IO) {
        helper.readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM page_texts WHERE doc_id = ?",
            arrayOf(docId.toString()),
        ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
    }

    suspend fun loadPageText(docId: Long, page: Int): String? = withContext(Dispatchers.IO) {
        helper.readableDatabase.rawQuery(
            "SELECT text FROM page_texts WHERE doc_id = ? AND page = ?",
            arrayOf(docId.toString(), page.toString()),
        ).use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }

    suspend fun loadPageTexts(docId: Long, fromPage: Int, limit: Int): List<PageText> =
        withContext(Dispatchers.IO) {
            helper.readableDatabase.rawQuery(
                "SELECT page, text, pf_count FROM page_texts WHERE doc_id = ? AND page >= ? ORDER BY page LIMIT ?",
                arrayOf(docId.toString(), fromPage.toString(), limit.toString()),
            ).use { c ->
                val list = ArrayList<PageText>()
                while (c.moveToNext()) list.add(PageText(c.getInt(0), c.getString(1), c.getInt(2)))
                list
            }
        }

    private fun readDoc(c: Cursor): DocumentEntity = DocumentEntity(
        id = c.getLong(0),
        sha256 = c.getString(1),
        uri = c.getString(2),
        name = c.getString(3),
        sizeBytes = c.getLong(4),
        pageCount = c.getInt(5),
        addedAt = c.getLong(6),
        lastUsedAt = c.getLong(7),
    )
}
