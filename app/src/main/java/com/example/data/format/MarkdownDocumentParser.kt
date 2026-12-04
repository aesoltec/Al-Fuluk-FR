package com.example.data.format

sealed interface FormattedBlock {
    data class Heading(val level: Int, val text: String) : FormattedBlock
    data class Quote(val lines: List<String>) : FormattedBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : FormattedBlock
    data class Diagram(val lines: List<String>) : FormattedBlock
    data class ListItem(val marker: String, val text: String) : FormattedBlock
    data object Divider : FormattedBlock
    data class Paragraph(val text: String) : FormattedBlock
}

data class InlineSegment(
    val text: String,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isCode: Boolean = false
)

object MarkdownDocumentParser {

    fun parse(markdown: String): List<FormattedBlock> {
        val lines = markdown.replace("\r\n", "\n").lines()
        val blocks = mutableListOf<FormattedBlock>()
        var i = 0

        while (i < lines.size) {
            val raw = lines[i]
            val trimmed = raw.trim()

            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // Fenced code / geomantic diagram block
            if (trimmed.startsWith("```")) {
                i++
                val diagramLines = mutableListOf<String>()
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    diagramLines.add(lines[i])
                    i++
                }
                if (i < lines.size && lines[i].trim().startsWith("```")) {
                    i++
                }
                if (diagramLines.isNotEmpty()) {
                    blocks.add(FormattedBlock.Diagram(diagramLines))
                }
                continue
            }

            // Horizontal divider
            if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
                blocks.add(FormattedBlock.Divider)
                i++
                continue
            }

            // Headings
            if (trimmed.startsWith("#")) {
                val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 3)
                val text = trimmed.dropWhile { it == '#' }.trim()
                if (text.isNotEmpty()) {
                    blocks.add(FormattedBlock.Heading(level, text))
                }
                i++
                continue
            }

            // Blockquote / poetic couplets
            if (trimmed.startsWith(">")) {
                val quoteLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    quoteLines.add(lines[i].trim().removePrefix(">").trim())
                    i++
                }
                if (quoteLines.any { it.isNotBlank() }) {
                    blocks.add(FormattedBlock.Quote(quoteLines))
                }
                continue
            }

            // Markdown Table
            if (trimmed.startsWith("|") && trimmed.contains("|")) {
                val tableLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith("|")) {
                    tableLines.add(lines[i].trim())
                    i++
                }
                val parsedTable = parseTable(tableLines)
                if (parsedTable != null) {
                    blocks.add(parsedTable)
                } else {
                    tableLines.forEach { blocks.add(FormattedBlock.Paragraph(it)) }
                }
                continue
            }

            // Bullet or numbered list items
            val bulletMatch = Regex("^[-*•]\\s+(.+)$").matchEntire(trimmed)
            if (bulletMatch != null) {
                blocks.add(FormattedBlock.ListItem("•", bulletMatch.groupValues[1].trim()))
                i++
                continue
            }

            val orderedMatch = Regex("^(\\d+[.)])\\s+(.+)$").matchEntire(trimmed)
            if (orderedMatch != null) {
                blocks.add(
                    FormattedBlock.ListItem(
                        orderedMatch.groupValues[1],
                        orderedMatch.groupValues[2].trim()
                    )
                )
                i++
                continue
            }

            // Paragraph (collect consecutive plain lines)
            val paraLines = mutableListOf<String>()
            while (i < lines.size) {
                val candidate = lines[i].trim()
                if (candidate.isEmpty() ||
                    candidate.startsWith("#") ||
                    candidate.startsWith(">") ||
                    candidate.startsWith("```") ||
                    candidate.startsWith("|") ||
                    candidate == "---" ||
                    candidate == "***" ||
                    candidate == "___" ||
                    Regex("^[-*•]\\s+.+$").matches(candidate) ||
                    Regex("^\\d+[.)]\\s+.+$").matches(candidate)
                ) {
                    break
                }
                paraLines.add(candidate)
                i++
            }
            if (paraLines.isNotEmpty()) {
                blocks.add(FormattedBlock.Paragraph(paraLines.joinToString(" ")))
            }
        }

        return blocks
    }

    private fun parseTable(lines: List<String>): FormattedBlock.Table? {
        if (lines.size < 2) return null
        fun splitCells(row: String): List<String> =
            row.trim().trim('|').split('|').map { it.trim() }

        val headers = splitCells(lines.first())
        if (headers.isEmpty()) return null

        val separatorLine = lines.getOrNull(1).orEmpty()
        val isSeparator = separatorLine.contains("---")
        val dataStartIndex = if (isSeparator) 2 else 1
        val rows = lines.drop(dataStartIndex)
            .filter { line -> !Regex("^[|\\s:-]+$").matches(line) }
            .map { line ->
                val cells = splitCells(line)
                if (cells.size < headers.size) {
                    cells + List(headers.size - cells.size) { "" }
                } else {
                    cells.take(headers.size)
                }
            }

        return FormattedBlock.Table(headers = headers, rows = rows)
    }

    fun parseInlineSegments(input: String): List<InlineSegment> {
        val segments = mutableListOf<InlineSegment>()
        val tokenRegex = Regex("(\\*\\*\\*[^*]+\\*\\*\\*|\\*\\*[^*]+\\*\\*|\\*[^*]+\\*|`[^`]+`)")
        var cursor = 0
        for (match in tokenRegex.findAll(input)) {
            if (match.range.first > cursor) {
                segments.add(InlineSegment(input.substring(cursor, match.range.first)))
            }
            val token = match.value
            when {
                token.startsWith("***") && token.endsWith("***") && token.length > 6 -> {
                    segments.add(
                        InlineSegment(
                            token.substring(3, token.length - 3),
                            isBold = true,
                            isItalic = true
                        )
                    )
                }
                token.startsWith("**") && token.endsWith("**") && token.length > 4 -> {
                    segments.add(
                        InlineSegment(token.substring(2, token.length - 2), isBold = true)
                    )
                }
                token.startsWith("*") && token.endsWith("*") && token.length > 2 -> {
                    segments.add(
                        InlineSegment(token.substring(1, token.length - 1), isItalic = true)
                    )
                }
                token.startsWith("`") && token.endsWith("`") && token.length > 2 -> {
                    segments.add(
                        InlineSegment(token.substring(1, token.length - 1), isCode = true)
                    )
                }
                else -> segments.add(InlineSegment(token))
            }
            cursor = match.range.last + 1
        }
        if (cursor < input.length) {
            segments.add(InlineSegment(input.substring(cursor)))
        }
        return segments
    }
}
