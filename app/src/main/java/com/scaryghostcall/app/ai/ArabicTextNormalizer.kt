package com.scaryghostcall.app.ai

object ArabicTextNormalizer {
    private val diacriticsRegex = Regex("[\\u064B-\\u065F\\u0670\\u0640]")
    private val punctuationRegex = Regex("[؟?!.,،؛:\"'()\\[\\]{}…]")
    private val multiSpaceRegex = Regex("\\s+")
    private val repeatedCharRegex = Regex("(.)\\1{2,}")

    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input.lowercase()) {
            when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ى' -> sb.append('ي')
                'ة' -> sb.append('ه')
                'ؤ' -> sb.append('و')
                'ئ' -> sb.append('ي')
                'گ' -> sb.append('ج')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
            .replace(diacriticsRegex, "")
            .replace(punctuationRegex, " ")
            .replace(repeatedCharRegex, "$1$1")
            .replace(multiSpaceRegex, " ")
            .trim()
    }

    fun containsAny(normalizedText: String, vararg keywords: String): Boolean {
        return keywords.any { kw ->
            val normKw = normalize(kw)
            normalizedText == normKw ||
                normalizedText.contains(" $normKw ") ||
                normalizedText.startsWith("$normKw ") ||
                normalizedText.endsWith(" $normKw") ||
                (normKw.length >= 4 && normalizedText.contains(normKw))
        }
    }
}
