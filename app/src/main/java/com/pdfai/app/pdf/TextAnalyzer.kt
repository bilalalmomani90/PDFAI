package com.pdfai.app.pdf

import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

enum class Script { ARABIC, LATIN, CYRILLIC, GREEK, HEBREW, DEVANAGARI, HAN, KANA, HANGUL }

object TextAnalyzer {

    /**
     * Converts Arabic presentation forms to normal letters and tidies whitespace.
     * Returns the cleaned text and how many presentation-form characters were found.
     */
    fun normalize(raw: String): Pair<String, Int> {
        var presentationForms = 0
        val sb = StringBuilder(raw.length)
        for (c in raw) {
            val code = c.code
            if (code == 0xFEFF) continue // zero-width no-break space
            if (code in 0xFB50..0xFDFF || code in 0xFE70..0xFEFE) {
                presentationForms++
                sb.append(Normalizer.normalize(c.toString(), Normalizer.Form.NFKC))
            } else {
                sb.append(c)
            }
        }
        val lines = sb.toString().split('\n').map { it.trimEnd() }
        val cleaned = lines.joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trim()
        return Pair(cleaned, presentationForms)
    }

    fun scriptOf(c: Char): Script? {
        if (!Character.isLetter(c)) return null
        val code = c.code
        return when {
            code in 0x0600..0x06FF || code in 0x0750..0x077F || code in 0x08A0..0x08FF ||
                code in 0xFB50..0xFDFF || code in 0xFE70..0xFEFF -> Script.ARABIC
            code in 0x0041..0x005A || code in 0x0061..0x007A || code in 0x00C0..0x024F -> Script.LATIN
            code in 0x0400..0x04FF -> Script.CYRILLIC
            code in 0x0370..0x03FF -> Script.GREEK
            code in 0x0590..0x05FF -> Script.HEBREW
            code in 0x0900..0x097F -> Script.DEVANAGARI
            code in 0x3040..0x30FF -> Script.KANA
            code in 0xAC00..0xD7AF -> Script.HANGUL
            code in 0x4E00..0x9FFF -> Script.HAN
            else -> null
        }
    }

    fun isMark(c: Char): Boolean = Character.getType(c) == Character.NON_SPACING_MARK.toInt()

    /** Small stop-word lists: language is a rough estimate, not a guarantee. */
    val STOPWORDS: Map<String, Set<String>> = mapOf(
        "en" to setOf("the", "and", "of", "to", "in", "is", "that", "for", "it", "with", "as", "was", "on", "are", "be", "this", "by", "at", "from", "or", "an", "have", "not", "which"),
        "fr" to setOf("le", "la", "les", "de", "des", "du", "et", "en", "un", "une", "que", "qui", "dans", "pour", "pas", "sur", "au", "avec", "est", "ce", "il", "se", "ne", "son"),
        "es" to setOf("el", "la", "los", "las", "de", "del", "y", "en", "un", "una", "que", "por", "para", "con", "no", "se", "su", "es", "al", "lo", "como", "más"),
        "de" to setOf("der", "die", "das", "und", "ist", "nicht", "ein", "eine", "zu", "den", "von", "mit", "sich", "auf", "für", "im", "dem", "des", "auch", "als"),
        "it" to setOf("il", "lo", "la", "le", "di", "che", "e", "in", "un", "una", "per", "con", "non", "sono", "del", "della", "da", "si", "al", "più"),
        "pt" to setOf("o", "a", "os", "as", "de", "do", "da", "e", "em", "um", "uma", "que", "para", "com", "não", "se", "por", "mais", "dos", "das", "no", "na"),
        "tr" to setOf("ve", "bir", "bu", "için", "ile", "de", "da", "çok", "olarak", "daha", "gibi", "ama", "en", "mi", "ne", "ise", "olan"),
    )
}

/** Collects statistics page by page, so the result can be rebuilt from saved pages after a pause. */
class TextAccumulator {
    var pagesWithText = 0
    var chars = 0L
    var words = 0L
    private val scriptLetters = LongArray(Script.entries.size)
    private var arabicTokens = 0L
    private var arabicSingle = 0L
    private var arabicStartsAl = 0L
    private var arabicEndsLa = 0L
    private var presentationForms = 0L
    private var replacementChars = 0L
    private var persianMarks = 0L
    private var urduMarks = 0L
    private var cyrillicUk = 0L
    private var cyrillicRu = 0L
    private var latinTokens = 0L
    private val stop = HashMap<String, Long>()

    fun add(text: String, presentationFormCount: Int) {
        presentationForms += presentationFormCount
        chars += text.length
        var letters = 0
        val token = StringBuilder()
        for (c in text) {
            if (c == '\uFFFD') replacementChars++
            val sc = TextAnalyzer.scriptOf(c)
            if (sc != null) {
                letters++
                scriptLetters[sc.ordinal]++
                when (c) {
                    'پ', 'چ', 'ژ', 'گ', '\u06A9', '\u06CC' -> persianMarks++
                    'ٹ', 'ڈ', 'ڑ', 'ں', 'ے', 'ھ' -> urduMarks++
                    'ы', 'э', 'ё' -> cyrillicRu++
                    'і', 'ї', 'є' -> cyrillicUk++
                    else -> Unit
                }
            }
            if (sc != null || TextAnalyzer.isMark(c)) {
                token.append(c)
            } else {
                flushToken(token)
            }
        }
        flushToken(token)
        if (letters >= 20) pagesWithText++
    }

    private fun flushToken(sb: StringBuilder) {
        if (sb.isEmpty()) return
        val t = sb.toString()
        sb.setLength(0)
        words++
        val sc = TextAnalyzer.scriptOf(t[0])
        if (sc == Script.ARABIC) {
            if (arabicTokens < 300_000) {
                arabicTokens++
                val base = t.filter { TextAnalyzer.scriptOf(it) != null }
                if (base.length == 1) arabicSingle++
                if (base.length > 3 && base.startsWith("ال")) arabicStartsAl++
                if (base.length > 3 && base.endsWith("لا")) arabicEndsLa++
            }
        } else if (sc == Script.LATIN && latinTokens < 150_000) {
            latinTokens++
            val low = t.lowercase()
            for ((lang, set) in TextAnalyzer.STOPWORDS) {
                if (low in set) stop[lang] = (stop[lang] ?: 0L) + 1L
            }
        }
    }

    private fun share(s: Script, total: Long): Double =
        if (total == 0L) 0.0 else scriptLetters[s.ordinal].toDouble() / total

    private fun codeFor(script: Script, total: Long): String = when (script) {
        Script.ARABIC -> {
            val ar = scriptLetters[Script.ARABIC.ordinal].coerceAtLeast(1L).toDouble()
            when {
                urduMarks / ar > 0.003 -> "ur"
                persianMarks / ar > 0.02 -> "fa"
                else -> "ar"
            }
        }
        Script.LATIN -> {
            val best = stop.maxByOrNull { it.value }
            if (best != null && latinTokens > 0 && best.value.toDouble() / latinTokens >= 0.12) best.key else "latin_unknown"
        }
        Script.CYRILLIC -> when {
            cyrillicUk > cyrillicRu -> "uk"
            cyrillicRu > 0 -> "ru"
            else -> "cyrillic"
        }
        Script.GREEK -> "el"
        Script.HEBREW -> "he"
        Script.DEVANAGARI -> "devanagari"
        Script.KANA -> "ja"
        Script.HANGUL -> "ko"
        Script.HAN -> if (share(Script.KANA, total) > 0.02) "ja" else "zh"
    }

    private fun round3(x: Double): Double = Math.round(x * 1000.0) / 1000.0

    fun toJson(totalPages: Int): JSONObject {
        val total = scriptLetters.sum()
        val o = JSONObject()
        o.put("pages", totalPages)
        o.put("pagesWithText", pagesWithText)
        o.put("pagesEmpty", (totalPages - pagesWithText).coerceAtLeast(0))
        o.put("chars", chars)
        o.put("words", words)

        if (total < 50) {
            o.put("language", "unknown")
        } else {
            val ranked = Script.entries.sortedByDescending { scriptLetters[it.ordinal] }
            val top = ranked[0]
            o.put("language", codeFor(top, total))
            val second = ranked[1]
            if (share(second, total) >= 0.15) o.put("secondary", codeFor(second, total))
        }
        val scripts = JSONObject()
        for (s in Script.entries) {
            val sh = share(s, total)
            if (sh >= 0.01) scripts.put(s.name.lowercase(), round3(sh))
        }
        o.put("scripts", scripts)

        val arabicLetters = scriptLetters[Script.ARABIC.ordinal]
        if (arabicLetters >= 100) {
            val a = JSONObject()
            val tokens = arabicTokens.coerceAtLeast(1L).toDouble()
            val singleRatio = arabicSingle / tokens
            val presentationRatio = presentationForms.toDouble() / arabicLetters
            val replacementRatio = replacementChars.toDouble() / chars.coerceAtLeast(1L)
            a.put("tokens", arabicTokens)
            a.put("singleLetterRatio", round3(singleRatio))
            a.put("presentationRatio", round3(presentationRatio))
            a.put("replacementRatio", round3(replacementRatio))
            val flags = JSONArray()
            if (presentationRatio > 0.05) flags.put("PRESENTATION_FORMS")
            if (arabicTokens >= 100 && singleRatio > 0.25) flags.put("SPACED_LETTERS")
            if (arabicTokens >= 100 && arabicEndsLa > 2 * arabicStartsAl + 10) flags.put("REVERSED_ORDER")
            if (replacementRatio > 0.01) flags.put("GARBLED")
            a.put("flags", flags)
            o.put("arabic", a)
        }
        return o
    }
}
