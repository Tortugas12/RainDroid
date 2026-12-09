package com.raindroid.app.assistant

import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.pow

@Immutable
sealed interface CommandResultItem {
    val id: String
    val title: String
    val subtitle: String
    val score: Int

    data class MathResult(
        override val id: String = "math_eval",
        val expression: String,
        val formattedAnswer: String,
        override val title: String = formattedAnswer,
        override val subtitle: String = "Copy result for $expression",
        override val score: Int = 1000,
    ) : CommandResultItem

    data class QuickCaptureNote(
        override val id: String = "quick_note",
        val noteTitle: String,
        val checklistItems: List<String>,
        override val title: String = "Pin note: $noteTitle",
        override val subtitle: String = if (checklistItems.isEmpty()) "Save to RainDroid Pinned Notes" else "Create checklist (${checklistItems.size} items)",
        override val score: Int = 950,
    ) : CommandResultItem

    data class LaunchApp(
        override val id: String,
        val packageName: String,
        override val title: String,
        override val subtitle: String = "Open app",
        override val score: Int,
    ) : CommandResultItem

    data class OpenFolder(
        override val id: String,
        val folderId: String,
        override val title: String,
        override val subtitle: String = "Open Smart Folder",
        override val score: Int,
    ) : CommandResultItem

    data class OpenNote(
        override val id: String,
        val noteId: String,
        override val title: String,
        override val subtitle: String,
        override val score: Int,
    ) : CommandResultItem

    data class OpenShortcut(
        override val id: String,
        val uriOrIntent: String,
        override val title: String,
        override val subtitle: String,
        override val score: Int,
    ) : CommandResultItem

    data class SwitchDeckProfile(
        override val id: String,
        val profileId: String,
        override val title: String,
        override val subtitle: String,
        override val score: Int,
    ) : CommandResultItem
}

@Immutable
data class PaletteIndexData(
    val apps: List<Pair<String, String>> = emptyList(), // packageName -> label
    val folders: List<Pair<String, String>> = emptyList(), // folderId -> name
    val notes: List<Triple<String, String, String>> = emptyList(), // noteId, title, preview
    val shortcuts: List<Triple<String, String, String>> = emptyList(), // id, label, uri
    val deckProfiles: List<Triple<String, String, String>> = emptyList(), // profileId, name, description
)

/**
 * Pure Spotlight-style engine supporting fuzzy search, inline math & unit conversions,
 * Smart Deck profile switching, and `note:` / `todo:` quick-capture parsing.
 */
object CommandPaletteEngine {

    fun query(rawInput: String, index: PaletteIndexData, limit: Int = 16): List<CommandResultItem> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            val defaults = mutableListOf<CommandResultItem>()
            index.deckProfiles.take(2).forEachIndexed { idx, (id, name, desc) ->
                defaults += CommandResultItem.SwitchDeckProfile(
                    id = "deck_$id",
                    profileId = id,
                    title = "Switch Deck: $name",
                    subtitle = desc.ifBlank { "Smart Deck Profile" },
                    score = 450 - idx,
                )
            }
            index.folders.take(4).forEachIndexed { idx, (id, name) ->
                defaults += CommandResultItem.OpenFolder("folder_$id", id, name, "Smart Folder", 400 - idx)
            }
            index.apps.take(6).forEachIndexed { idx, (pkg, label) ->
                defaults += CommandResultItem.LaunchApp("app_$pkg", pkg, label, "App", 300 - idx)
            }
            return defaults.take(limit)
        }

        val results = mutableListOf<CommandResultItem>()

        // 1. Quick-capture note / checklist (`note: buy milk` or `todo: milk, eggs`)
        parseQuickCapture(trimmed)?.let { results += it }

        // 2. Unit conversion or inline math (`=24*7`, `128*4`, `72f to c`, `10km to mi`)
        evaluateMathOrUnit(trimmed)?.let { results += it }

        // 3. Fuzzy search Smart Decks, Smart Folders, Shortcuts, Notes, and Apps
        index.deckProfiles.forEach { (id, name, desc) ->
            val score = maxOf(
                fuzzyScore(trimmed, name),
                fuzzyScore(trimmed, "deck $name"),
                fuzzyScore(trimmed, "switch deck $name"),
                fuzzyScore(trimmed, desc) / 2,
            )
            if (score > 0) {
                results += CommandResultItem.SwitchDeckProfile(
                    id = "deck_$id",
                    profileId = id,
                    title = "Switch Deck: $name",
                    subtitle = desc.ifBlank { "Smart Deck Profile" },
                    score = score + 50,
                )
            }
        }
        index.folders.forEach { (id, name) ->
            val score = fuzzyScore(trimmed, name)
            if (score > 0) {
                results += CommandResultItem.OpenFolder("folder_$id", id, name, "Smart Folder", score + 40)
            }
        }
        index.shortcuts.forEach { (id, label, uri) ->
            val score = maxOf(fuzzyScore(trimmed, label), fuzzyScore(trimmed, uri) / 2)
            if (score > 0) {
                results += CommandResultItem.OpenShortcut("shortcut_$id", uri, label, uri, score + 30)
            }
        }
        index.notes.forEach { (id, title, preview) ->
            val score = maxOf(fuzzyScore(trimmed, title), fuzzyScore(trimmed, preview) / 2)
            if (score > 0) {
                results += CommandResultItem.OpenNote(
                    id = "note_$id",
                    noteId = id,
                    title = title,
                    subtitle = preview.ifBlank { "Pinned Note" },
                    score = score + 20,
                )
            }
        }
        index.apps.forEach { (pkg, label) ->
            val score = maxOf(fuzzyScore(trimmed, label), fuzzyScore(trimmed, pkg) / 2)
            if (score > 0) {
                results += CommandResultItem.LaunchApp("app_$pkg", pkg, label, "App", score)
            }
        }

        return results.sortedByDescending { it.score }.take(limit)
    }

    fun parseQuickCapture(input: String): CommandResultItem.QuickCaptureNote? {
        val lower = input.lowercase()
        val isTodo = lower.startsWith("todo:") || lower.startsWith("check:")
        val isNote = lower.startsWith("note:")
        if (!isTodo && !isNote) return null
        val content = input.substringAfter(":").trim()
        if (content.isBlank()) return null

        return if (isTodo) {
            val items = content.split(",", ";", "\n").map { it.trim() }.filter { it.isNotEmpty() }
            val title = if (items.size == 1) items.first() else "Quick Checklist"
            CommandResultItem.QuickCaptureNote(noteTitle = title, checklistItems = items)
        } else {
            CommandResultItem.QuickCaptureNote(noteTitle = content, checklistItems = emptyList())
        }
    }

    fun evaluateMathOrUnit(input: String): CommandResultItem.MathResult? {
        val clean = input.trim().removePrefix("=").trim()
        if (clean.isEmpty()) return null

        evaluateUnitConversion(clean)?.let { return it }

        val looksLikeMath = input.startsWith("=") ||
            (clean.any { it.isDigit() } && clean.any { it in "+-*/^()" })
        if (!looksLikeMath) return null

        val value = parseArithmeticExpression(clean) ?: return null
        if (!value.isFinite()) return null
        return CommandResultItem.MathResult(
            expression = clean,
            formattedAnswer = formatNumber(value),
        )
    }

    private fun evaluateUnitConversion(expr: String): CommandResultItem.MathResult? {
        val regex = Regex("""^(-?\d+(?:\.\d+)?)\s*([a-zA-Z]+)\s+(?:to|in)\s+([a-zA-Z]+)$""", RegexOption.IGNORE_CASE)
        val match = regex.matchEntire(expr) ?: return null
        val amount = match.groupValues[1].toDoubleOrNull() ?: return null
        val from = match.groupValues[2].lowercase()
        val to = match.groupValues[3].lowercase()

        val converted: Pair<Double, String>? = when (from to to) {
            "f" to "c", "fahrenheit" to "celsius" -> ((amount - 32.0) * 5.0 / 9.0) to "°C"
            "c" to "f", "celsius" to "fahrenheit" -> (amount * 9.0 / 5.0 + 32.0) to "°F"
            "km" to "mi", "kilometers" to "miles" -> (amount * 0.621371) to "mi"
            "mi" to "km", "miles" to "kilometers" -> (amount * 1.60934) to "km"
            "kg" to "lb", "kg" to "lbs" -> (amount * 2.20462) to "lb"
            "lb" to "kg", "lbs" to "kg" -> (amount * 0.453592) to "kg"
            "cm" to "in", "cm" to "inches" -> (amount / 2.54) to "in"
            "in" to "cm", "inches" to "cm" -> (amount * 2.54) to "cm"
            "m" to "ft", "meters" to "feet" -> (amount * 3.28084) to "ft"
            "ft" to "m", "feet" to "meters" -> (amount * 0.3048) to "m"
            "gb" to "mb" -> (amount * 1024.0) to "MB"
            "mb" to "gb" -> (amount / 1024.0) to "GB"
            else -> null
        }

        val (result, unitSuffix) = converted ?: return null
        return CommandResultItem.MathResult(
            expression = expr,
            formattedAnswer = "${formatNumber(result)} $unitSuffix",
        )
    }

    private fun formatNumber(value: Double): String {
        val rounded = kotlin.math.round(value)
        return if (abs(value - rounded) < 1e-9 && abs(value) < 1e12) {
            rounded.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
        }
    }

    private fun parseArithmeticExpression(expression: String): Double? {
        val parser = ExprParser(expression)
        val value = parser.parseExpression() ?: return null
        parser.skipWhitespace()
        return if (parser.isAtEnd()) value else null
    }

    private class ExprParser(private val s: String) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= s.length

        fun skipWhitespace() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        fun parseExpression(): Double? {
            var left = parseTerm() ?: return null
            while (true) {
                skipWhitespace()
                if (pos >= s.length) break
                val op = s[pos]
                if (op != '+' && op != '-') break
                pos++
                val right = parseTerm() ?: return null
                left = if (op == '+') left + right else left - right
            }
            return left
        }

        private fun parseTerm(): Double? {
            var left = parsePower() ?: return null
            while (true) {
                skipWhitespace()
                if (pos >= s.length) break
                val op = s[pos]
                if (op != '*' && op != '/') break
                pos++
                val right = parsePower() ?: return null
                if (op == '/' && right == 0.0) return null
                left = if (op == '*') left * right else left / right
            }
            return left
        }

        private fun parsePower(): Double? {
            val base = parseUnary() ?: return null
            skipWhitespace()
            if (pos < s.length && s[pos] == '^') {
                pos++
                val exp = parsePower() ?: return null
                return base.pow(exp)
            }
            return base
        }

        private fun parseUnary(): Double? {
            skipWhitespace()
            if (pos >= s.length) return null
            return when (s[pos]) {
                '+' -> {
                    pos++
                    parseUnary()
                }
                '-' -> {
                    pos++
                    parseUnary()?.let { -it }
                }
                else -> parsePrimary()
            }
        }

        private fun parsePrimary(): Double? {
            skipWhitespace()
            if (pos >= s.length) return null
            if (s[pos] == '(') {
                pos++
                val inner = parseExpression() ?: return null
                skipWhitespace()
                if (pos >= s.length || s[pos] != ')') return null
                pos++
                return inner
            }
            val start = pos
            var seenDot = false
            while (pos < s.length) {
                val c = s[pos]
                if (c.isDigit()) {
                    pos++
                } else if (c == '.' && !seenDot) {
                    seenDot = true
                    pos++
                } else {
                    break
                }
            }
            if (pos == start) return null
            return s.substring(start, pos).toDoubleOrNull()
        }
    }

    fun fuzzyScore(query: String, candidate: String): Int {
        val q = query.trim().lowercase()
        val c = candidate.trim().lowercase()
        if (q.isEmpty() || c.isEmpty()) return 0
        if (c == q) return 500
        if (c.startsWith(q)) return 400 - (c.length - q.length).coerceAtMost(100)
        val idx = c.indexOf(q)
        if (idx >= 0) return 300 - idx.coerceAtMost(100)

        var qi = 0
        var consecutive = 0
        var bonus = 0
        for (ci in c.indices) {
            if (qi < q.length && c[ci] == q[qi]) {
                qi++
                consecutive++
                bonus += consecutive * 6
            } else {
                consecutive = 0
            }
        }
        return if (qi == q.length) 100 + bonus else 0
    }
}
