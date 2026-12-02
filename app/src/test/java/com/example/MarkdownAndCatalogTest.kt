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

        val inline = MarkdownDocumentParser.parseInlineSegments("Texte **gras** et *italique*")
        assertEquals(4, inline.size)
        assertTrue(inline[1].isBold)
        assertTrue(inline[3].isItalic)
    }

    @Test
    fun `extracts clean French title and finds treatise section for page`() {
        val md = "# Préambule de **Cheikh al-Baḥrī**\n\nLouange à Dieu."
        assertEquals("Préambule de Cheikh al-Baḥrī", TranslationRepository.extractTitle(md, 17))
        val sec = TreatiseCatalog.findSectionForPage(17)
        assertEquals("muqaddima", sec?.id)
        val tocSec = TreatiseCatalog.findSectionForPage(395)
        assertEquals("original_toc", tocSec?.id)
    }
}
