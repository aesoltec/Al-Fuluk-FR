package com.example

import com.example.data.ai.TranslationRepository
import com.example.data.format.FormattedBlock
import com.example.data.format.MarkdownDocumentParser
import com.example.data.model.TreatiseCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownAndCatalogTest {

    @Test
    fun `parses headings, quotes, geomantic diagrams, tables, and inline styling`() {
        val sample = """
            # Chapitre des figures
            ## Figure d’Al-Jūdalah

            Voici l’énoncé **principal** de *l’élément feu* :

            > Ô chercheur de vérité, observe le rang du Takht,
            > Et pèse les témoins avec justesse.

            ```geomancie
            •
            •
            —
            •
            ```

            | Maison | Nature | Valeur |
            | --- | --- | --- |
            | Première | Feu | Favorable |
            | Septième | Air | Neutre |

            - Première condition : intention claire
            1. Tracer quatre lignes
        """.trimIndent()

        val blocks = MarkdownDocumentParser.parse(sample)
        assertTrue(blocks[0] is FormattedBlock.Heading)
        assertEquals(1, (blocks[0] as FormattedBlock.Heading).level)
        assertTrue(blocks[1] is FormattedBlock.Heading)
        assertEquals(2, (blocks[1] as FormattedBlock.Heading).level)
        assertTrue(blocks[2] is FormattedBlock.Paragraph)
        assertTrue(blocks[3] is FormattedBlock.Quote)
        assertEquals(2, (blocks[3] as FormattedBlock.Quote).lines.size)
        assertTrue(blocks[4] is FormattedBlock.Diagram)
        assertEquals(4, (blocks[4] as FormattedBlock.Diagram).lines.size)
        assertTrue(blocks[5] is FormattedBlock.Table)
        val table = blocks[5] as FormattedBlock.Table
        assertEquals(listOf("Maison", "Nature", "Valeur"), table.headers)
        assertEquals(2, table.rows.size)
        assertTrue(blocks[6] is FormattedBlock.ListItem)
        assertTrue(blocks[7] is FormattedBlock.ListItem)

        val inline = MarkdownDocumentParser.parseInlineSegments(
            "Texte **gras**, *italique*, ***les deux*** et `takht`"
        )
        assertEquals(8, inline.size)
        assertTrue(inline[1].isBold)
        assertTrue(inline[3].isItalic)
        assertTrue(inline[5].isBold && inline[5].isItalic)
        assertTrue(inline[7].isCode)
    }

    @Test
    fun `extracts clean French title, finds treatise section, and builds search snippets`() {
        val md = "# Préambule de **Cheikh al-Baḥrī**\n\nLouange à Dieu, voici les seize figures du sable."
        assertEquals("Préambule de Cheikh al-Baḥrī", TranslationRepository.extractTitle(md, 17))
        val sec = TreatiseCatalog.findSectionForPage(17)
        assertEquals("muqaddima", sec?.id)
        val tocSec = TreatiseCatalog.findSectionForPage(395)
        assertEquals("original_toc", tocSec?.id)

        val snippet = com.example.ui.components.extractSearchSnippet(md, "seize figures")
        assertTrue(snippet.contains("seize figures"))

        val legacyParsed = com.example.data.format.GeomanticGlyphs.parseDiagram(listOf("•", "•", "—", "•"))
        assertTrue(legacyParsed is com.example.data.format.ParsedGeomanticDiagram.SingleFigure)
        assertEquals(
            "Djanfa Almami",
            (legacyParsed as com.example.data.format.ParsedGeomanticDiagram.SingleFigure).canonicalFigure?.westAfricanName
        )
    }

    @Test
    fun `resolves multi-chapter page selections and extracts bookmark passage suggestions`() {
        val selectedIds = listOf("muqaddima", "figures_elements")
        val sections = TreatiseCatalog.findSectionsByIds(selectedIds)
        assertEquals(2, sections.size)

        val resolvedPages = TreatiseCatalog.resolvePageNumbersForSections(selectedIds)
        // muqaddima = 17..20 (4 pages), figures_elements = 27..31 (5 pages)
        assertEquals(setOf(17, 18, 19, 20, 27, 28, 29, 30, 31), resolvedPages)
        assertTrue(TreatiseCatalog.resolvePageNumbersForSections(emptyList()).isEmpty())

        val sampleMd = """
            # Règle des quatre Mères
            
            > Observe d'abord les quatre maisons d'ouverture avant de juger.
            
            ```geomancie
            M1 Adama [1-2-2-2]
            ```
            
            Les Filles procèdent des têtes jusqu'aux pieds selon l'ordre élémentaire.
        """.trimIndent()

        val suggestions = com.example.ui.components.extractBookmarkPassageSuggestions(sampleMd)
        assertEquals(3, suggestions.size)
        assertEquals("Règle des quatre Mères", suggestions[0])
        assertTrue(suggestions[1].contains("Observe d'abord"))
        assertTrue(suggestions[2].contains("Les Filles procèdent"))

        val chapterBookmark = com.example.data.local.BookmarkEntity(
            documentId = TreatiseCatalog.BUNDLED_DOC_ID,
            documentTitle = TreatiseCatalog.BUNDLED_TITLE,
            type = com.example.data.local.BookmarkType.CHAPTER.name,
            pageNumber = 27,
            endPageNumber = 31,
            chapterId = "figures_elements",
            title = "Les 16 figures & les 4 éléments"
        )
        assertEquals(com.example.data.local.BookmarkType.CHAPTER, chapterBookmark.bookmarkType)
    }

    @Test
    fun `calculates chapter scroll progress accurately across scroll states and pages`() {
        val section = TreatiseCatalog.findSectionForPage(27)!! // pages 27..31 (5 pages)

        val startTop = com.example.data.model.calculateChapterScrollProgress(
            currentPage = 27,
            totalDocumentPages = 407,
            currentSection = section,
            documentTitle = TreatiseCatalog.BUNDLED_TITLE,
            scrollValue = 0,
            scrollMaxValue = 1000,
            hasScrollableText = true
        )
        assertEquals(1, startTop.currentPageInChapter)
        assertEquals(5, startTop.totalPagesInChapter)
        assertEquals(0, startTop.percentageInt)

        val midFirstPage = com.example.data.model.calculateChapterScrollProgress(
            currentPage = 27,
            totalDocumentPages = 407,
            currentSection = section,
            documentTitle = TreatiseCatalog.BUNDLED_TITLE,
            scrollValue = 500,
            scrollMaxValue = 1000,
            hasScrollableText = true
        )
        assertEquals(10, midFirstPage.percentageInt)

        val unmeasuredSentinel = com.example.data.model.calculateChapterScrollProgress(
            currentPage = 28,
            totalDocumentPages = 407,
            currentSection = section,
            documentTitle = TreatiseCatalog.BUNDLED_TITLE,
            scrollValue = 0,
            scrollMaxValue = Int.MAX_VALUE,
            hasScrollableText = true
        )
        assertEquals(20, unmeasuredSentinel.percentageInt)

        val endBottom = com.example.data.model.calculateChapterScrollProgress(
            currentPage = 31,
            totalDocumentPages = 407,
            currentSection = section,
            documentTitle = TreatiseCatalog.BUNDLED_TITLE,
            scrollValue = 800,
            scrollMaxValue = 800,
            hasScrollableText = true
        )
        assertEquals(100, endBottom.percentageInt)

        val shortPageFit = com.example.data.model.calculateChapterScrollProgress(
            currentPage = 27,
            totalDocumentPages = 407,
            currentSection = section,
            documentTitle = TreatiseCatalog.BUNDLED_TITLE,
            scrollValue = 0,
            scrollMaxValue = 0,
            hasScrollableText = true
        )
        assertEquals(20, shortPageFit.percentageInt)

        val externalFallback = com.example.data.model.calculateChapterScrollProgress(
            currentPage = 5,
            totalDocumentPages = 10,
            currentSection = null,
            documentTitle = "Doc externe",
            scrollValue = 100,
            scrollMaxValue = 200,
            hasScrollableText = true
        )
        assertEquals(5, externalFallback.currentPageInChapter)
        assertEquals(10, externalFallback.totalPagesInChapter)
        assertEquals(45, externalFallback.percentageInt)
    }

    @Test
    fun `cleans and splits Arabic text into bounded TTS chunks`() {
        val raw = """
            # بسم الله الرحمن الرحيم
            الحمد لله الذي علم الإنسان ما لم يعلم، والصلاة على نبيه الكريم.
            واعلم أيها الطالب أن أصول الرمل ستة عشر شكلاً؛ منها أربعة عناصر: النار والهواء والماء والتراب.
            وكل شكل ينطق بقدر بيته ومرتبته في التخت.
        """.trimIndent()

        val cleaned = com.example.data.audio.ArabicSpeechTextHelper.cleanArabicTextForSpeech(raw)
        assertTrue(!cleaned.contains("#"))
        assertTrue(cleaned.contains("بسم الله الرحمن الرحيم"))

        val chunks = com.example.data.audio.ArabicSpeechTextHelper.splitArabicTextForTts(
            rawText = raw,
            maxChunkLength = 90
        )
        assertTrue(chunks.size >= 3)
        assertTrue(chunks.all { it.length <= 90 })
        assertTrue(com.example.data.audio.ArabicSpeechTextHelper.splitArabicTextForTts("   \n  ").isEmpty())
    }
}
