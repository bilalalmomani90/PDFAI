package com.pdfai.app.core

import android.content.Context
import com.pdfai.app.data.DocumentRepository
import com.pdfai.app.data.PdfaiDb
import com.pdfai.app.domain.PipelineEngine
import com.pdfai.app.domain.SelectionController
import com.pdfai.app.pdf.PdfInspector
import com.pdfai.app.pdf.TextExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Hand-made dependency holder (no DI library on purpose: zero extra dependencies). */
class AppGraph(context: Context) {
    private val appContext: Context = context.applicationContext

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val repo = DocumentRepository(PdfaiDb(appContext))
    val inspector = PdfInspector(appContext)
    val extractor = TextExtractor(appContext)
    val selection = SelectionController(repo, inspector, scope)
    val engine = PipelineEngine(repo, inspector, extractor, scope)
    val navigator = Navigator()

    fun deleteDocument(id: Long) {
        scope.launch {
            engine.forget(id)
            selection.forget(id)
            repo.delete(id)
        }
    }
}
