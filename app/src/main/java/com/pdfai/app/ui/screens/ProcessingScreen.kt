package com.pdfai.app.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pdfai.app.R
import com.pdfai.app.core.AppGraph
import com.pdfai.app.core.Screen
import com.pdfai.app.data.StageStatus
import com.pdfai.app.domain.ProcessingState
import com.pdfai.app.domain.RunError
import com.pdfai.app.domain.RunStatus
import com.pdfai.app.domain.StageUi
import com.pdfai.app.ui.components.PdfAiCard
import com.pdfai.app.ui.components.PrimaryButton
import com.pdfai.app.ui.components.ScreenTopBar
import com.pdfai.app.ui.components.SecondaryButton
import com.pdfai.app.ui.theme.PdfAiColors
import com.pdfai.app.ui.theme.PdfAiDerivedColors
import com.pdfai.app.ui.theme.Spacing

@Composable
fun ProcessingScreen(graph: AppGraph, docId: Long) {
    val state by graph.engine.state.collectAsState()
    LaunchedEffect(docId) { graph.engine.open(docId) }
    val current = state
    val s = if (current != null && current.docId == docId) current else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        ScreenTopBar(stringResource(R.string.processing_title)) { graph.navigator.pop() }
        if (s == null) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PdfAiColors.Blue)
            }
        } else {
            ProcessingContent(graph, s)
        }
    }
}

@Composable
private fun ProcessingContent(graph: AppGraph, s: ProcessingState) {
    val fraction = s.fraction

    PdfAiCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(
                text = s.docName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (s.run == RunStatus.RUNNING && fraction == null) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = PdfAiColors.Blue,
                    trackColor = PdfAiColors.LightBlue,
                )
            } else {
                LinearProgressIndicator(
                    progress = { fraction ?: 0f },
                    modifier = Modifier.fillMaxWidth(),
                    color = PdfAiColors.Blue,
                    trackColor = PdfAiColors.LightBlue,
                )
            }
            val percent = ((fraction ?: 0f) * 100).toInt()
            Text(
                text = stringResource(R.string.processing_percent, percent),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = stringResource(R.string.processing_scope_note),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    val statusText: String = when (s.run) {
        RunStatus.IDLE -> stringResource(R.string.status_idle)
        RunStatus.RUNNING -> {
            val stage = s.currentStage
            if (stage != null) {
                stringResource(R.string.status_running_stage, stringResource(stage.id.titleRes))
            } else {
                stringResource(R.string.status_idle)
            }
        }
        RunStatus.PAUSED -> stringResource(R.string.status_paused)
        RunStatus.COMPLETED -> stringResource(R.string.status_completed)
        RunStatus.FAILED -> stringResource(R.string.status_failed)
    }
    Text(
        text = statusText,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
    )
    if (s.run == RunStatus.FAILED) {
        val errorRes = when (s.error) {
            RunError.PASSWORD -> R.string.error_password
            RunError.UNREADABLE -> R.string.error_unreadable
            RunError.MEMORY -> R.string.error_memory
            else -> R.string.error_other
        }
        Text(
            text = stringResource(errorRes),
            style = MaterialTheme.typography.bodyMedium,
            color = PdfAiDerivedColors.Error,
        )
    }

    PdfAiCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm)) {
            s.stages.forEach { stage -> StageRow(stage) }
        }
    }

    when (s.run) {
        RunStatus.RUNNING -> SecondaryButton(
            text = stringResource(R.string.action_pause),
            onClick = { graph.engine.pause() },
            modifier = Modifier.fillMaxWidth(),
        )
        RunStatus.COMPLETED -> PrimaryButton(
            text = stringResource(R.string.action_view_results),
            onClick = { graph.navigator.replaceTop(Screen.Results(s.docId)) },
            modifier = Modifier.fillMaxWidth(),
        )
        RunStatus.FAILED -> PrimaryButton(
            text = stringResource(R.string.action_retry),
            onClick = { graph.engine.start(s.docId, false) },
            modifier = Modifier.fillMaxWidth(),
        )
        RunStatus.PAUSED -> PrimaryButton(
            text = stringResource(R.string.action_resume),
            onClick = { graph.engine.start(s.docId, false) },
            modifier = Modifier.fillMaxWidth(),
        )
        RunStatus.IDLE -> PrimaryButton(
            text = stringResource(R.string.action_start),
            onClick = { graph.engine.start(s.docId, false) },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    Text(
        text = stringResource(R.string.processing_background_note),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun StageRow(stage: StageUi) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StageMarker(stage.status)
        Spacer(modifier = Modifier.width(Spacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(stage.id.titleRes),
                style = MaterialTheme.typography.bodyLarge,
                color = if (stage.status == StageStatus.UNAVAILABLE) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            if (stage.status == StageStatus.UNAVAILABLE) {
                Text(
                    text = stringResource(R.string.common_in_development),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (stage.status == StageStatus.RUNNING && stage.unitsTotal > 0) {
                Text(
                    text = stringResource(R.string.stage_pages, stage.unitsDone, stage.unitsTotal),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StageMarker(status: StageStatus) {
    Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
        when (status) {
            StageStatus.DONE -> Box(
                modifier = Modifier
                    .size(26.dp)
                    .background(PdfAiDerivedColors.GreenTint, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "\u2713",
                    color = PdfAiDerivedColors.GreenDeep,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            StageStatus.RUNNING -> CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = PdfAiColors.Blue,
            )
            StageStatus.PENDING -> Box(
                modifier = Modifier
                    .size(22.dp)
                    .border(1.5.dp, PdfAiColors.TextSecondary, CircleShape),
            )
            StageStatus.FAILED -> Box(
                modifier = Modifier
                    .size(26.dp)
                    .background(PdfAiDerivedColors.ErrorTint, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "!",
                    color = PdfAiDerivedColors.Error,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            StageStatus.UNAVAILABLE -> Text(
                text = "\u2013",
                color = PdfAiColors.TextSecondary,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}
