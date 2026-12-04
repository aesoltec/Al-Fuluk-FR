package com.example.data.local

import android.content.res.AssetManager
import java.io.InputStream

data class VerifiedTreatisePage(
    val pageNumber: Int,
    val title: String,
    val summary: String,
    val markdown: String
)

object VerifiedTreatiseLoader {

    val PART_ASSET_FILES: List<String> = listOf(
        "al_fuluk_fr_part1.json",
        "al_fuluk_fr_part2.json",
        "al_fuluk_fr_part3.json",
        "al_fuluk_fr_part4.json"
    )

    fun loadBundledPages(assetManager: AssetManager): List<VerifiedTreatisePage> {
        val result = ArrayList<VerifiedTreatisePage>(407)
        for (fileName in PART_ASSET_FILES) {
            assetManager.open(fileName).use { stream ->
                result.addAll(parseFromStream(stream))
            }
        }
        return result.sortedBy { it.pageNumber }
    }

    fun parseFromStream(inputStream: InputStream): List<VerifiedTreatisePage> {
        val text = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return parseJsonArray(text)
    }

    fun parseJsonArray(json: String): List<VerifiedTreatisePage> {
        val parser = MinimalJsonArrayParser(json)
        return parser.parsePages()
    }

    private class MinimalJsonArrayParser(private val src: String) {
        private var pos = 0
        private val len = src.length

        fun parsePages(): List<VerifiedTreatisePage> {
            val pages = mutableListOf<VerifiedTreatisePage>()
            skipWhitespace()
            expect('[')
            skipWhitespace()
            if (peek() == ']') {
                pos++
                return pages
            }
            while (pos < len) {
                skipWhitespace()
                pages.add(parsePageObject())
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return pages
                    }
                    else -> error("Unexpected character '${peek()}' at position $pos while reading array")
                }
            }
            error("Unterminated JSON array")
        }

        private fun parsePageObject(): VerifiedTreatisePage {
            skipWhitespace()
            expect('{')
            skipWhitespace()

            var pageNumber: Int? = null
            var title: String? = null
            var summary: String? = null
            var markdown: String? = null

            if (peek() == '}') {
                pos++
                error("Empty JSON object in verified treatise")
            }

            while (pos < len) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(':')
                skipWhitespace()
                when (key) {
                    "p" -> pageNumber = parseInt()
                    "t" -> title = parseString()
                    "s" -> summary = parseString()
                    "md" -> markdown = parseString()
                    else -> skipValue()
                }
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return VerifiedTreatisePage(
                            pageNumber = pageNumber ?: error("Missing page number 'p'"),
                            title = title ?: error("Missing title 't' for page $pageNumber"),
                            summary = summary ?: "",
                            markdown = markdown ?: error("Missing markdown 'md' for page $pageNumber")
                        )
                    }
                    else -> error("Unexpected character '${peek()}' at position $pos inside object")
                }
            }
            error("Unterminated JSON object")
        }

        private fun parseInt(): Int {
            skipWhitespace()
            val start = pos
            if (pos < len && src[pos] == '-') pos++
            while (pos < len && src[pos] in '0'..'9') {
                pos++
            }
            if (pos == start) error("Expected integer at position $pos")
            return src.substring(start, pos).toInt()
        }

        private fun parseString(): String {
            skipWhitespace()
            expect('"')
            val sb = StringBuilder()
            while (pos < len) {
                val c = src[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= len) error("Unterminated escape sequence")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > len) error("Invalid unicode escape at $pos")
                                val hex = src.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> error("Unknown escape '\\$esc' at position $pos")
                        }
                    }
                    else -> sb.append(c)
                }
            }
            error("Unterminated JSON string starting before $pos")
        }

        private fun skipValue() {
            skipWhitespace()
            when (peek()) {
                '"' -> parseString()
                '{' -> {
                    pos++
                    skipWhitespace()
                    if (peek() != '}') {
                        while (true) {
                            parseString()
                            skipWhitespace()
                            expect(':')
                            skipValue()
                            skipWhitespace()
                            if (peek() == ',') {
                                pos++
                            } else {
                                break
                            }
                        }
                    }
                    expect('}')
                }
                '[' -> {
                    pos++
                    skipWhitespace()
                    if (peek() != ']') {
                        while (true) {
                            skipValue()
                            skipWhitespace()
                            if (peek() == ',') {
                                pos++
                            } else {
                                break
                            }
                        }
                    }
                    expect(']')
                }
                else -> {
                    while (pos < len && src[pos] !in charArrayOf(',', '}', ']', ' ', '\t', '\r', '\n')) {
                        pos++
                    }
                }
            }
        }

        private fun skipWhitespace() {
            while (pos < len && src[pos] in charArrayOf(' ', '\t', '\r', '\n')) {
                pos++
            }
        }

        private fun peek(): Char = if (pos < len) src[pos] else '\u0000'

        private fun expect(expected: Char) {
            if (pos >= len || src[pos] != expected) {
                error("Expected '$expected' at position $pos, found '${peek()}'")
            }
            pos++
        }
    }
}
