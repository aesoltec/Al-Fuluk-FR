package com.example.data.format

/**
 * Represents the 4 vertical levels (Feu, Air, Eau, Terre — from top to bottom)
 * of a geomantic figure drawn upright ("debout").
 * `true` = 1 point (impair / ouvert)
 * `false` = 2 points côte à côte (pair / fermé)
 */
data class GeomanticFigureShape(
    val levelsOpen: List<Boolean>
) {
    init {
        require(levelsOpen.size == 4) { "A geomantic figure must have exactly 4 vertical levels." }
    }

    val totalDots: Int
        get() = levelsOpen.sumOf { if (it) 1 else 2 }

    val codeToken: String
        get() = levelsOpen.joinToString(prefix = "[", separator = "-", postfix = "]") {
            if (it) "1" else "2"
        }
}

enum class GeomanticElement(val frenchLabel: String, val index: Int) {
    FEU("Feu", 0),
    AIR("Air", 1),
    EAU("Eau", 2),
    TERRE("Terre", 3)
}

data class CanonicalGeomanticFigure(
    val canonicalRank: Int,
    val westAfricanName: String,
    val arabicTranslit: String,
    val arabicScript: String,
    val shape: GeomanticFigureShape,
    val primaryElement: GeomanticElement
)

data class TakhtHouse(
    val houseNumber: Int,
    val figureName: String,
    val shape: GeomanticFigureShape,
    val canonicalFigure: CanonicalGeomanticFigure? = null
)

data class LabeledGeomanticFigure(
    val rankNumber: Int?,
    val label: String,
    val shape: GeomanticFigureShape,
    val canonicalFigure: CanonicalGeomanticFigure? = null
)

data class SingleFigureRankLine(
    val element: GeomanticElement,
    val isOpen: Boolean,
    val annotation: String
)

sealed interface ParsedGeomanticDiagram {
    data class Takht(
        val houses: List<TakhtHouse>
    ) : ParsedGeomanticDiagram

    data class FigureGrid(
        val figures: List<LabeledGeomanticFigure>
    ) : ParsedGeomanticDiagram

    data class SingleFigure(
        val shape: GeomanticFigureShape,
        val canonicalFigure: CanonicalGeomanticFigure?,
        val headerLabel: String?,
        val rankLines: List<SingleFigureRankLine>
    ) : ParsedGeomanticDiagram

    data class Raw(
        val lines: List<String>
    ) : ParsedGeomanticDiagram
}

enum class TakhtTaskinType(val labelFr: String) {
    HURUF("Taskīn al-Ḥurūf"),
    BAZDAH("Taskīn Bazdaḥ"),
    ABJAD("Taskīn Abjad"),
    ABDAH("Taskīn Abdaḥ"),
    TABIA("Taskīn al-Ṭabī‘a"),
    BURUJ("Maisons zodiacales")
}

object GeomanticGlyphs {
    private val cellPattern = Regex("^\\[([12])-([12])-([12])-([12])]$")
    private val inlineTokenRegex = Regex("\\[([12])-([12])-([12])-([12])]")
    private val houseEntryRegex = Regex("\\bM(1[0-6]|[1-9])\\s+([^\\[\\n]+?)\\s*\\[([12]-[12]-[12]-[12])]")
    private val indexedFigureRegex = Regex("(?:^|\\s)(\\d{1,2})\\.\\s*([^\\[\\n]+?)\\s*\\[([12]-[12]-[12]-[12])]")
    private val legacyHouseHeaderRegex = Regex("M(1[0-6]|[1-9])\\s+(.+)")
    private val legacyNumberedHeaderRegex = Regex("(\\d{1,2})\\.\\s*(.+)")

    /**
     * Canonical 16 geomantic figures ordered 1..16 (Feu -> Air -> Eau -> Terre per p.62 & Aristotle pp.319-354):
     * - Feu (4): Djanfa Almami (Bélier), Adama (Sagittaire), Nouhoun (Lion), Ousmana (Lion)
     * - Air (4): Tontigui Garya (Balance), Badra Ali (Gémeaux), Inzan (Gémeaux), Solomana (Verseau)
     * - Eau (4): Bayada (Cancer), Taliki (Cancer), Malidjou (Poissons), Lomara (Scorpion)
     * - Terre (4): Kalalaw (Taureau), Moussa (Vierge), Mangouchi (Capricorne), Lawsana (Queue du Dragon / Saturne)
     */
    val canonicalFigures: List<CanonicalGeomanticFigure> = listOf(
        CanonicalGeomanticFigure(1, "Taliki", "Al-Ṭarīq", "الطريق", shapeOf(1, 1, 1, 1), GeomanticElement.EAU),
        CanonicalGeomanticFigure(2, "Moussa", "Al-Jamā‘a", "الجماعة", shapeOf(2, 2, 2, 2), GeomanticElement.TERRE),
        CanonicalGeomanticFigure(3, "Adama", "Al-Aḥyān", "الأحيان", shapeOf(1, 2, 2, 2), GeomanticElement.FEU),
        CanonicalGeomanticFigure(4, "Mangouchi", "Al-Ankīs", "الأنكيس", shapeOf(2, 2, 2, 1), GeomanticElement.TERRE),
        CanonicalGeomanticFigure(5, "Lomara", "Al-Ḥumra", "الحمرة", shapeOf(2, 1, 2, 2), GeomanticElement.EAU),
        CanonicalGeomanticFigure(6, "Bayada", "Al-Bayāḍ", "البياض", shapeOf(2, 2, 1, 2), GeomanticElement.EAU),
        CanonicalGeomanticFigure(7, "Djanfa Almami", "Al-Jūdala", "الجودلة", shapeOf(1, 1, 2, 1), GeomanticElement.FEU),
        CanonicalGeomanticFigure(8, "Lawsana", "Al-‘Utba al-Khārija", "العتبة الخارجة", shapeOf(1, 1, 1, 2), GeomanticElement.TERRE),
        CanonicalGeomanticFigure(9, "Malidjou", "Al-‘Utba al-Dākhila", "العتبة الداخلة", shapeOf(2, 1, 1, 1), GeomanticElement.EAU),
        CanonicalGeomanticFigure(10, "Tontigui Garya", "Naqī al-Khadd", "نقي الخد", shapeOf(1, 2, 1, 1), GeomanticElement.AIR),
        CanonicalGeomanticFigure(11, "Solomana", "Al-‘Uqla", "العقلة", shapeOf(2, 1, 1, 2), GeomanticElement.AIR),
        CanonicalGeomanticFigure(12, "Badra Ali", "Al-Ijtimā‘", "الاجتماع", shapeOf(1, 2, 2, 1), GeomanticElement.AIR),
        CanonicalGeomanticFigure(13, "Nouhoun", "Al-Naṣra al-Khārija", "النصرة الخارجة", shapeOf(1, 1, 2, 2), GeomanticElement.FEU),
        CanonicalGeomanticFigure(14, "Kalalaw", "Al-Naṣra al-Dākhila", "النصرة الداخلة", shapeOf(2, 2, 1, 1), GeomanticElement.TERRE),
        CanonicalGeomanticFigure(15, "Inzan", "Al-Qabḍ al-Khārij", "القبض الخارج", shapeOf(1, 2, 1, 2), GeomanticElement.AIR),
        CanonicalGeomanticFigure(16, "Ousmana", "Al-Qabḍ al-Dākhil", "القبض الداخل", shapeOf(2, 1, 2, 1), GeomanticElement.FEU)
    )

    private val figuresByName: Map<String, CanonicalGeomanticFigure> =
        canonicalFigures.associateBy { it.westAfricanName }

    // 16 resting figures for Houses 1..16 under each Taskin of Al-Fuluk al-Mashhun
    private val taskinOrders: Map<TakhtTaskinType, List<String>> = mapOf(
        TakhtTaskinType.HURUF to listOf(
            "Djanfa Almami", "Adama", "Malidjou", "Bayada",
            "Tontigui Garya", "Lawsana", "Lomara", "Mangouchi",
            "Nouhoun", "Solomana", "Badra Ali", "Kalalaw",
            "Taliki", "Inzan", "Moussa", "Ousmana"
        ),
        TakhtTaskinType.BAZDAH to listOf(
            "Djanfa Almami", "Adama", "Malidjou", "Bayada",
            "Taliki", "Inzan", "Lomara", "Mangouchi",
            "Nouhoun", "Solomana", "Badra Ali", "Kalalaw",
            "Lawsana", "Tontigui Garya", "Moussa", "Ousmana"
        ),
        TakhtTaskinType.ABJAD to listOf(
            "Adama", "Lomara", "Bayada", "Mangouchi",
            "Badra Ali", "Djanfa Almami", "Malidjou", "Taliki",
            "Nouhoun", "Inzan", "Solomana", "Ousmana",
            "Kalalaw", "Tontigui Garya", "Lawsana", "Moussa"
        ),
        TakhtTaskinType.ABDAH to listOf(
            "Adama", "Lomara", "Nouhoun", "Bayada",
            "Inzan", "Badra Ali", "Lawsana", "Mangouchi",
            "Solomana", "Ousmana", "Djanfa Almami", "Kalalaw",
            "Tontigui Garya", "Malidjou", "Taliki", "Moussa"
        ),
        TakhtTaskinType.TABIA to listOf(
            "Adama", "Bayada", "Malidjou", "Inzan",
            "Lawsana", "Djanfa Almami", "Nouhoun", "Kalalaw",
            "Solomana", "Badra Ali", "Ousmana", "Mangouchi",
            "Lomara", "Taliki", "Tontigui Garya", "Moussa"
        )
    )

    private val figuresByLevels: Map<List<Boolean>, CanonicalGeomanticFigure> =
        canonicalFigures.associateBy { it.shape.levelsOpen }

    private fun shapeOf(f: Int, a: Int, e: Int, t: Int): GeomanticFigureShape =
        GeomanticFigureShape(listOf(f == 1, a == 1, e == 1, t == 1))

    fun findCanonicalFigure(shape: GeomanticFigureShape): CanonicalGeomanticFigure? =
        figuresByLevels[shape.levelsOpen]

    fun restingFigureForHouse(
        houseNumber: Int,
        taskin: TakhtTaskinType = TakhtTaskinType.HURUF
    ): CanonicalGeomanticFigure? {
        if (houseNumber !in 1..16) return null
        val list = taskinOrders[taskin] ?: return null
        return figuresByName[list[houseNumber - 1]]
    }

    fun restingElementForHouse(
        houseNumber: Int,
        taskin: TakhtTaskinType = TakhtTaskinType.HURUF
    ): GeomanticElement {
        if (taskin == TakhtTaskinType.BURUJ) {
            return when ((houseNumber - 1) % 4) {
                0 -> GeomanticElement.FEU
                1 -> GeomanticElement.TERRE
                2 -> GeomanticElement.AIR
                else -> GeomanticElement.EAU
            }
        }
        return restingFigureForHouse(houseNumber, taskin)?.primaryElement
            ?: when ((houseNumber - 1) % 4) {
                0 -> GeomanticElement.FEU
                1 -> GeomanticElement.TERRE
                2 -> GeomanticElement.AIR
                else -> GeomanticElement.EAU
            }
    }

    /**
     * Parses a canonical upright figure token in table cells such as `[1-1-2-1]`
     * into 4 top-to-bottom booleans (Feu, Air, Eau, Terre).
     */
    fun parseCellToken(cellText: String): GeomanticFigureShape? {
        val match = cellPattern.matchEntire(cellText.trim()) ?: return null
        val levels = (1..4).map { groupIdx ->
            match.groupValues[groupIdx] == "1"
        }
        return GeomanticFigureShape(levels)
    }

    fun formatVerticalAscii(levelsOpen: List<Boolean>): String =
        levelsOpen.joinToString("\n") { open -> if (open) "•" else "• •" }

    /**
     * Parses any ```geomancie``` diagram block (both canonical token format and
     * legacy vertical dot/dash column format) into a structured representation
     * suitable for realistic graphical rendering in Compose & PDF.
     */
    fun parseDiagram(lines: List<String>): ParsedGeomanticDiagram {
        val cleaned = lines.map { it.trimEnd() }.filter { it.isNotBlank() }
        if (cleaned.isEmpty()) return ParsedGeomanticDiagram.Raw(lines)

        // 1. Token-encoded Takht: e.g. `M1 Adama [1-2-2-2]`
        parseTokenTakht(cleaned)?.let { return it }

        // 2. Token-encoded multi-figure grid: e.g. `1. Taliki [1-1-1-1]`
        parseTokenFigureGrid(cleaned)?.let { return it }

        // 3. Legacy ASCII column Takht (`[ M1–M4 ... ]` + 4 rows of `•`/`—`)
        parseLegacyColumnTakht(cleaned)?.let { return it }

        // 4. Legacy ASCII multi-figure grid (`1.Taliki 2.Moussa ...` + 4 rows)
        parseLegacyColumnGrid(cleaned)?.let { return it }

        // 5. Single upright figure (4-level token or 4 vertical lines)
        parseSingleFigure(cleaned)?.let { return it }

        return ParsedGeomanticDiagram.Raw(lines)
    }

    private fun parseTokenTakht(lines: List<String>): ParsedGeomanticDiagram.Takht? {
        val houses = mutableMapOf<Int, TakhtHouse>()
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("[ M") || trimmed.startsWith("[M")) continue
            for (match in houseEntryRegex.findAll(trimmed)) {
                val num = match.groupValues[1].toIntOrNull() ?: continue
                val rawName = match.groupValues[2].trim().trimEnd(':', '-', '—')
                val shape = parseCellToken("[${match.groupValues[3]}]") ?: continue
                val canonical = findCanonicalFigure(shape)
                val resolvedName = resolveReadableName(rawName, canonical)
                houses[num] = TakhtHouse(
                    houseNumber = num,
                    figureName = resolvedName,
                    shape = shape,
                    canonicalFigure = canonical
                )
            }
        }
        return if (houses.size >= 15) {
            ParsedGeomanticDiagram.Takht(ensureSixteenHouses(houses.values.toList()))
        } else {
            null
        }
    }

    private fun ensureSixteenHouses(rawHouses: List<TakhtHouse>): List<TakhtHouse> {
        val map = rawHouses.associateBy { it.houseNumber }.toMutableMap()
        if (!map.containsKey(16)) {
            val m15 = map[15]
            val m1 = map[1]
            if (m15 != null && m1 != null) {
                val m16Levels = m15.shape.levelsOpen.zip(m1.shape.levelsOpen) { a, b ->
                    // parity addition mod 2: 1+1=2 (false), 2+2=2 (false), 1+2=1 (true)
                    a != b
                }
                val shape16 = GeomanticFigureShape(m16Levels)
                val canonical16 = findCanonicalFigure(shape16)
                map[16] = TakhtHouse(
                    houseNumber = 16,
                    figureName = canonical16?.westAfricanName ?: "Issue M16",
                    shape = shape16,
                    canonicalFigure = canonical16
                )
            }
        }
        return map.values.sortedBy { it.houseNumber }
    }

    private fun parseTokenFigureGrid(lines: List<String>): ParsedGeomanticDiagram.FigureGrid? {
        val figures = mutableListOf<LabeledGeomanticFigure>()
        for (line in lines) {
            for (match in indexedFigureRegex.findAll(line.trim())) {
                val rank = match.groupValues[1].toIntOrNull()
                val rawName = match.groupValues[2].trim().trimEnd(':', '-', '—')
                val shape = parseCellToken("[${match.groupValues[3]}]") ?: continue
                val canonical = findCanonicalFigure(shape)
                figures.add(
                    LabeledGeomanticFigure(
                        rankNumber = rank,
                        label = resolveReadableName(rawName, canonical),
                        shape = shape,
                        canonicalFigure = canonical
                    )
                )
            }
        }
        return if (figures.size >= 2) {
            ParsedGeomanticDiagram.FigureGrid(figures)
        } else {
            null
        }
    }

    private fun parseLegacyColumnTakht(lines: List<String>): ParsedGeomanticDiagram.Takht? {
        if (!lines.any { Regex("\\bM1\\b").containsMatchIn(it) }) return null
        val houses = mutableListOf<TakhtHouse>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            if (line.startsWith("[") && line.endsWith("]")) {
                i++
                continue
            }
            if (Regex("\\bM(1[0-6]|[1-9])\\b").containsMatchIn(line) && i + 4 < lines.size) {
                val headers = splitColumnHeaders(line)
                val symbolRows = (1..4).map { offset -> extractRowSymbols(lines[i + offset]) }
                if (headers.isNotEmpty() && symbolRows.all { it.size >= headers.size }) {
                    headers.forEachIndexed { colIdx, header ->
                        val mMatch = legacyHouseHeaderRegex.matchEntire(header.trim())
                        if (mMatch != null) {
                            val num = mMatch.groupValues[1].toInt()
                            val rawName = mMatch.groupValues[2].trim()
                            val shape = GeomanticFigureShape(symbolRows.map { it[colIdx] })
                            val canonical = findCanonicalFigure(shape)
                            houses.add(
                                TakhtHouse(
                                    houseNumber = num,
                                    figureName = resolveReadableName(rawName, canonical),
                                    shape = shape,
                                    canonicalFigure = canonical
                                )
                            )
                        }
                    }
                    i += 5
                    continue
                }
            }
            i++
        }
        return if (houses.size >= 15) {
            ParsedGeomanticDiagram.Takht(ensureSixteenHouses(houses))
        } else {
            null
        }
    }

    private fun parseLegacyColumnGrid(lines: List<String>): ParsedGeomanticDiagram.FigureGrid? {
        val figures = mutableListOf<LabeledGeomanticFigure>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            if (Regex("^\\d{1,2}\\.\\S+").containsMatchIn(line) && i + 4 < lines.size) {
                val headers = splitColumnHeaders(line)
                val symbolRows = (1..4).map { offset -> extractRowSymbols(lines[i + offset]) }
                if (headers.size >= 2 && symbolRows.all { it.size >= headers.size }) {
                    headers.forEachIndexed { colIdx, header ->
                        val nMatch = legacyNumberedHeaderRegex.matchEntire(header.trim())
                        val rank = nMatch?.groupValues?.get(1)?.toIntOrNull()
                        val rawName = nMatch?.groupValues?.get(2)?.trim() ?: header.trim()
                        val shape = GeomanticFigureShape(symbolRows.map { it[colIdx] })
                        val canonical = findCanonicalFigure(shape)
                        figures.add(
                            LabeledGeomanticFigure(
                                rankNumber = rank,
                                label = resolveReadableName(rawName, canonical),
                                shape = shape,
                                canonicalFigure = canonical
                            )
                        )
                    }
                    i += 5
                    continue
                }
            }
            i++
        }
        return if (figures.size >= 2) {
            ParsedGeomanticDiagram.FigureGrid(figures)
        } else {
            null
        }
    }

    private fun parseSingleFigure(lines: List<String>): ParsedGeomanticDiagram.SingleFigure? {
        // Direct single-line `[1-1-2-1]` diagram (e.g. `[1-1-2-1] Djanfa Almami`)
        if (lines.size == 1) {
            val tokenMatch = inlineTokenRegex.find(lines.first()) ?: return null
            val shape = parseCellToken(tokenMatch.value) ?: return null
            val canonical = findCanonicalFigure(shape)
            val label = lines.first().replace(tokenMatch.value, "").trim().ifBlank { null }
            val ranks = shape.levelsOpen.mapIndexed { idx, isOpen ->
                val element = GeomanticElement.entries[idx]
                val suffix = when (element) {
                    GeomanticElement.EAU, GeomanticElement.TERRE -> if (isOpen) "ouverte" else "fermée"
                    GeomanticElement.FEU, GeomanticElement.AIR -> if (isOpen) "ouvert" else "fermé"
                }
                SingleFigureRankLine(
                    element = element,
                    isOpen = isOpen,
                    annotation = "${element.frenchLabel} $suffix (${if (isOpen) "1 point" else "2 points"})"
                )
            }
            return ParsedGeomanticDiagram.SingleFigure(shape, canonical, label, ranks)
        }

        // Check optional leading `[1-1-2-1]` header + 4 element lines, or direct 4 lines
        var headerLabel: String? = null
        var headerShape: GeomanticFigureShape? = null
        val contentLines = if (lines.size >= 5) {
            val firstTokenMatch = inlineTokenRegex.find(lines.first())
            if (firstTokenMatch != null) {
                headerShape = parseCellToken(firstTokenMatch.value)
                headerLabel = lines.first().replace(firstTokenMatch.value, "").trim().ifBlank { null }
                lines.drop(1)
            } else {
                lines
            }
        } else {
            lines
        }

        if (contentLines.size != 4) return null

        val rankResults = contentLines.mapIndexed { idx, rawLine ->
            val trimmed = rawLine.trim()
            val element = GeomanticElement.entries[idx]
            val isOpen: Boolean = when {
                trimmed.startsWith("[1]") -> true
                trimmed.startsWith("[2]") -> false
                trimmed.startsWith("••") -> false
                trimmed.startsWith("• •") -> false
                trimmed.startsWith("1") && (trimmed.length == 1 || !trimmed[1].isDigit()) -> true
                trimmed.startsWith("2") && (trimmed.length == 1 || !trimmed[1].isDigit()) -> false
                trimmed.startsWith("•") -> true
                trimmed.startsWith("—") || trimmed.startsWith("--") -> false
                else -> return null
            }
            val strippedPrefix = trimmed
                .removePrefix("[1]")
                .removePrefix("[2]")
                .removePrefix("••")
                .removePrefix("• •")
                .removePrefix("•")
                .removePrefix("—")
                .removePrefix("--")
                .let { s ->
                    when {
                        s == "1" || s.startsWith("1 ") -> s.drop(1)
                        s == "2" || s.startsWith("2 ") -> s.drop(1)
                        else -> s
                    }
                }
            val cleanedAnnotation = strippedPrefix
                .trim()
                .removePrefix("(")
                .removeSuffix(")")
                .trim()
                .ifBlank {
                    val suffix = when (element) {
                        GeomanticElement.EAU, GeomanticElement.TERRE -> if (isOpen) "ouverte" else "fermée"
                        GeomanticElement.FEU, GeomanticElement.AIR -> if (isOpen) "ouvert" else "fermé"
                    }
                    "${element.frenchLabel} $suffix (${if (isOpen) "1 point" else "2 points"})"
                }
            SingleFigureRankLine(
                element = element,
                isOpen = isOpen,
                annotation = cleanedAnnotation
            )
        }

        val shape = headerShape ?: GeomanticFigureShape(rankResults.map { it.isOpen })
        val canonical = findCanonicalFigure(shape)
        return ParsedGeomanticDiagram.SingleFigure(
            shape = shape,
            canonicalFigure = canonical,
            headerLabel = headerLabel,
            rankLines = rankResults
        )
    }

    private fun splitColumnHeaders(headerLine: String): List<String> =
        headerLine.trim().split(Regex("\\s{2,}")).map { it.trim() }.filter { it.isNotEmpty() }

    private fun extractRowSymbols(rowLine: String): List<Boolean> {
        val tokens = rowLine.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return tokens.mapNotNull { token ->
            when (token) {
                "•", "1" -> true
                "—", "••", "2" -> false
                else -> null
            }
        }
    }

    private fun resolveReadableName(
        rawName: String,
        canonical: CanonicalGeomanticFigure?
    ): String {
        if (canonical == null) return rawName
        return if (rawName.endsWith(".") || rawName.length < canonical.westAfricanName.length) {
            canonical.westAfricanName
        } else {
            rawName
        }
    }
}
