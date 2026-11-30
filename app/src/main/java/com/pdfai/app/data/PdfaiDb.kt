package com.pdfai.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Local database (plain SQLite, no extra library).
 * User data must survive app updates: never drop tables. Add migration steps in [onUpgrade].
 */
class PdfaiDb(context: Context) : SQLiteOpenHelper(context, "pdfai.db", null, DB_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE documents (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                sha256 TEXT NOT NULL UNIQUE,
                uri TEXT NOT NULL,
                name TEXT NOT NULL,
                size_bytes INTEGER NOT NULL,
                page_count INTEGER NOT NULL,
                added_at INTEGER NOT NULL,
                last_used_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE stages (
                doc_id INTEGER NOT NULL,
                stage TEXT NOT NULL,
                status TEXT NOT NULL,
                units_done INTEGER NOT NULL DEFAULT 0,
                units_total INTEGER NOT NULL DEFAULT 0,
                updated_at INTEGER NOT NULL,
                PRIMARY KEY (doc_id, stage),
                FOREIGN KEY (doc_id) REFERENCES documents(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE results (
                doc_id INTEGER NOT NULL,
                kind TEXT NOT NULL,
                method TEXT NOT NULL,
                payload TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                PRIMARY KEY (doc_id, kind),
                FOREIGN KEY (doc_id) REFERENCES documents(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        createPageTexts(db)
    }

    private fun createPageTexts(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS page_texts (
                doc_id INTEGER NOT NULL,
                page INTEGER NOT NULL,
                text TEXT NOT NULL,
                pf_count INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY (doc_id, page),
                FOREIGN KEY (doc_id) REFERENCES documents(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Migrations only ever ADD things; user data is never dropped.
        if (oldVersion < 2) createPageTexts(db)
        // TODO(migrations): add further steps here for each new DB_VERSION.
    }

    companion object {
        const val DB_VERSION = 2
    }
}
