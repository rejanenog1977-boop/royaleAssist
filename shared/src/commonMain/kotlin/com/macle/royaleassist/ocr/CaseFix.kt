package com.macle.royaleassist.ocr

/**
 * Recognizers often return the wrong case for letters whose capital is just a bigger copy of the
 * lowercase one (c o s u v w x z, and k m n p): "GentlemaN" comes back as "Gentleman". The game draws
 * every capital as tall as the ascenders and every lowercase letter at x-height, so the letter tops
 * give the case away. Only used when the glyph count matches the letter count exactly.
 */
object CaseFix {
    private const val AMBIGUOUS = "cCkKmMnNoOpPsSuUvVwWxXzZ"

    /** @param glyphs one box per letter/digit of [text] (spaces excluded), left to right. */
    fun fix(text: String, glyphs: List<Box>): String {
        if (!text.all { it in 'a'..'z' || it in 'A'..'Z' || it.isDigit() || it == ' ' }) return text
        val chars = text.filter { it != ' ' }
        if (chars.length < 2 || chars.length != glyphs.size) return text
        val tallTop = glyphs.minOf { it.top }
        val shortTop = glyphs.maxOf { it.top }
        val gap = shortTop - tallTop
        // All letters the same height (all lowercase x-height, or all capitals): nothing to learn.
        if (gap < 3 || gap < glyphs.maxOf { it.height } * 0.12) return text
        val mid = tallTop + gap / 2.0
        val out = StringBuilder()
        var gi = 0
        for (c in text) {
            if (c == ' ') { out.append(c); continue }
            val tall = glyphs[gi++].top < mid
            out.append(if (c in AMBIGUOUS) (if (tall) c.uppercaseChar() else c.lowercaseChar()) else c)
        }
        return out.toString()
    }
}
