package com.pdfai.app.domain

import android.net.Uri
import com.pdfai.app.R
import com.pdfai.app.data.DocumentEntity
import com.pdfai.app.data.DocumentRepository
import com.pdfai.app.data.ResultKind
import com.pdfai.app.data.StageStatus
import com.pdfai.app.pdf.PdfInspector
import com.pdfai.app.pdf.TextAccumulator
import com.pdfai.app.pdf.TextExtractor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * The eight user-facing stages of the full-processing pipeline.
 * [implemented] is true only for stages this build can really run. Others are shown as
 * "in development" and are never simulated.
 */
enum class StageId(val key: String, val titleRes: Int, val implemented: Boolean) {
    STRUCTURE("structure", R.string.stage_structure, true),
    TEXT("text", R.string.stage_text, true),
    CHAPTERS("chapters", R.string.stage_chapters, false),
    SUMMARIES("summaries", R.string.stage_summaries, false),
    INSIGHTS("insights", R.string.stage_insights, false),
    TABLES("tables", R.string.stage_tables, false),
    LEARNING("learning", R.string.stage_learning, false),
    REPORT("report", R.string.stage_report, false),
}

enum class RunStatus { IDLE, RUNNING, PAUSED, COMPLETED, FAILED }

enum class RunError { PASSWORD, UNREADABLE, MEMORY, OTHER }

data class StageUi(
    val id: StageId,
    val status: StageStatus,
    val unitsDone: Int = 0,
    val unitsTotal: Int = 0,
)

data class ProcessingState(
    val docId: Long,
    val docName: String,
    val pageCount: Int,
    val run: RunStatus,
    val stages: List<StageUi>,
    val error: RunError? = null,
) {
    /**
     * Real progress over the stages that exist in this build.
     * Returns null (indeterminate) when the amount of work of the running stage is unknown.
     */
    val fraction: Float?
        get() {
            val active = stages.filter { it.id.implemented }
            if (active.isEmpty()) return 1f
            var sum = 0f
            for (s in active) {
                when (s.status) {
                    StageStatus.DONE -> sum += 1f
                    StageStatus.RUNNING -> {
                        if (s.unitsTotal <= 0) return null
                        sum += s.unitsDone.toFloat() / s.unitsTotal
                    }
                    else -> Unit
                }
            }
            return sum / active.size
        }

    val currentStage: StageUi?
        get() = stages.firstOrNull { it.status == StageStatus.RUNNING }
            ?: stages.firstOrNull { it.id.implemented && it.status == StageStatus.PENDING }
}

class PipelineEngine(
    private val repo: DocumentRepository,
    private val inspector: PdfInspector,
    private val extractor: TextExtractor,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<ProcessingState?>(null)
    val state: StateFlow<ProcessingState?> = _state.asStateFlow()
    private var job: Job? = null

    /** Shows the saved state of a file without starting any work. */
    fun open(docId: Long) {
        val current = _state.value
        if (current != null && current.docId == docId) return
        job?.cancel()
        scope.launch {
            val doc = repo.get(docId) ?: return@launch
            val stages = loadStages(docId)
            val implemented = stages.filter { it.id.implemented }
            val allDone = implemented.isNotEmpty() && implemented.all { it.status == StageStatus.DONE }
            val anyDone = implemented.any { it.status == StageStatus.DONE }
            val run = when {
                allDone -> RunStatus.COMPLETED
                anyDone -> RunStatus.PAUSED
                else -> RunStatus.IDLE
            }
            _state.value = ProcessingState(doc.id, doc.name, doc.pageCount, run, stages)
        }
    }

    /** Starts (or resumes) processing. Finished stages are kept unless [restart] is true. */
    fun start(docId: Long, restart: Boolean) {
        job?.cancel()
        job = scope.launch {
            val doc = repo.get(docId) ?: return@launch
            if (restart) {
                repo.clearResults(docId)
                repo.clearStages(docId)
            }
            repo.touch(docId)
            var stages = loadStages(docId)
            publish(doc, RunStatus.RUNNING, stages)
            try {
                for (id in StageId.entries) {
                    if (!id.implemented) continue
                    if (stages.first { it.id == id }.status == StageStatus.DONE) continue

                    stages = stages.replace(id) { StageUi(id, StageStatus.RUNNING, 0, 0) }
                    repo.saveStage(docId, id.key, StageStatus.RUNNING.name, 0, 0)
                    publish(doc, RunStatus.RUNNING, stages)

                    runStage(doc, id) { done, total ->
                        currentCoroutineContext().ensureActive()
                        stages = stages.replace(id) { StageUi(id, StageStatus.RUNNING, done, total) }
                        publish(doc, RunStatus.RUNNING, stages)
                        if (done == total || done % 25 == 0) {
                            repo.saveStage(docId, id.key, StageStatus.RUNNING.name, done, total)
                        }
                    }

                    val units = stages.first { it.id == id }.unitsTotal
                    stages = stages.replace(id) { StageUi(id, StageStatus.DONE, units, units) }
                    repo.saveStage(docId, id.key, StageStatus.DONE.name, units, units)
                    publish(doc, RunStatus.RUNNING, stages)
                }
                publish(doc, RunStatus.COMPLETED, stages)
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                fail(doc, stages, RunError.PASSWORD)
            } catch (e: IOException) {
                fail(doc, stages, RunError.UNREADABLE)
            } catch (e: OutOfMemoryError) {
                fail(doc, stages, RunError.MEMORY)
            } catch (e: Exception) {
                fail(doc, stages, RunError.OTHER)
            }
        }
    }

    /** Pauses without losing finished stages or saved pages. A running stage continues when resumed. */
    fun pause() {
        job?.cancel()
        _state.update { s ->
            if (s != null && s.run == RunStatus.RUNNING) {
                s.copy(
                    run = RunStatus.PAUSED,
                    stages = s.stages.map {
                        if (it.status == StageStatus.RUNNING) it.copy(status = StageStatus.PENDING, unitsDone = 0) else it
                    },
                )
            } else {
                s
            }
        }
    }

    fun forget(docId: Long) {
        val s = _state.value
        if (s != null && s.docId == docId) {
            job?.cancel()
            _state.value = null
        }
    }

    private suspend fun runStage(
        doc: DocumentEntity,
        id: StageId,
        onProgress: suspend (done: Int, total: Int) -> Unit,
    ) {
        when (id) {
            StageId.STRUCTURE -> {
                val result = inspector.analyzeStructure(Uri.parse(doc.uri), onProgress)
                repo.saveResult(doc.id, ResultKind.STRUCTURE.key, "LOCAL", result.toJson().toString())
            }
            StageId.TEXT -> {
                // Pages already saved (from a previous pause) are not extracted again.
                val already = repo.countPageTexts(doc.id)
                if (already < doc.pageCount) {
                    extractor.extract(Uri.parse(doc.uri), already) { page, total, text, presentationForms ->
                        repo.savePageText(doc.id, page, text, presentationForms)
                        onProgress(page, total)
                    }
                }
                // Statistics are rebuilt from the saved pages, in batches, to keep memory small.
                val acc = TextAccumulator()
                var from = 1
                while (true) {
                    val batch = repo.loadPageTexts(doc.id, from, 50)
                    if (batch.isEmpty()) break
                    for (p in batch) acc.add(p.text, p.presentationForms)
                    from = batch.last().page + 1
                }
                repo.saveResult(doc.id, ResultKind.TEXT.key, "TEXT_LAYER", acc.toJson(doc.pageCount).toString())
            }
            else -> Unit // TODO(later phases): the other stages are not implemented yet.
        }
    }

    private suspend fun fail(doc: DocumentEntity, stages: List<StageUi>, error: RunError) {
        val failed = stages.map {
            if (it.status == StageStatus.RUNNING) {
                repo.saveStage(doc.id, it.id.key, StageStatus.FAILED.name, it.unitsDone, it.unitsTotal)
                it.copy(status = StageStatus.FAILED)
            } else {
                it
            }
        }
        _state.value = ProcessingState(doc.id, doc.name, doc.pageCount, RunStatus.FAILED, failed, error)
    }

    private fun publish(doc: DocumentEntity, run: RunStatus, stages: List<StageUi>) {
        _state.value = ProcessingState(doc.id, doc.name, doc.pageCount, run, stages)
    }

    private suspend fun loadStages(docId: Long): List<StageUi> {
        val saved = repo.loadStages(docId)
        return StageId.entries.map { id ->
            val rec = saved[id.key]
            val status = when {
                !id.implemented -> StageStatus.UNAVAILABLE
                rec?.status == StageStatus.DONE.name -> StageStatus.DONE
                else -> StageStatus.PENDING
            }
            StageUi(id, status, rec?.unitsDone ?: 0, rec?.unitsTotal ?: 0)
        }
    }

    private fun List<StageUi>.replace(id: StageId, transform: (StageUi) -> StageUi): List<StageUi> =
        map { if (it.id == id) transform(it) else it }
}
