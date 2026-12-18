package shree.office.core

import java.util.Locale

object NativeEngine {
    fun analyzeText(text: String): IntArray {
        var chars = 0
        var words = 0
        var lines = 1
        var inWord = false

        var i = 0
        while (i < text.length) {
            val codePoint = text.codePointAt(i)
            chars++
            if (codePoint == '\n'.code) {
                lines++
            }
            if (Character.isWhitespace(codePoint)) {
                inWord = false
            } else if (!inWord) {
                inWord = true
                words++
            }
            i += Character.charCount(codePoint)
        }
        return intArrayOf(words, chars, lines)
    }

    fun transformCase(text: String, mode: Int): String = when (mode) {
        1 -> text.uppercase(Locale.getDefault())
        2 -> text.lowercase(Locale.getDefault())
        3 -> buildString(text.length) {
            var capNext = true
            for (ch in text) {
                when {
                    ch.isWhitespace() -> {
                        append(ch)
                        capNext = true
                    }
                    capNext -> {
                        append(ch.uppercaseChar())
                        capNext = false
                    }
                    else -> {
                        append(ch.lowercaseChar())
                    }
                }
            }
        }
        else -> text
    }

    fun fastReplaceAll(text: String, find: String, replace: String): String =
        if (find.isEmpty()) text else text.replace(find, replace)
}
