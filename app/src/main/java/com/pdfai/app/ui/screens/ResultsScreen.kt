package com.pdfai.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.pdfai.app.R
import com.pdfai.app.core.AppGraph
import com.pdfai.app.core.Screen
import com.pdfai.app.data.DocumentEntity
import com.pdfai.app.data.ResultKind
import com.pdfai.app.data.ResultRecord
import com.pdfai.app.ui.ResultCatalog
import com.pdfai.app.ui.components.PdfAiCard
import com.pdfai.app.ui.components.ScreenTopBar
import com.pdfai.app.ui.components.SectionTitle
import com.pdfai.app.ui.components.StatusChip
import com.pdfai.app.ui.components.ToolTile
import com.pdfai.app.ui.theme.PdfAiColors
import com.pdfai.app.ui.theme.PdfAiDerivedColors
import com.pdfai.app.ui.theme.Spacing
import org.json.JSONObject

@Composable
fun ResultsScreen(graph: AppGraph, docId: Long) {
    val version by graph.repo.version.collectAsState()
    val doc by produceState<DocumentEntity?>(null, docId, version) {
        value = graph.repo.get(docId)
    }
    val results by produceState(emptyList<ResultRecord>(), docId, version) {
        value = graph.repo.loadResults(docId)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        ScreenTopBar(stringResource(R.string.results_title)) { graph.navigator.pop() }
        val d = doc
        if (d != null) {
            Text(
                text = d.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        SectionTitle(stringResource(R.string.results_ready))
        if (results.isEmpty()) {
            Text(
                text = stringResource(R.string.results_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        results.forEach { record ->
            ResultCard(record) { graph.navigator.push(Screen.Viewer(docId, record.kind)) }
        }

        SectionTitle(stringResource(R.string.common_in_development))
        ResultKind.entries.filter { !it.available }.forEach { kind -> PendingResultRow(kind) }
        Spacer(modifier = Modifier.height(Spacing.xl))
    }
}

@Composable
private fun ResultCard(record: ResultRecord, onClick: () -> Unit) {
    val visual = ResultCatalog.visual(record.kind)
    val preview = when (record.kind) {
        ResultKind.STRUCTURE -> {
            val pages = try {
                JSONObject(record.payload).optInt("pages")
            } catch (e: Exception) {
                0
            }
            stringResource(R.string.preview_pages, pages)
        }
        ResultKind.TEXT -> {
            val withText = try {
                JSONObject(record.payload).optInt("pagesWithText")
            } catch (e: Exception) {
                0
            }
            stringResource(R.string.preview_text, withText)
        }
        else -> ""
    }
    val methodRes = if (record.method == "TEXT_LAYER") R.string.method_text_layer else R.string.method_local
    PdfAiCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolTile(visual.iconRes, visual.accent)
            Spacer(modifier = Modifier.width(Spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(visual.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (preview.isNotEmpty()) {
                    Text(
                        text = preview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(Spacing.xs))
                StatusChip(
                    text = stringResource(methodRes),
                    color = PdfAiColors.Navy,
                    background = PdfAiColors.LightBlue,
                )
            }
        }
    }
}

@Composable
private fun PendingResultRow(kind: ResultKind) {
    val visual = ResultCatalog.visual(kind)
    PdfAiCard(modifier = Modifier.fillMaxWidth().alpha(0.65f)) {
        Row(
            modifier = Modifier.padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolTile(visual.iconRes, visual.accent)
            Spacer(modifier = Modifier.width(Spacing.md))
            Text(
                text = stringResource(visual.titleRes),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            StatusChip(
                text = stringResource(R.string.common_in_development),
                color = PdfAiDerivedColors.TextSecondarySmall,
                background = PdfAiColors.LightBlue,
            )
        }
    }
}
