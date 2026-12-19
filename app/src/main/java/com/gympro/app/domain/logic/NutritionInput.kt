package com.gympro.app.domain.logic

/** Parsing of numbers typed by the user, tolerant of Urdu / Arabic-Indic digits and comma decimals. */
object NutritionInput {
    private fun normalizeDigits(text: String): String {
        val sb = StringBuilder(text.length)
        for (c in text) {
            sb.append(
                when (c) {
                    in '\u0660'..'\u0669' -> '0' + (c - '\u0660') // Arabic-Indic
                    in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0') // Extended Arabic-Indic (Urdu keyboards)
                    '\u066B', '\u060C', ',' -> '.' // Arabic decimal separator / comma -> dot
                    else -> c
                }
            )
        }
        return sb.toString().trim()
    }

    /** A finite number >= 0, or null when empty / not a number. Accepts "1,5", "1.5", "۱.۵". */
    fun parseNonNegative(text: String): Float? {
        val t = normalizeDigits(text)
        if (t.isEmpty()) return null
        val v = t.toFloatOrNull() ?: return null
        return if (v.isNaN() || v.isInfinite() || v < 0f) null else v
    }

    /** A whole number >= 0, or null. */
    fun parseInt(text: String): Int? {
        val t = normalizeDigits(text)
        if (t.isEmpty()) return null
        return t.toIntOrNull()?.takeIf { it >= 0 }
    }
}
