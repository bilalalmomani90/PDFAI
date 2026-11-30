package com.pdfai.app.ui.screens

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.pdfai.app.R
import com.pdfai.app.core.AppGraph
import com.pdfai.app.core.Screen
import com.pdfai.app.data.DocumentEntity
import com.pdfai.app.data.ResultKind
import com.pdfai.app.data.ResultRecord
import com.pdfai.app.ui.ResultCatalog
import com.pdfai.app.ui.components.InfoRow
import com.pdfai.app.ui.components.PdfAiCard
import com.pdfai.app.ui.components.ScreenTopBar
import com.pdfai.app.ui.components.SectionTitle
import com.pdfai.app.ui.components.SecondaryButton
import com.pdfai.app.ui.components.StatusChip
import com.pdfai.app.ui.theme.PdfAiColors
import com.pdfai.app.ui.theme.PdfAiDerivedColors
import com.pdfai.app.ui.theme.Spacing
import org.json.JSONObject
import java.text.NumberFormat

@Composable
fun ResultViewerScreen(graph: AppGraph, docId: Long, kind: ResultKind) {
    val version by graph.repo.version.collectAsState()
    val doc by produceState<DocumentEntity?>(null, docId, version) {
        value = graph.repo.get(docId)
    }
    val results by produceState(emptyList<ResultRecord>(), docId, version) {
        value = graph.repo.loadResults(docId)
    }
    val index = results.indexOfFirst { it.kind == kind }
    val record = results.getOrNull(index)

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.lg)) {
            ScreenTopBar(stringResource(ResultCatalog.visual(kind).titleRes)) { graph.navigator.pop() }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            if (record == null) {
                Text(
                    text = stringResource(R.string.viewer_missing),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                when (record.kind) {
                    ResultKind.STRUCTURE -> StructureContent(record, doc)
                    ResultKind.TEXT -> TextContent(graph, docId, record)
                    else -> Text(
                        text = stringResource(R.string.viewer_missing),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            SecondaryButton(
                text = stringResource(R.string.viewer_prev),
                onClick = {
                    graph.navigator.replaceTop(Screen.Viewer(docId, results[index - 1].kind))
                },
                enabled = index > 0,
                modifier = Modifier.weight(1f),
            )
            SecondaryButton(
                text = stringResource(R.string.viewer_list),
                onClick = { graph.navigator.pop() },
                modifier = Modifier.weight(1f),
            )
            SecondaryButton(
                text = stringResource(R.string.viewer_next),
                onClick = {
                    graph.navigator.replaceTop(Screen.Viewer(docId, results[index + 1].kind))
                },
                enabled = index >= 0 && index < results.size - 1,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StructureContent(record: ResultRecord, doc: DocumentEntity?) {
    val context = LocalContext.current
    val o = remember(record.payload) {
        try {
            JSONObject(record.payload)
        } catch (e: Exception) {
            null
        }
    }
    if (o == null) {
        Text(
            text = stringResource(R.string.viewer_missing),
            style = MaterialTheme.typography.bodyLarge,
        )
        return
    }
    val pages = o.optInt("pages")
    val uniform = o.optBoolean("uniform")
    val minW = o.optInt("minW")
    val maxW = o.optInt("maxW")
    val minH = o.optInt("minH")
    val maxH = o.optInt("maxH")
    val portrait = o.optInt("portrait")
    val landscape = o.optInt("landscape")

    StatusChip(
        text = stringResource(R.string.method_local),
        color = PdfAiColors.Navy,
        background = PdfAiColors.LightBlue,
    )
    PdfAiCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            InfoRow(stringResource(R.string.structure_pages), pages.toString())
            InfoRow(
                stringResource(R.string.structure_page_size),
                if (uniform) {
                    stringResource(R.string.structure_page_size_uniform, minW, minH)
                } else {
                    stringResource(R.string.structure_page_size_mixed, minW, minH, maxW, maxH)
                },
            )
            InfoRow(
                stringResource(R.string.structure_orientation),
                stringResource(R.string.structure_orientation_value, portrait, landscape),
            )
            if (doc != null) {
                InfoRow(
                    stringResource(R.string.info_size),
                    Formatter.formatShortFileSize(context, doc.sizeBytes),
                )
            }
        }
    }
    Text(
        text = stringResource(R.string.structure_note),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private data class PageLoad(val page: Int, val text: String?)

@Composable
private fun languageLabel(code: String): String = stringResource(
    when (code) {
        "ar" -> R.string.lang_ar
        "fa" -> R.string.lang_fa
        "ur" -> R.string.lang_ur
        "en" -> R.string.lang_en
        "fr" -> R.string.lang_fr
        "es" -> R.string.lang_es
        "de" -> R.string.lang_de
        "it" -> R.string.lang_it
        "pt" -> R.string.lang_pt
        "tr" -> R.string.lang_tr
        "ru" -> R.string.lang_ru
        "uk" -> R.string.lang_uk
        "el" -> R.string.lang_el
        "he" -> R.string.lang_he
        "zh" -> R.string.lang_zh
        "ja" -> R.string.lang_ja
        "ko" -> R.string.lang_ko
        "devanagari" -> R.string.lang_devanagari
        "cyrillic" -> R.string.lang_cyrillic
        "latin_unknown" -> R.string.lang_latin_unknown
        else -> R.string.lang_unknown
    },
)

@Composable
private fun TextContent(graph: AppGraph, docId: Long, record: ResultRecord) {
    val o = remember(record.payload) {
        try {
            JSONObject(record.payload)
        } catch (e: Exception) {
            null
        }
    }
    if (o == null) {
        Text(
            text = stringResource(R.string.viewer_missing),
            style = MaterialTheme.typography.bodyLarge,
        )
        return
    }
    val total = o.optInt("pages")
    val pagesWithText = o.optInt("pagesWithText")
    val pagesEmpty = o.optInt("pagesEmpty")
    val language = o.optString("language", "unknown")
    val primaryLabel = languageLabel(language)
    val secondaryLabel = if (o.has("secondary")) languageLabel(o.optString("secondary")) else null
    val languageText = if (secondaryLabel != null) "$primaryLabel + $secondaryLabel" else primaryLabel
    val numbers = remember { NumberFormat.getIntegerInstance() }

    var page by rememberSaveable { mutableStateOf(1) }
    val loaded by produceState(PageLoad(-1, null), docId, page) {
        value = PageLoad(page, graph.repo.loadPageText(docId, page))
    }

    StatusChip(
        text = stringResource(R.string.method_text_layer),
        color = PdfAiColors.Navy,
        background = PdfAiColors.LightBlue,
    )

    PdfAiCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            InfoRow(stringResource(R.string.text_lang_label), languageText)
            InfoRow(stringResource(R.string.text_pages_with_text), "$pagesWithText / $total")
            if (pagesEmpty > 0) {
                InfoRow(stringResource(R.string.text_pages_empty), pagesEmpty.toString())
            }
            InfoRow(stringResource(R.string.text_chars), numbers.format(o.optLong("chars")))
            InfoRow(stringResource(R.string.text_words), numbers.format(o.optLong("words")))
        }
    }
    Text(
        text = stringResource(R.string.text_lang_approx_note),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (pagesEmpty > 0) {
        Text(
            text = stringResource(R.string.text_empty_note),
            style = MaterialTheme.typography.labelMedium,
            color = PdfAiDerivedColors.Error,
        )
    }

    val arabic = o.optJSONObject("arabic")
    if (arabic != null) {
        val flagsArray = arabic.optJSONArray("flags")
        val flags = ArrayList<String>()
        if (flagsArray != null) {
            for (i in 0 until flagsArray.length()) flags.add(flagsArray.getString(i))
        }
        SectionTitle(stringResource(R.string.text_quality_title))
        PdfAiCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                if (flags.isEmpty()) {
                    Text(
                        text = stringResource(R.string.text_quality_ok),
                        style = MaterialTheme.typography.bodyMedium,
                        color = PdfAiDerivedColors.GreenDeep,
                    )
                }
                for (flag in flags) {
                    val res = when (flag) {
                        "PRESENTATION_FORMS" -> R.string.text_flag_presentation
                        "SPACED_LETTERS" -> R.string.text_flag_spaced
                        "REVERSED_ORDER" -> R.string.text_flag_reversed
                        else -> R.string.text_flag_garbled
                    }
                    Text(
                        text = stringResource(res),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (flag == "PRESENTATION_FORMS") {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            PdfAiDerivedColors.Error
                        },
                    )
                }
                Text(
                    text = stringResource(R.string.text_quality_note),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    SectionTitle(stringResource(R.string.text_page_title))
    Text(
        text = stringResource(R.string.stage_pages, page, total),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Start,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        SecondaryButton(
            text = stringResource(R.string.text_prev_page),
            onClick = { page -= 1 },
            enabled = page > 1,
            modifier = Modifier.weight(1f),
        )
        SecondaryButton(
            text = stringResource(R.string.text_next_page),
            onClick = { page += 1 },
            enabled = page < total,
            modifier = Modifier.weight(1f),
        )
    }
    PdfAiCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            val shown = if (loaded.page == page) loaded else null
            if (shown != null) {
                val text = shown.text
                if (text.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.text_page_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    SelectionContainer {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = stringResource(R.string.text_selectable_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
