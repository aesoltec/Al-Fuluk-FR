package com.example.data.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.format.FormattedBlock
import com.example.data.format.GeomanticElement
import com.example.data.format.GeomanticFigureShape
import com.example.data.format.GeomanticGlyphs
import com.example.data.format.MarkdownDocumentParser
import com.example.data.format.ParsedGeomanticDiagram
import com.example.data.format.TakhtHouse
import com.example.data.format.TakhtTaskinType
import com.example.data.local.TranslatedPageEntity
import com.example.data.model.PdfExportStyle
import com.example.data.model.TreatiseCatalog
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PdfExportOptions(
    val documentTitle: String,
    val documentSubtitle: String,
    val pages: List<TranslatedPageEntity>,
    val includeCoverPage: Boolean = true,
    val includeOriginalPageMarkers: Boolean = true,
    val style: PdfExportStyle = PdfExportStyle.CLASSIC_SERIF,
    val includedChapterTitles: List<String> = emptyList()
)

data class PdfExportResult(
    val exportedPdfPages: Int,
    val translatedSourcePages: Int
)

class FrenchPdfExporter(private val context: Context) {

    private val pageWidth = 595 // A4 width in points (72 dpi)
    private val pageHeight = 842 // A4 height in points (72 dpi)
    private val marginH = 48f
    private val marginTop = 64f
    private val marginBottom = 56f
    private val contentWidth = (pageWidth - marginH * 2).toInt()

    private val emeraldColor = Color.rgb(15, 66, 59)
    private val goldColor = Color.rgb(140, 98, 25)
    private val cinnabarColor = Color.rgb(125, 52, 40)
    private val inkColor = Color.rgb(25, 34, 32)
    private val mutedColor = Color.rgb(92, 104, 100)
    private val parchmentTint = Color.rgb(248, 243, 232)
    private val takhtBackdropTint = Color.rgb(243, 235, 217)
    private val takhtCardTint = Color.rgb(251, 247, 238)
    private val tableHeaderTint = Color.rgb(235, 227, 210)
    private val borderRuleColor = Color.rgb(206, 196, 174)

    private fun elementColorRgb(index: Int): Int = when (index) {
        0 -> Color.rgb(222, 87, 0)   // Feu (Orange)
        1 -> Color.rgb(29, 122, 76)  // Air (Vert)
        2 -> Color.rgb(29, 95, 209)  // Eau (Bleu)
        else -> Color.rgb(138, 82, 28) // Terre (Marron)
    }

    private fun elementColor(element: GeomanticElement): Int = elementColorRgb(element.index)

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun composite28PercentOverCard(fgColor: Int): Int {
        val alpha = 0.28f
        val r = (Color.red(fgColor) * alpha + Color.red(takhtCardTint) * (1f - alpha)).toInt()
        val g = (Color.green(fgColor) * alpha + Color.green(takhtCardTint) * (1f - alpha)).toInt()
        val b = (Color.blue(fgColor) * alpha + Color.blue(takhtCardTint) * (1f - alpha)).toInt()
        return Color.rgb(r, g, b)
    }

    suspend fun exportToUri(uri: Uri, options: PdfExportOptions): PdfExportResult =
        withContext(Dispatchers.IO) {
            val out = context.contentResolver.openOutputStream(uri)
                ?: error("Impossible d’écrire dans le fichier PDF de destination.")
            out.use { stream ->
                writePdf(stream, options)
            }
        }

    suspend fun exportToShareFile(fileName: String, options: PdfExportOptions): Pair<File, PdfExportResult> =
        withContext(Dispatchers.IO) {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }
            val outFile = File(exportDir, safeName)
            val result = FileOutputStream(outFile).use { stream ->
                writePdf(stream, options)
            }
            outFile to result
        }

    private fun writePdf(outputStream: OutputStream, options: PdfExportOptions): PdfExportResult {
        require(options.pages.isNotEmpty()) {
            "Aucune page traduite à exporter."
        }

        val displayTf = ResourcesCompat.getFont(context, R.font.playfair_display) ?: Typeface.SERIF
        val serifTf = ResourcesCompat.getFont(context, R.font.lora) ?: Typeface.SERIF
        val sansTf = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) ?: Typeface.SANS_SERIF
        val monoTf = ResourcesCompat.getFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE

        val bodyTf = if (options.style == PdfExportStyle.CLASSIC_SERIF) serifTf else sansTf
        val headingTf = if (options.style == PdfExportStyle.CLASSIC_SERIF) displayTf else sansTf

        val pdf = PdfDocument()
        var currentPdfPageNum = 0

        try {
            if (options.includeCoverPage) {
                currentPdfPageNum++
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPdfPageNum).create()
                val page = pdf.startPage(pageInfo)
                drawCoverPage(page.canvas, options, headingTf, bodyTf, sansTf)
                pdf.finishPage(page)
            }

            var activePage: PdfDocument.Page? = null
            var activeCanvas: Canvas? = null
            var cursorY = marginTop

            fun startNewContentPage(origPageHint: Int): Canvas {
                activePage?.let { pdf.finishPage(it) }
                currentPdfPageNum++
                val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPdfPageNum).create()
                val page = pdf.startPage(info)
                activePage = page
                val c = page.canvas
                activeCanvas = c
                drawRunningHeaderAndFooter(
                    canvas = c,
                    docTitle = options.documentTitle,
                    pdfPageNumber = currentPdfPageNum,
                    origPageHint = origPageHint,
                    includeOrigMarker = options.includeOriginalPageMarkers,
                    sansTf = sansTf
                )
                cursorY = marginTop + 8f
                return c
            }

            fun ensureSpace(neededHeight: Float, origPageHint: Int): Canvas {
                val existing = activeCanvas
                return if (existing == null || cursorY + neededHeight > pageHeight - marginBottom) {
                    startNewContentPage(origPageHint)
                } else {
                    existing
                }
            }

            fun currentCanvas(origPageHint: Int): Canvas =
                activeCanvas ?: startNewContentPage(origPageHint)

            val sortedPages = options.pages.sortedBy { it.pageNumber }
            var lastSectionId: String? = null
            sortedPages.forEachIndexed { pageIdx, entity ->
                if (activeCanvas == null) {
                    startNewContentPage(entity.pageNumber)
                } else if (pageIdx > 0) {
                    if (cursorY > pageHeight - marginBottom - 140f) {
                        startNewContentPage(entity.pageNumber)
                    } else {
                        cursorY += 14f
                    }
                }

                if (options.includedChapterTitles.isNotEmpty()) {
                    val section = TreatiseCatalog.findSectionForPage(entity.pageNumber)
                    if (section != null && section.id != lastSectionId) {
                        lastSectionId = section.id
                        val c = ensureSpace(46f, entity.pageNumber)
                        drawChapterDividerBanner(
                            canvas = c,
                            titleFr = section.titleFr,
                            pageRange = "pp. ${section.startPdfPage}–${section.endPdfPage}",
                            headingTf = headingTf,
                            sansTf = sansTf,
                            y = cursorY
                        )
                        cursorY += 38f
                    }
                }

                if (options.includeOriginalPageMarkers) {
                    val c = ensureSpace(34f, entity.pageNumber)
                    drawSourcePageBadge(c, entity.pageNumber, entity.frenchTitle, sansTf, cursorY)
                    cursorY += 28f
                }

                val blocks = MarkdownDocumentParser.parse(entity.frenchMarkdown)
                for ((blockIdx, block) in blocks.withIndex()) {
                    when (block) {
                        is FormattedBlock.Heading -> {
                            val fontSize = when (block.level) {
                                1 -> 16.5f
                                2 -> 13.5f
                                else -> 11.8f
                            }
                            val color = when (block.level) {
                                1 -> emeraldColor
                                2 -> cinnabarColor
                                else -> inkColor
                            }
                            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                typeface = Typeface.create(headingTf, Typeface.BOLD)
                                textSize = fontSize
                                this.color = color
                            }
                            val layout = buildStaticLayout(
                                buildStyledText(block.text),
                                paint,
                                contentWidth
                            )
                            val extraKeepWithNext = if (blockIdx + 1 < blocks.size) 36f else 0f
                            val c = ensureSpace(layout.height + 18f + extraKeepWithNext, entity.pageNumber)

                            cursorY += if (block.level == 1) 8f else 5f
                            c.save()
                            c.translate(marginH, cursorY)
                            layout.draw(c)
                            c.restore()
                            cursorY += layout.height.toFloat()

                            if (block.level == 1) {
                                cursorY += 4f
                                val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    this.color = goldColor
                                    strokeWidth = 1.4f
                                }
                                c.drawLine(
                                    marginH,
                                    cursorY,
                                    marginH + 140f,
                                    cursorY,
                                    rulePaint
                                )
                                cursorY += 8f
                            } else {
                                cursorY += 6f
                            }
                        }

                        is FormattedBlock.Paragraph -> {
                            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                typeface = bodyTf
                                textSize = 10.8f
                                color = inkColor
                            }
                            val layout = buildStaticLayout(
                                buildStyledText(block.text),
                                paint,
                                contentWidth,
                                lineSpacingMult = 1.32f
                            )
                            val c = ensureSpace(layout.height + 10f, entity.pageNumber)
                            c.save()
                            c.translate(marginH, cursorY)
                            layout.draw(c)
                            c.restore()
                            cursorY += layout.height + 9f
                        }

                        is FormattedBlock.Quote -> {
                            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                typeface = Typeface.create(serifTf, Typeface.ITALIC)
                                textSize = 10.6f
                                color = inkColor
                            }
                            val joined = block.lines.joinToString("\n")
                            val quoteWidth = (contentWidth - 26).coerceAtLeast(100)
                            val layout = buildStaticLayout(
                                buildStyledText(joined),
                                paint,
                                quoteWidth,
                                lineSpacingMult = 1.32f
                            )
                            val boxHeight = layout.height + 16f
                            val c = ensureSpace(boxHeight + 8f, entity.pageNumber)

                            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = parchmentTint }
                            c.drawRect(
                                marginH,
                                cursorY,
                                marginH + contentWidth,
                                cursorY + boxHeight,
                                bgPaint
                            )
                            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = goldColor }
                            c.drawRect(
                                marginH,
                                cursorY,
                                marginH + 3.5f,
                                cursorY + boxHeight,
                                barPaint
                            )
                            c.save()
                            c.translate(marginH + 14f, cursorY + 8f)
                            layout.draw(c)
                            c.restore()
                            cursorY += boxHeight + 9f
                        }

                        is FormattedBlock.Diagram -> {
                            cursorY = drawDiagramBlock(
                                diagram = block,
                                startY = cursorY,
                                headingTf = headingTf,
                                bodyTf = bodyTf,
                                sansTf = sansTf,
                                monoTf = monoTf,
                                ensurePageSpace = { needed ->
                                    ensureSpace(needed, entity.pageNumber)
                                }
                            )
                            cursorY += 9f
                        }

                        is FormattedBlock.ListItem -> {
                            val markerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                typeface = Typeface.create(sansTf, Typeface.BOLD)
                                textSize = 10.5f
                                color = emeraldColor
                            }
                            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                typeface = bodyTf
                                textSize = 10.6f
                                color = inkColor
                            }
                            val itemWidth = (contentWidth - 20).coerceAtLeast(100)
                            val layout = buildStaticLayout(
                                buildStyledText(block.text),
                                textPaint,
                                itemWidth,
                                lineSpacingMult = 1.28f
                            )
                            val c = ensureSpace(layout.height + 6f, entity.pageNumber)
                            c.drawText(block.marker, marginH + 2f, cursorY + 11f, markerPaint)
                            c.save()
                            c.translate(marginH + 18f, cursorY)
                            layout.draw(c)
                            c.restore()
                            cursorY += layout.height + 5f
                        }

                        is FormattedBlock.Table -> {
                            cursorY = drawTable(
                                table = block,
                                startY = cursorY,
                                headerTf = sansTf,
                                cellTf = bodyTf,
                                getCanvas = { currentCanvas(entity.pageNumber) },
                                ensurePageSpace = { needed ->
                                    ensureSpace(needed, entity.pageNumber)
                                },
                                startFreshPage = {
                                    startNewContentPage(entity.pageNumber)
                                    cursorY
                                }
                            )
                            cursorY += 8f
                        }

                        FormattedBlock.Divider -> {
                            val c = ensureSpace(14f, entity.pageNumber)
                            val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = borderRuleColor
                                strokeWidth = 0.8f
                            }
                            c.drawLine(
                                marginH + 40f,
                                cursorY + 5f,
                                marginH + contentWidth - 40f,
                                cursorY + 5f,
                                rulePaint
                            )
                            cursorY += 12f
                        }
                    }
                }
            }

            activePage?.let { pdf.finishPage(it) }
            pdf.writeTo(outputStream)
            outputStream.flush()
            return PdfExportResult(
                exportedPdfPages = currentPdfPageNum,
                translatedSourcePages = sortedPages.size
            )
        } finally {
            pdf.close()
        }
    }

    private fun drawCoverPage(
        canvas: Canvas,
        options: PdfExportOptions,
        headingTf: Typeface,
        bodyTf: Typeface,
        sansTf: Typeface
    ) {
        canvas.drawColor(Color.rgb(252, 249, 242))

        val outerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = emeraldColor
            strokeWidth = 2.2f
        }
        val innerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = goldColor
            strokeWidth = 1.0f
        }
        canvas.drawRect(32f, 32f, pageWidth - 32f, pageHeight - 32f, outerBorder)
        canvas.drawRect(40f, 40f, pageWidth - 40f, pageHeight - 40f, innerBorder)

        // Geometric diamond emblem at top
        val cx = pageWidth / 2f
        val cy = 155f
        val emblemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = goldColor
            strokeWidth = 1.6f
        }
        val diamond = Path().apply {
            moveTo(cx, cy - 34f)
            lineTo(cx + 34f, cy)
            lineTo(cx, cy + 34f)
            lineTo(cx - 34f, cy)
            close()
        }
        canvas.drawPath(diamond, emblemPaint)
        canvas.drawCircle(cx, cy, 18f, emblemPaint)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldColor }
        canvas.drawCircle(cx, cy, 4f, dotPaint)

        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(sansTf, Typeface.BOLD)
            textSize = 10.5f
            color = goldColor
            letterSpacing = 0.14f
        }
        val label = "TRAITÉ COMPLET DE GÉOMANCIE"
        val labelW = labelPaint.measureText(label)
        canvas.drawText(label, cx - labelW / 2f, 235f, labelPaint)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(headingTf, Typeface.BOLD)
            textSize = 26f
            color = emeraldColor
        }
        val titleLayout = buildStaticLayout(
            options.documentTitle,
            titlePaint,
            (pageWidth - 130),
            alignment = Layout.Alignment.ALIGN_CENTER,
            lineSpacingMult = 1.2f
        )
        canvas.save()
        canvas.translate(65f, 265f)
        titleLayout.draw(canvas)
        canvas.restore()

        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(bodyTf, Typeface.ITALIC)
            textSize = 13f
            color = cinnabarColor
        }
        val subLayout = buildStaticLayout(
            options.documentSubtitle,
            subtitlePaint,
            (pageWidth - 140),
            alignment = Layout.Alignment.ALIGN_CENTER,
            lineSpacingMult = 1.3f
        )
        canvas.save()
        canvas.translate(70f, 285f + titleLayout.height)
        subLayout.draw(canvas)
        canvas.restore()

        val minPage = options.pages.minOf { it.pageNumber }
        val maxPage = options.pages.maxOf { it.pageNumber }
        val dateStr = SimpleDateFormat("dd MMMM yyyy", Locale.FRENCH).format(Date())

        val hasChapters = options.includedChapterTitles.isNotEmpty()
        val chapterSummary = if (hasChapters) {
            val preview = options.includedChapterTitles.take(4).joinToString(" • ")
            val extra = if (options.includedChapterTitles.size > 4) {
                " (+${options.includedChapterTitles.size - 4} autres)"
            } else {
                ""
            }
            "Chapitres (${options.includedChapterTitles.size}) : $preview$extra"
        } else {
            null
        }
        val boxHeight = if (hasChapters) 130f else 96f
        val metaY = pageHeight - (if (hasChapters) 235f else 210f)
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = parchmentTint }
        canvas.drawRect(88f, metaY, pageWidth - 88f, metaY + boxHeight, boxPaint)
        canvas.drawRect(88f, metaY, pageWidth - 88f, metaY + boxHeight, innerBorder)

        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = sansTf
            textSize = 10.2f
            color = inkColor
        }
        val metaText = buildString {
            if (chapterSummary != null) {
                appendLine(chapterSummary)
            }
            appendLine("Feuillets inclus : $minPage à $maxPage (${options.pages.size} feuillet(s))")
            appendLine("Présentation : titres, vers, tableaux et figures tracées debout")
            append("Édité le $dateStr — Cheikh Muḥammad ibn Shammās al-Baḥrī")
        }
        val metaLayout = buildStaticLayout(
            metaText,
            metaPaint,
            (pageWidth - 208),
            alignment = Layout.Alignment.ALIGN_CENTER,
            lineSpacingMult = 1.35f
        )
        canvas.save()
        canvas.translate(104f, metaY + 16f)
        metaLayout.draw(canvas)
        canvas.restore()
    }

    private fun drawChapterDividerBanner(
        canvas: Canvas,
        titleFr: String,
        pageRange: String,
        headingTf: Typeface,
        sansTf: Typeface,
        y: Float
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = parchmentTint }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = goldColor
            strokeWidth = 1.1f
        }
        canvas.drawRect(marginH, y, marginH + contentWidth, y + 30f, bgPaint)
        canvas.drawRect(marginH, y, marginH + contentWidth, y + 30f, borderPaint)

        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldColor }
        canvas.drawRect(marginH, y, marginH + 4f, y + 30f, accentPaint)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(headingTf, Typeface.BOLD)
            textSize = 11.2f
            color = emeraldColor
        }
        val rangePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(sansTf, Typeface.BOLD)
            textSize = 8.8f
            color = goldColor
        }
        val rangeW = rangePaint.measureText(pageRange)
        val clipped = if (titleFr.length > 48) titleFr.take(45) + "…" else titleFr
        canvas.drawText(clipped, marginH + 12f, y + 19f, titlePaint)
        canvas.drawText(pageRange, marginH + contentWidth - 10f - rangeW, y + 19f, rangePaint)
    }

    private fun drawRunningHeaderAndFooter(
        canvas: Canvas,
        docTitle: String,
        pdfPageNumber: Int,
        origPageHint: Int,
        includeOrigMarker: Boolean,
        sansTf: Typeface
    ) {
        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = sansTf
            textSize = 8.5f
            color = mutedColor
        }
        val clippedTitle = if (docTitle.length > 52) docTitle.take(49) + "…" else docTitle
        canvas.drawText(clippedTitle, marginH, 34f, headerPaint)

        if (includeOrigMarker) {
            val rightLabel = "Source : p. $origPageHint"
            val w = headerPaint.measureText(rightLabel)
            canvas.drawText(rightLabel, pageWidth - marginH - w, 34f, headerPaint)
        }

        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderRuleColor
            strokeWidth = 0.7f
        }
        canvas.drawLine(marginH, 42f, pageWidth - marginH, 42f, rulePaint)

        canvas.drawLine(marginH, pageHeight - 40f, pageWidth - marginH, pageHeight - 40f, rulePaint)
        val footerText = "Page $pdfPageNumber"
        val fw = headerPaint.measureText(footerText)
        canvas.drawText(footerText, pageWidth / 2f - fw / 2f, pageHeight - 24f, headerPaint)
    }

    private fun drawSourcePageBadge(
        canvas: Canvas,
        sourcePageNumber: Int,
        title: String,
        sansTf: Typeface,
        y: Float
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tableHeaderTint }
        canvas.drawRect(marginH, y, marginH + contentWidth, y + 20f, bgPaint)

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(sansTf, Typeface.BOLD)
            textSize = 8.8f
            color = emeraldColor
        }
        val cleanTitle = if (title.length > 58) title.take(55) + "…" else title
        canvas.drawText("Page d’origine $sourcePageNumber — $cleanTitle", marginH + 8f, y + 13.5f, textPaint)
    }

    private fun drawTable(
        table: FormattedBlock.Table,
        startY: Float,
        headerTf: Typeface,
        cellTf: Typeface,
        getCanvas: () -> Canvas,
        ensurePageSpace: (Float) -> Unit,
        startFreshPage: () -> Float
    ): Float {
        val colCount = table.headers.size.coerceAtLeast(1)
        val colWidth = contentWidth.toFloat() / colCount
        val cellPadH = 6f
        val cellPadV = 5f
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = borderRuleColor
            strokeWidth = 0.8f
        }
        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tableHeaderTint }
        val altRowBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = parchmentTint }

        val headerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(headerTf, Typeface.BOLD)
            textSize = 9.2f
            color = emeraldColor
        }
        val cellTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cellTf
            textSize = 9.2f
            color = inkColor
        }

        fun measureRow(cells: List<String>, paint: TextPaint, allowGlyphs: Boolean): Pair<Float, List<MeasuredCell>> {
            val innerW = (colWidth - cellPadH * 2).toInt().coerceAtLeast(24)
            val measured = cells.map { cell ->
                val shape = if (allowGlyphs) GeomanticGlyphs.parseCellToken(cell) else null
                if (shape != null) {
                    MeasuredCell.GlyphCell(shape)
                } else {
                    MeasuredCell.TextCell(
                        buildStaticLayout(buildStyledText(cell), paint, innerW, lineSpacingMult = 1.2f)
                    )
                }
            }
            val maxH = (measured.maxOfOrNull { it.height } ?: 14f) + cellPadV * 2
            return maxH to measured
        }

        fun drawUprightGlyph(canvas: Canvas, shape: GeomanticFigureShape, cellX: Float, cellY: Float, rowH: Float) {
            val areaH = 34f
            val areaW = 24f
            drawElementalDotGlyph(
                canvas = canvas,
                shape = shape,
                centerX = cellX + colWidth / 2f,
                topY = cellY + (rowH - areaH) / 2f,
                glyphW = areaW,
                glyphH = areaH
            )
        }

        fun renderRow(
            y: Float,
            rowH: Float,
            cells: List<MeasuredCell>,
            bgPaint: Paint?
        ) {
            val c = getCanvas()
            if (bgPaint != null) {
                c.drawRect(marginH, y, marginH + contentWidth, y + rowH, bgPaint)
            }
            cells.forEachIndexed { idx, cell ->
                val x = marginH + idx * colWidth
                c.drawRect(x, y, x + colWidth, y + rowH, borderPaint)
                when (cell) {
                    is MeasuredCell.TextCell -> {
                        c.save()
                        c.translate(x + cellPadH, y + cellPadV)
                        cell.layout.draw(c)
                        c.restore()
                    }
                    is MeasuredCell.GlyphCell -> {
                        drawUprightGlyph(c, cell.shape, x, y, rowH)
                    }
                }
            }
        }

        val (headerH, headerCells) = measureRow(table.headers, headerTextPaint, allowGlyphs = false)
        ensurePageSpace(headerH + 24f)
        var curY = startY
        if (curY + headerH > pageHeight - marginBottom) {
            curY = startFreshPage()
        }
        renderRow(curY, headerH, headerCells, headerBgPaint)
        curY += headerH

        table.rows.forEachIndexed { rowIdx, row ->
            val (rowH, rowCells) = measureRow(row, cellTextPaint, allowGlyphs = true)
            if (curY + rowH > pageHeight - marginBottom) {
                curY = startFreshPage()
                renderRow(curY, headerH, headerCells, headerBgPaint)
                curY += headerH
            }
            val bg = if (rowIdx % 2 == 1) altRowBgPaint else null
            renderRow(curY, rowH, rowCells, bg)
            curY += rowH
        }
        return curY
    }

    private fun drawElementalDotGlyph(
        canvas: Canvas,
        shape: GeomanticFigureShape,
        centerX: Float,
        topY: Float,
        glyphW: Float,
        glyphH: Float,
        uniformColor: Int? = null
    ) {
        val stepY = glyphH / 4f
        val dotRadius = minOf(glyphW * 0.145f, stepY * 0.30f).coerceAtLeast(1.8f)
        val haloRadius = dotRadius * 1.62f
        val pairOffset = (glyphW * 0.255f).coerceAtLeast(dotRadius * 1.65f)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        shape.levelsOpen.forEachIndexed { idx, isOpen ->
            val y = topY + stepY * (idx + 0.5f)
            val color = uniformColor ?: elementColorRgb(idx)
            val haloColor = withAlpha(color, 58)
            if (isOpen) {
                fillPaint.color = haloColor
                canvas.drawCircle(centerX, y, haloRadius, fillPaint)
                fillPaint.color = color
                canvas.drawCircle(centerX, y, dotRadius, fillPaint)
            } else {
                val leftX = centerX - pairOffset
                val rightX = centerX + pairOffset
                fillPaint.color = haloColor
                canvas.drawCircle(leftX, y, haloRadius, fillPaint)
                canvas.drawCircle(rightX, y, haloRadius, fillPaint)
                fillPaint.color = color
                canvas.drawCircle(leftX, y, dotRadius, fillPaint)
                canvas.drawCircle(rightX, y, dotRadius, fillPaint)
            }
        }
    }

    private fun drawDiagramBlock(
        diagram: FormattedBlock.Diagram,
        startY: Float,
        headingTf: Typeface,
        bodyTf: Typeface,
        sansTf: Typeface,
        monoTf: Typeface,
        ensurePageSpace: (Float) -> Canvas
    ): Float {
        return when (val parsed = GeomanticGlyphs.parseDiagram(diagram.lines)) {
            is ParsedGeomanticDiagram.Takht -> drawPdfTakht(parsed, startY, sansTf, ensurePageSpace)
            is ParsedGeomanticDiagram.FigureGrid -> drawPdfFigureGrid(parsed, startY, sansTf, bodyTf, ensurePageSpace)
            is ParsedGeomanticDiagram.SingleFigure -> drawPdfSingleFigure(parsed, startY, headingTf, bodyTf, ensurePageSpace)
            is ParsedGeomanticDiagram.Raw -> {
                val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = monoTf
                    textSize = 9.8f
                    color = emeraldColor
                }
                val joined = parsed.lines.joinToString("\n")
                val diagWidth = (contentWidth - 24).coerceAtLeast(100)
                val layout = buildStaticLayout(joined, paint, diagWidth, lineSpacingMult = 1.25f)
                val boxHeight = layout.height + 16f
                val neededTop = startY + boxHeight + 8f > pageHeight - marginBottom
                val c = ensurePageSpace(boxHeight + 8f)
                val topY = if (neededTop) marginTop + 8f else startY
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = parchmentTint }
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = borderRuleColor
                    strokeWidth = 0.9f
                }
                c.drawRect(marginH, topY, marginH + contentWidth, topY + boxHeight, bgPaint)
                c.drawRect(marginH, topY, marginH + contentWidth, topY + boxHeight, strokePaint)
                c.save()
                c.translate(marginH + 12f, topY + 8f)
                layout.draw(c)
                c.restore()
                topY + boxHeight
            }
        }
    }

    private fun drawPdfTakht(
        takht: ParsedGeomanticDiagram.Takht,
        startY: Float,
        sansTf: Typeface,
        ensurePageSpace: (Float) -> Canvas
    ): Float {
        val headerH = 20f
        val row1H = 54f
        val row24H = 56f
        val rowGap = 7f
        val pad = 10f
        val hasRow4 = takht.houses.any { it.houseNumber == 15 || it.houseNumber == 16 }
        val totalH = pad * 2 + headerH + row1H + rowGap + row24H + rowGap + row24H +
            (if (hasRow4) rowGap + row24H else 0f)

        val neededTop = startY + totalH > pageHeight - marginBottom
        val canvas = ensurePageSpace(totalH + 6f)
        val topY = if (neededTop) marginTop + 8f else startY

        val outerRect = RectF(marginH, topY, marginH + contentWidth, topY + totalH)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = takhtBackdropTint }
        val outerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = withAlpha(elementColorRgb(3), 100)
            strokeWidth = 1.0f
        }
        canvas.drawRoundRect(outerRect, 10f, 10f, bgPaint)
        canvas.drawRoundRect(outerRect, 10f, 10f, outerBorder)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(sansTf, Typeface.BOLD)
            textSize = 9.2f
            color = inkColor
        }
        canvas.drawText("Thème du Takht (droite → gauche)", marginH + pad, topY + pad + 10f, titlePaint)

        val houseMap = takht.houses.associateBy { it.houseNumber }
        val innerLeft = marginH + pad
        val innerW = contentWidth - pad * 2
        var curY = topY + pad + headerH

        // Tier 1: M8 .. M1 (8 equal cards, R -> L)
        val gap1 = 4f
        val cardW1 = (innerW - gap1 * 7f) / 8f
        for (idx in 0 until 8) {
            val houseNum = 8 - idx
            houseMap[houseNum]?.let { house ->
                val x = innerLeft + idx * (cardW1 + gap1)
                drawPdfTakhtHouseCard(canvas, house, x, curY, cardW1, row1H, sansTf, compact = true)
            }
        }
        curY += row1H + rowGap

        // Tier 2: M12 .. M9 (4 wider cards spanning full inner width, R -> L)
        val gap2 = 6f
        val cardW2 = (innerW - gap2 * 3f) / 4f
        for (idx in 0 until 4) {
            val houseNum = 12 - idx
            houseMap[houseNum]?.let { house ->
                val x = innerLeft + idx * (cardW2 + gap2)
                drawPdfTakhtHouseCard(canvas, house, x, curY, cardW2, row24H, sansTf, compact = false)
            }
        }
        curY += row24H + rowGap

        // Tier 3: M14, M13 (2 wide cards centered under M12..M9, R -> L)
        val gap3 = 8f
        val inset3 = innerW * 0.08f
        val cardW3 = (innerW - inset3 * 2f - gap3) / 2f
        for (idx in 0 until 2) {
            val houseNum = 14 - idx
            houseMap[houseNum]?.let { house ->
                val x = innerLeft + inset3 + idx * (cardW3 + gap3)
                drawPdfTakhtHouseCard(canvas, house, x, curY, cardW3, row24H, sansTf, compact = false)
            }
        }
        curY += row24H + rowGap

        // Tier 4 (8/4/2/2): M15 centered + M16 on right
        if (hasRow4) {
            val cardW4 = innerW * 0.235f
            houseMap[15]?.let { m15 ->
                val x15 = innerLeft + (innerW - cardW4) / 2f
                drawPdfTakhtHouseCard(canvas, m15, x15, curY, cardW4, row24H, sansTf, compact = false)
            }
            houseMap[16]?.let { m16 ->
                val x16 = innerLeft + innerW - cardW4 - innerW * 0.055f
                drawPdfTakhtHouseCard(canvas, m16, x16, curY, cardW4, row24H, sansTf, compact = false)
            }
        }

        return topY + totalH
    }

    private fun drawPdfTakhtHouseCard(
        canvas: Canvas,
        house: TakhtHouse,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        sansTf: Typeface,
        compact: Boolean
    ) {
        val restingElement = GeomanticGlyphs.restingElementForHouse(
            house.houseNumber,
            TakhtTaskinType.HURUF
        )
        val houseElemColor = elementColor(restingElement)
        val occupyingElement = house.canonicalFigure?.primaryElement ?: restingElement
        val figElemColor = elementColor(occupyingElement)

        val rect = RectF(x, y, x + w, y + h)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = composite28PercentOverCard(houseElemColor)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = withAlpha(houseElemColor, 140)
            strokeWidth = 0.85f
        }
        canvas.drawRoundRect(rect, 6f, 6f, bgPaint)
        canvas.drawRoundRect(rect, 6f, 6f, borderPaint)

        val numPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(sansTf, Typeface.BOLD)
            textSize = if (compact) 7.5f else 8.5f
            color = houseElemColor
        }
        val numText = "M${house.houseNumber}"
        val numW = numPaint.measureText(numText)
        canvas.drawText(numText, x + (w - numW) / 2f, y + 11f, numPaint)

        drawElementalDotGlyph(
            canvas = canvas,
            shape = house.shape,
            centerX = x + w / 2f,
            topY = y + 14f,
            glyphW = if (compact) 16f else 22f,
            glyphH = if (compact) 25f else 28f,
            uniformColor = figElemColor
        )

        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(sansTf, Typeface.BOLD)
            textSize = if (compact) 6.6f else 8.0f
            color = figElemColor
        }
        val maxNameChars = if (compact) 8 else 14
        val nameText = if (house.figureName.length > maxNameChars) {
            house.figureName.take(maxNameChars - 1) + "…"
        } else {
            house.figureName
        }
        val nameW = namePaint.measureText(nameText)
        canvas.drawText(nameText, x + (w - nameW) / 2f, y + h - 4.5f, namePaint)
    }

    private fun drawPdfFigureGrid(
        grid: ParsedGeomanticDiagram.FigureGrid,
        startY: Float,
        sansTf: Typeface,
        bodyTf: Typeface,
        ensurePageSpace: (Float) -> Canvas
    ): Float {
        val rows = grid.figures.chunked(4)
        val pad = 10f
        val gap = 7f
        val cardH = 68f
        val totalH = pad * 2 + rows.size * cardH + (rows.size - 1).coerceAtLeast(0) * gap

        val neededTop = startY + totalH > pageHeight - marginBottom
        val canvas = ensurePageSpace(totalH + 6f)
        val topY = if (neededTop) marginTop + 8f else startY

        val outerRect = RectF(marginH, topY, marginH + contentWidth, topY + totalH)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = takhtBackdropTint }
        val outerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = withAlpha(elementColorRgb(3), 100)
            strokeWidth = 1.0f
        }
        canvas.drawRoundRect(outerRect, 10f, 10f, bgPaint)
        canvas.drawRoundRect(outerRect, 10f, 10f, outerBorder)

        val innerLeft = marginH + pad
        val innerW = contentWidth - pad * 2
        val cardW = (innerW - gap * 3f) / 4f

        rows.forEachIndexed { rIdx, rowItems ->
            val rowY = topY + pad + rIdx * (cardH + gap)
            rowItems.forEachIndexed { cIdx, item ->
                val x = innerLeft + cIdx * (cardW + gap)
                val accent = elementColor(item.canonicalFigure?.primaryElement ?: GeomanticElement.TERRE)
                val cardRect = RectF(x, rowY, x + cardW, rowY + cardH)
                val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = composite28PercentOverCard(accent) }
                val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = withAlpha(accent, 130)
                    strokeWidth = 0.85f
                }
                canvas.drawRoundRect(cardRect, 7f, 7f, cardBg)
                canvas.drawRoundRect(cardRect, 7f, 7f, cardBorder)

                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = Typeface.create(sansTf, Typeface.BOLD)
                    textSize = 8.0f
                    color = accent
                }
                val titleText = item.rankNumber?.let { "$it. ${item.label}" } ?: item.label
                val clippedTitle = if (titleText.length > 16) titleText.take(15) + "…" else titleText
                val tw = titlePaint.measureText(clippedTitle)
                canvas.drawText(clippedTitle, x + (cardW - tw) / 2f, rowY + 12f, titlePaint)

                drawElementalDotGlyph(
                    canvas = canvas,
                    shape = item.shape,
                    centerX = x + cardW / 2f,
                    topY = rowY + 16f,
                    glyphW = 24f,
                    glyphH = 34f,
                    uniformColor = accent
                )

                val sub = item.canonicalFigure?.arabicTranslit.orEmpty()
                if (sub.isNotBlank()) {
                    val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = Typeface.create(bodyTf, Typeface.ITALIC)
                        textSize = 7.0f
                        color = mutedColor
                    }
                    val clippedSub = if (sub.length > 18) sub.take(17) + "…" else sub
                    val sw = subPaint.measureText(clippedSub)
                    canvas.drawText(clippedSub, x + (cardW - sw) / 2f, rowY + cardH - 5f, subPaint)
                }
            }
        }
        return topY + totalH
    }

    private fun drawPdfSingleFigure(
        figure: ParsedGeomanticDiagram.SingleFigure,
        startY: Float,
        headingTf: Typeface,
        bodyTf: Typeface,
        ensurePageSpace: (Float) -> Canvas
    ): Float {
        val boxH = 74f
        val neededTop = startY + boxH > pageHeight - marginBottom
        val canvas = ensurePageSpace(boxH + 6f)
        val topY = if (neededTop) marginTop + 8f else startY

        val canonical = figure.canonicalFigure
        val accent = elementColor(canonical?.primaryElement ?: GeomanticElement.TERRE)

        val rect = RectF(marginH, topY, marginH + contentWidth, topY + boxH)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = takhtCardTint }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = withAlpha(accent, 120)
            strokeWidth = 0.95f
        }
        canvas.drawRoundRect(rect, 9f, 9f, bgPaint)
        canvas.drawRoundRect(rect, 9f, 9f, borderPaint)

        val glyphBoxRect = RectF(marginH + 10f, topY + 9f, marginH + 54f, topY + boxH - 9f)
        val glyphBoxBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = takhtBackdropTint }
        canvas.drawRoundRect(glyphBoxRect, 7f, 7f, glyphBoxBg)

        drawElementalDotGlyph(
            canvas = canvas,
            shape = figure.shape,
            centerX = marginH + 32f,
            topY = topY + 13f,
            glyphW = 28f,
            glyphH = boxH - 26f
        )

        val textStartX = marginH + 68f
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(headingTf, Typeface.BOLD)
            textSize = 11.2f
            color = accent
        }
        val heading = when {
            canonical != null -> "${canonical.westAfricanName} · ${canonical.arabicTranslit}"
            !figure.headerLabel.isNullOrBlank() -> figure.headerLabel
            else -> "Figure tracée debout"
        }
        canvas.drawText(heading, textStartX, topY + 20f, titlePaint)

        val rankPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyTf
            textSize = 8.9f
            color = inkColor
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        figure.rankLines.forEachIndexed { idx, line ->
            val ry = topY + 33f + idx * 10.5f
            dotPaint.color = elementColor(line.element)
            canvas.drawCircle(textStartX + 3f, ry - 3f, 2.5f, dotPaint)
            canvas.drawText(line.annotation, textStartX + 11f, ry, rankPaint)
        }

        return topY + boxH
    }

    private fun buildStyledText(text: String): CharSequence {
        val segments = MarkdownDocumentParser.parseInlineSegments(text)
        val ssb = SpannableStringBuilder()
        for (seg in segments) {
            val start = ssb.length
            ssb.append(seg.text)
            val end = ssb.length
            when {
                seg.isBold && seg.isItalic -> ssb.setSpan(
                    StyleSpan(Typeface.BOLD_ITALIC),
                    start,
                    end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                seg.isBold -> ssb.setSpan(
                    StyleSpan(Typeface.BOLD),
                    start,
                    end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                seg.isItalic -> ssb.setSpan(
                    StyleSpan(Typeface.ITALIC),
                    start,
                    end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                seg.isCode -> ssb.setSpan(
                    TypefaceSpan("monospace"),
                    start,
                    end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }
        return ssb
    }

    private fun buildStaticLayout(
        text: CharSequence,
        paint: TextPaint,
        width: Int,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        lineSpacingMult: Float = 1.15f
    ): StaticLayout {
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(alignment)
            .setLineSpacing(0f, lineSpacingMult)
            .setIncludePad(false)
            .build()
    }

    private sealed interface MeasuredCell {
        val height: Float

        data class TextCell(val layout: StaticLayout) : MeasuredCell {
            override val height: Float get() = layout.height.toFloat()
        }

        data class GlyphCell(val shape: GeomanticFigureShape) : MeasuredCell {
            override val height: Float = 36f
        }
    }
}
