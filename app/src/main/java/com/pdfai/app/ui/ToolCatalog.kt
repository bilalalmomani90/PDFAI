package com.pdfai.app.ui

import com.pdfai.app.R
import com.pdfai.app.data.ResultKind
import com.pdfai.app.ui.theme.PdfAiToolAccents
import com.pdfai.app.ui.theme.ToolAccent

/** A tool card on the home screen. [available] is true only if this build really implements it. */
data class ToolInfo(
    val titleRes: Int,
    val iconRes: Int,
    val accent: ToolAccent,
    val available: Boolean,
)

object ToolCatalog {
    val tools: List<ToolInfo> = listOf(
        ToolInfo(R.string.tool_analysis, R.drawable.ic_tool_analysis, PdfAiToolAccents.Navy, true),
        ToolInfo(R.string.tool_summary, R.drawable.ic_tool_summary, PdfAiToolAccents.Blue, false),
        ToolInfo(R.string.tool_translation, R.drawable.ic_tool_translation, PdfAiToolAccents.Purple, false),
        ToolInfo(R.string.tool_text, R.drawable.ic_tool_text, PdfAiToolAccents.Navy, true),
        ToolInfo(R.string.tool_qa, R.drawable.ic_tool_qa, PdfAiToolAccents.Blue, false),
        ToolInfo(R.string.tool_quiz, R.drawable.ic_tool_quiz, PdfAiToolAccents.Orange, false),
        ToolInfo(R.string.tool_ocr, R.drawable.ic_tool_ocr, PdfAiToolAccents.Teal, false),
        ToolInfo(R.string.tool_data, R.drawable.ic_tool_data, PdfAiToolAccents.Teal, false),
        ToolInfo(R.string.tool_flashcards, R.drawable.ic_tool_flashcards, PdfAiToolAccents.Green, false),
        ToolInfo(R.string.tool_mindmap, R.drawable.ic_tool_mindmap, PdfAiToolAccents.Purple, false),
        ToolInfo(R.string.tool_notes, R.drawable.ic_tool_notes, PdfAiToolAccents.Blue, false),
    )
}

data class ResultVisual(val titleRes: Int, val iconRes: Int, val accent: ToolAccent)

object ResultCatalog {
    fun visual(kind: ResultKind): ResultVisual = when (kind) {
        ResultKind.STRUCTURE -> ResultVisual(R.string.tool_analysis, R.drawable.ic_tool_analysis, PdfAiToolAccents.Navy)
        ResultKind.SUMMARY -> ResultVisual(R.string.res_summary, R.drawable.ic_tool_summary, PdfAiToolAccents.Blue)
        ResultKind.CHAPTER_SUMMARIES -> ResultVisual(R.string.res_chapters, R.drawable.ic_tool_summary, PdfAiToolAccents.Blue)
        ResultKind.TEXT -> ResultVisual(R.string.res_text, R.drawable.ic_tool_text, PdfAiToolAccents.Navy)
        ResultKind.TRANSLATION -> ResultVisual(R.string.res_translation, R.drawable.ic_tool_translation, PdfAiToolAccents.Purple)
        ResultKind.KEY_IDEAS -> ResultVisual(R.string.res_key_ideas, R.drawable.ic_tool_notes, PdfAiToolAccents.Blue)
        ResultKind.INFO -> ResultVisual(R.string.res_info, R.drawable.ic_tool_data, PdfAiToolAccents.Teal)
        ResultKind.QA -> ResultVisual(R.string.res_qa, R.drawable.ic_tool_qa, PdfAiToolAccents.Blue)
        ResultKind.QUIZ -> ResultVisual(R.string.res_quiz, R.drawable.ic_tool_quiz, PdfAiToolAccents.Orange)
        ResultKind.FLASHCARDS -> ResultVisual(R.string.res_flashcards, R.drawable.ic_tool_flashcards, PdfAiToolAccents.Green)
        ResultKind.MIND_MAP -> ResultVisual(R.string.res_mindmap, R.drawable.ic_tool_mindmap, PdfAiToolAccents.Purple)
        ResultKind.NOTES -> ResultVisual(R.string.res_notes, R.drawable.ic_tool_notes, PdfAiToolAccents.Blue)
        ResultKind.REPORT -> ResultVisual(R.string.res_report, R.drawable.ic_tool_report, PdfAiToolAccents.Navy)
    }
}
