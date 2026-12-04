package com.example

import com.example.data.format.FormattedBlock
import com.example.data.format.GeomanticGlyphs
import com.example.data.format.MarkdownDocumentParser
import com.example.data.local.VerifiedTreatiseLoader
import com.example.data.local.VerifiedTreatisePage
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerifiedTreatiseAssetTest {

    private fun resolveAssetsDir(): File {
        val candidates = listOf(
            File("src/main/assets"),
            File("app/src/main/assets")
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate src/main/assets directory from ${File(".").absolutePath}")
    }

    private fun loadAllVerifiedPages(): List<VerifiedTreatisePage> {
        val assetsDir = resolveAssetsDir()
        val pages = mutableListOf<VerifiedTreatisePage>()
        for (fileName in VerifiedTreatiseLoader.PART_ASSET_FILES) {
            val file = File(assetsDir, fileName)
            assertTrue("Missing asset file: ${file.absolutePath}", file.isFile)
            file.inputStream().use { stream ->
                pages.addAll(VerifiedTreatiseLoader.parseFromStream(stream))
            }
        }
        return pages.sortedBy { it.pageNumber }
    }

    @Test
    fun `verified French treatise covers all 407 pages cleanly and parses via MarkdownDocumentParser`() {
        val pages = loadAllVerifiedPages()
        assertEquals(407, pages.size)
        assertEquals((1..407).toList(), pages.map { it.pageNumber })

        pages.forEach { page ->
            assertTrue("Title blank on page ${page.pageNumber}", page.title.isNotBlank())
            assertTrue("Summary blank on page ${page.pageNumber}", page.summary.isNotBlank())
            assertTrue("Markdown blank on page ${page.pageNumber}", page.markdown.isNotBlank())

            val blocks = MarkdownDocumentParser.parse(page.markdown)
            assertTrue("Parser produced no blocks on page ${page.pageNumber}", blocks.isNotEmpty())
            blocks.filterIsInstance<FormattedBlock.Table>().forEach { table ->
                assertTrue(
                    "Table has too few headers on page ${page.pageNumber}",
                    table.headers.size >= 2
                )
                assertTrue(
                    "Table has no rows on page ${page.pageNumber}",
                    table.rows.isNotEmpty()
                )
            }
        }
    }

    @Test
    fun `all 407 pages draw geomantic figures strictly upright with zero sideways glyph sequences`() {
        val pages = loadAllVerifiedPages()
        val sidewaysRegex = Regex("[•—]{2,}|[•—] [•—]")

        pages.forEach { page ->
            assertFalse(
                "Sideways geomantic glyph found in title of page ${page.pageNumber}: ${page.title}",
                sidewaysRegex.containsMatchIn(page.title)
            )
            assertFalse(
                "Sideways geomantic glyph found in summary of page ${page.pageNumber}: ${page.summary}",
                sidewaysRegex.containsMatchIn(page.summary)
            )
            assertFalse(
                "Sideways geomantic glyph found in markdown of page ${page.pageNumber}",
                sidewaysRegex.containsMatchIn(page.markdown)
            )
        }

        val byPage = pages.associateBy { it.pageNumber }
        listOf(27, 38, 45, 49).forEach { tablePage ->
            val tables = MarkdownDocumentParser.parse(byPage[tablePage]!!.markdown)
                .filterIsInstance<FormattedBlock.Table>()
            assertTrue("Expected table on page $tablePage", tables.isNotEmpty())
            val glyphTokens = tables.flatMap { it.rows }.flatten()
                .mapNotNull { GeomanticGlyphs.parseCellToken(it) }
            assertEquals("Expected 16 upright figure tokens on page $tablePage", 16, glyphTokens.size)
        }
    }

    @Test
    fun `geomantic glyph parser parses upright 4-level tokens and rejects invalid cells`() {
        val djanfa = GeomanticGlyphs.parseCellToken("[1-1-2-1]")
        assertNotNull(djanfa)
        assertEquals(listOf(true, true, false, true), djanfa!!.levelsOpen)

        val nouhoun = GeomanticGlyphs.parseCellToken(" [1-1-2-2] ")
        assertNotNull(nouhoun)
        assertEquals(listOf(true, true, false, false), nouhoun!!.levelsOpen)

        val kalalaw = GeomanticGlyphs.parseCellToken("[2-2-1-1]")
        assertNotNull(kalalaw)
        assertEquals(listOf(false, false, true, true), kalalaw!!.levelsOpen)

        assertEquals(null, GeomanticGlyphs.parseCellToken("1-1-1-1"))
        assertEquals(null, GeomanticGlyphs.parseCellToken("[1-1-3-1]"))
        assertEquals(null, GeomanticGlyphs.parseCellToken("Nouhoun"))
    }

    @Test
    fun `verified nomenclature and critical Arabic audit corrections are present`() {
        val byPage = loadAllVerifiedPages().associateBy { it.pageNumber }

        // 1. Canonical 16 figures on p.27: Nouhoun vs Kalalaw, Djanfa Almami vs Lawsana
        val p27 = byPage[27]!!.markdown
        assertTrue(p27.contains("Al-Jūdala") && p27.contains("Djanfa Almami"))
        assertTrue(p27.contains("Al-‘Utba al-Khārija") && p27.contains("Lawsana"))
        assertTrue(p27.contains("Al-Naṣra al-Khārija") && p27.contains("Nouhoun"))
        assertTrue(p27.contains("Al-Naṣra al-Dākhila") && p27.contains("Kalalaw"))

        // 2. Taskin al-Huruf p.38
        val p38 = byPage[38]!!.markdown
        assertTrue(p38.contains("| 1 | *Al-Jūdala* | **Djanfa Almami**"))
        assertTrue(p38.contains("| 6 | *Al-‘Utba al-Khārija* | **Lawsana**"))
        assertTrue(p38.contains("| 9 | *Al-Naṣra al-Khārija* | **Nouhoun**"))
        assertTrue(p38.contains("| 12 | *Al-Naṣra al-Dākhila* | **Kalalaw**"))

        // 3. Taskin Abjad p.45 & Bazdah p.49
        val p45 = byPage[45]!!.markdown
        assertTrue(p45.contains("| 6 | *Al-Jūdala* | **Djanfa Almami**"))
        assertTrue(p45.contains("| 9 | *Al-Naṣra al-Khārija* | **Nouhoun**"))
        assertTrue(p45.contains("| 13 | *Al-Naṣra al-Dākhila* | **Kalalaw**"))
        assertTrue(p45.contains("| 15 | *Al-‘Utba al-Khārija* | **Lawsana**"))

        // 4. Masculin/Feminin p.78 (no Lawsana duplication)
        val p78 = byPage[78]!!.markdown
        assertTrue(p78.contains("**Djanfa Almami**") && p78.contains("**Nouhoun**") && p78.contains("**Kalalaw**"))

        // 5. Ibn Habib days p.264 & Zairja examples pp.286, 290, 293, 302-303
        assertTrue(byPage[264]!!.markdown.contains("**136**"))
        assertTrue(byPage[286]!!.markdown.contains("Tūnis"))
        assertTrue(byPage[290]!!.markdown.contains("عكس زينب من جن ثق"))
        assertTrue(byPage[293]!!.markdown.contains("قف كشف أحمد سيموت"))
        assertTrue(byPage[303]!!.markdown.contains("كسب سيحلو مع نكاحها"))

        // 6. Aristotle discourses: Nouhoun (338-341) & Kalalaw (346-348) cleanly separated
        assertTrue(byPage[338]!!.markdown.contains("Al-Naṣra al-Khārija") && byPage[338]!!.markdown.contains("**Nouhoun**"))
        assertTrue(byPage[346]!!.markdown.contains("Al-Naṣra al-Dākhila") && byPage[346]!!.markdown.contains("**Kalalaw**"))
        assertFalse(byPage[346]!!.markdown.contains("al-Naṣra al-Khārija"))

        // 7. Jadwal al-Jadawil 16x16 on p.372
        val table372 = MarkdownDocumentParser.parse(byPage[372]!!.markdown)
            .filterIsInstance<FormattedBlock.Table>()
            .firstOrNull()
        assertNotNull(table372)
        assertEquals(17, table372!!.headers.size)
        assertEquals(16, table372.rows.size)

        // 8. Restored Kha' table on p.380 with all 16 figure rows
        val table380 = MarkdownDocumentParser.parse(byPage[380]!!.markdown)
            .filterIsInstance<FormattedBlock.Table>()
            .firstOrNull()
        assertNotNull(table380)
        assertEquals(16, table380!!.rows.size)
        assertTrue(byPage[380]!!.markdown.contains("**Kalalaw**") && byPage[380]!!.markdown.contains("**Djanfa Almami**"))
    }

    @Test
    fun `treatise body pages 17 to 390 speak in the author voice without third-person meta narration`() {
        val bodyPages = loadAllVerifiedPages().filter { it.pageNumber in 17..390 }
        assertEquals(374, bodyPages.size)

        val forbiddenNarratorRegex = Regex(
            pattern = "(l[’']auteur (présente|expose|explique|rappelle|conseille|enseigne|détaille|compare|introduit|achève|montre|commente|annonce|prescrit|déconseille|signale|décrit|déploie|classe|avertit)|le cheikh al-baḥrī|le manuel recommande|l[’']ouvrage répartit|édition numérique vérifiée|version antérieure|section rétablie|conforme(ment)? à l[’']original arabe|par l[’']auteur)",
            options = setOf(RegexOption.IGNORE_CASE)
        )

        bodyPages.forEach { page ->
            val combined = "${page.title}\n${page.summary}\n${page.markdown}"
            assertFalse(
                "External narrator phrasing found on page ${page.pageNumber}: ${forbiddenNarratorRegex.find(combined)?.value}",
                forbiddenNarratorRegex.containsMatchIn(combined)
            )
        }
    }

    @Test
    fun `all treatise geomantic diagrams parse into Takht, FigureGrid, or SingleFigure without flat dashes`() {
        val byPage = loadAllVerifiedPages().associateBy { it.pageNumber }
        assertEquals(16, GeomanticGlyphs.canonicalFigures.size)

        // Page 28: 16-figure showcase grid
        val diag28 = MarkdownDocumentParser.parse(byPage[28]!!.markdown)
            .filterIsInstance<FormattedBlock.Diagram>()
            .single()
        val parsed28 = GeomanticGlyphs.parseDiagram(diag28.lines)
        assertTrue(parsed28 is com.example.data.format.ParsedGeomanticDiagram.FigureGrid)
        assertEquals(16, (parsed28 as com.example.data.format.ParsedGeomanticDiagram.FigureGrid).figures.size)

        // Page 31: 16-house Takht pyramid
        val diag31 = MarkdownDocumentParser.parse(byPage[31]!!.markdown)
            .filterIsInstance<FormattedBlock.Diagram>()
            .single()
        val parsed31 = GeomanticGlyphs.parseDiagram(diag31.lines)
        assertTrue(parsed31 is com.example.data.format.ParsedGeomanticDiagram.Takht)
        val houses31 = (parsed31 as com.example.data.format.ParsedGeomanticDiagram.Takht).houses
        assertEquals((1..16).toList(), houses31.map { it.houseNumber })
        assertEquals("Adama", houses31.first { it.houseNumber == 1 }.figureName)
        assertEquals("Tontigui Garya", houses31.first { it.houseNumber == 2 }.figureName)
        assertEquals("Nouhoun", houses31.first { it.houseNumber == 15 }.figureName)

        // Page 302: 16-house Zairja Takht pyramid (with M16 = M15 + M1 = Djanfa Almami)
        val diag302 = MarkdownDocumentParser.parse(byPage[302]!!.markdown)
            .filterIsInstance<FormattedBlock.Diagram>()
            .single()
        val parsed302 = GeomanticGlyphs.parseDiagram(diag302.lines)
        assertTrue(parsed302 is com.example.data.format.ParsedGeomanticDiagram.Takht)
        val houses302 = (parsed302 as com.example.data.format.ParsedGeomanticDiagram.Takht).houses
        assertEquals((1..16).toList(), houses302.map { it.houseNumber })
        assertEquals("Djanfa Almami", houses302.first { it.houseNumber == 16 }.figureName)

        // Balanced 4x4 elemental partition & Taskin resting house elements
        val elementCounts = GeomanticGlyphs.canonicalFigures.groupingBy { it.primaryElement }.eachCount()
        assertEquals(4, elementCounts[com.example.data.format.GeomanticElement.FEU])
        assertEquals(4, elementCounts[com.example.data.format.GeomanticElement.AIR])
        assertEquals(4, elementCounts[com.example.data.format.GeomanticElement.EAU])
        assertEquals(4, elementCounts[com.example.data.format.GeomanticElement.TERRE])

        // Under Huruf, M3 rests under Malidjou (Eau -> Blue 28%) while Page 31 M3 occupant Nouhoun is Feu (Orange)
        assertEquals(
            com.example.data.format.GeomanticElement.EAU,
            GeomanticGlyphs.restingElementForHouse(3, com.example.data.format.TakhtTaskinType.HURUF)
        )
        assertEquals(
            com.example.data.format.GeomanticElement.FEU,
            houses31.first { it.houseNumber == 3 }.canonicalFigure?.primaryElement
        )
        assertEquals(
            com.example.data.format.GeomanticElement.FEU,
            GeomanticGlyphs.restingElementForHouse(1, com.example.data.format.TakhtTaskinType.BURUJ)
        )
        assertEquals(
            com.example.data.format.GeomanticElement.TERRE,
            GeomanticGlyphs.restingElementForHouse(2, com.example.data.format.TakhtTaskinType.BURUJ)
        )
        assertEquals(
            com.example.data.format.GeomanticElement.AIR,
            GeomanticGlyphs.restingElementForHouse(3, com.example.data.format.TakhtTaskinType.BURUJ)
        )
        assertEquals(
            com.example.data.format.GeomanticElement.EAU,
            GeomanticGlyphs.restingElementForHouse(4, com.example.data.format.TakhtTaskinType.BURUJ)
        )

        // 15-house Takht input automatically derives M16 = M15 XOR M1 for strict 8/4/2/2 pyramid
        val synthetic15 = (1..15).map { idx ->
            val fig = GeomanticGlyphs.canonicalFigures[(idx - 1) % 16]
            "M$idx ${fig.westAfricanName} ${fig.shape.codeToken}"
        }
        val parsedSynthetic = GeomanticGlyphs.parseDiagram(synthetic15) as com.example.data.format.ParsedGeomanticDiagram.Takht
        assertEquals((1..16).toList(), parsedSynthetic.houses.map { it.houseNumber })

        // Pages 319..354: All 16 single-figure Aristotle diagrams parse cleanly
        val singleDiagPages = byPage.values.filter { page ->
            page.pageNumber in 319..354 &&
                MarkdownDocumentParser.parse(page.markdown).any { it is FormattedBlock.Diagram }
        }
        assertEquals(16, singleDiagPages.size)
        singleDiagPages.forEach { page ->
            val diag = MarkdownDocumentParser.parse(page.markdown)
                .filterIsInstance<FormattedBlock.Diagram>()
                .single()
            val parsed = GeomanticGlyphs.parseDiagram(diag.lines)
            assertTrue(
                "Expected SingleFigure on page ${page.pageNumber}",
                parsed is com.example.data.format.ParsedGeomanticDiagram.SingleFigure
            )
            assertNotNull(
                "Expected canonical figure match on page ${page.pageNumber}",
                (parsed as com.example.data.format.ParsedGeomanticDiagram.SingleFigure).canonicalFigure
            )
            assertFalse(
                "Unexpected flat horizontal bar in diagram on page ${page.pageNumber}",
                diag.lines.any { it.contains("—   ") || it.trimStart().startsWith("—") }
            )
        }
    }
}
