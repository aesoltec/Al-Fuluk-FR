package com.example.data.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.StyleSpan
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.format.FormattedBlock
import com.example.data.format.MarkdownDocumentParser
import com.example.data.local.TranslatedPageEntity
import com.example.data.model.PdfExportStyle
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
    val style: PdfExportStyle = PdfExportStyle.CLASSIC_SERIF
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
    private val tableHeaderTint = Color.rgb(235, 227, 210)
    private val borderRuleColor = Color.rgb(206, 196, 174)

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
            var canvas: Canvas? = null
            var cursorY = marginTop

            fun startNewContentPage(origPageHint: Int) {
                activePage?.let { pdf.finishPage(it) }
                currentPdfPageNum++
                val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPdfPageNum).create()
                val page = pdf.startPage(info)
                activePage = page
                canvas = page.canvas
                drawRunningHeaderAndFooter(
                    canvas = page.canvas,
                    docTitle = options.documentTitle,
                    pdfPageNumber = currentPdfPageNum,
                    origPageHint = origPageHint,
                    includeOrigMarker = options.includeOriginalPageMarkers,
                    sansTf = sansTf
                )
                cursorY = marginTop + 8f
            }

            fun ensureSpace(neededHeight: Float, origPageHint: Int) {
                if (canvas == null || cursorY + neededHeight > pageHeight - marginBottom) {
                    startNewContentPage(origPageHint)
                }
            }

            val sortedPages = options.pages.sortedBy { it.pageNumber }
            sortedPages.forEachIndexed { pageIdx, entity ->
                if (canvas == null) {
                    startNewContentPage(entity.pageNumber)
                } else if (pageIdx > 0) {
                    // Add visual section break or start fresh page if near bottom
                    if (cursorY > pageHeight - marginBottom - 140f) {
                        startNewContentPage(entity.pageNumber)
                    } else {
                        cursorY += 14f
                    }
                }

                if (options.includeOriginalPageMarkers) {
                    ensureSpace(34f, entity.pageNumber)
                    drawSourcePageBadge(canvas!!, entity.pageNumber, entity.frenchTitle, sansTf, cursorY)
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
                                buildStyledText(block.text, paint.typeface),
                                paint,
                                contentWidth
                            )
                            val extraKeepWithNext = if (blockIdx + 1 < blocks.size) 36f else 0f
                            ensureSpace(layout.height + 18f + extraKeepWithNext, entity.pageNumber)

                            cursorY += if (block.level == 1) 8f else 5f
                            canvas!!.save()
                            canvas!!.translate(marginH, cursorY)
                            layout.draw(canvas!!)
                            canvas!!.restore()
                            cursorY += layout.height.toFloat()

                            if (block.level == 1) {
                                cursorY += 4f
                                val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    this.color = goldColor
                                    strokeWidth = 1.4f
                                }
                                canvas!!.drawLine(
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
                                buildStyledText(block.text, bodyTf),
                                paint,
                                contentWidth,
                                lineSpacingMult = 1.32f
                            )
                            ensureSpace(layout.height + 10f, entity.pageNumber)
                            canvas!!.save()
                            canvas!!.translate(marginH, cursorY)
                            layout.draw(canvas!!)
                            canvas!!.restore()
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
                                buildStyledText(joined, paint.typeface),
                                paint,
                                quoteWidth,
                                lineSpacingMult = 1.32f
                            )
                            val boxHeight = layout.height + 16f
                            ensureSpace(boxHeight + 8f, entity.pageNumber)

                            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = parchmentTint }
                            canvas!!.drawRect(
                                marginH,
                                cursorY,
                                marginH + contentWidth,
                                cursorY + boxHeight,
                                bgPaint
                            )
                            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = goldColor }
                            canvas!!.drawRect(
                                marginH,
                                cursorY,
                                marginH + 3.5f,
                                cursorY + boxHeight,
                                barPaint
                            )
                            canvas!!.save()
                            canvas!!.translate(marginH + 14f, cursorY + 8f)
                            layout.draw(canvas!!)
                            canvas!!.restore()
                            cursorY += boxHeight + 9f
                        }

                        is FormattedBlock.Diagram -> {
                            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                typeface = monoTf
                                textSize = 9.8f
                                color = emeraldColor
                            }
                            val joined = block.lines.joinToString("\n")
                            val diagWidth = (contentWidth - 24).coerceAtLeast(100)
                            val layout = buildStaticLayout(joined, paint, diagWidth, lineSpacingMult = 1.25f)
                            val boxHeight = layout.height + 16f
                            ensureSpace(boxHeight + 8f, entity.pageNumber)

                            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = parchmentTint }
                            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                style = Paint.Style.STROKE
                                color = borderRuleColor
                                strokeWidth = 0.9f
                            }
                            canvas!!.drawRect(
                                marginH,
                                cursorY,
                                marginH + contentWidth,
                                cursorY + boxHeight,
                                bgPaint
                            )
                            canvas!!.drawRect(
                                marginH,
                                cursorY,
                                marginH + contentWidth,
                                cursorY + boxHeight,
                                strokePaint
                            )
                            canvas!!.save()
                            canvas!!.translate(marginH + 12f, cursorY + 8f)
                            layout.draw(canvas!!)
                            canvas!!.restore()
                            cursorY += boxHeight + 9f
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
                                buildStyledText(block.text, bodyTf),
                                textPaint,
                                itemWidth,
                                lineSpacingMult = 1.28f
                            )
                            ensureSpace(layout.height + 6f, entity.pageNumber)
                            canvas!!.drawText(block.marker, marginH + 2f, cursorY + 11f, markerPaint)
                            canvas!!.save()
                            canvas!!.translate(marginH + 18f, cursorY)
                            layout.draw(canvas!!)
                            canvas!!.restore()
                            cursorY += layout.height + 5f
                        }

                        is FormattedBlock.Table -> {
                            cursorY = drawTable(
                                table = block,
                                startY = cursorY,
                                origPageHint = entity.pageNumber,
                                headerTf = sansTf,
                                cellTf = bodyTf,
                                getCanvas = { canvas!! },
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
                            ensureSpace(14f, entity.pageNumber)
                            val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = borderRuleColor
                                strokeWidth = 0.8f
                            }
                            canvas!!.drawLine(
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
        val label = "TRADUCTION FRANÇAISE INTÉGRALE"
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

        val metaY = pageHeight - 210f
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = parchmentTint }
        canvas.drawRect(88f, metaY, pageWidth - 88f, metaY + 96f, boxPaint)
        canvas.drawRect(88f, metaY, pageWidth - 88f, metaY + 96f, innerBorder)

        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = sansTf
            textSize = 10.5f
            color = inkColor
        }
        val metaText = buildString {
            appendLine("Pages originales incluses : $minPage à $maxPage (${options.pages.size} page(s) traduite(s))")
            appendLine("Mise en forme : titres, vers, tableaux et schémas géomantiques préservés")
            append("Édité le $dateStr via Al-Fuluk FR")
        }
        val metaLayout = buildStaticLayout(
            metaText,
            metaPaint,
            (pageWidth - 208),
            alignment = Layout.Alignment.ALIGN_CENTER,
            lineSpacingMult = 1.4f
        )
        canvas.save()
        canvas.translate(104f, metaY + 20f)
        metaLayout.draw(canvas)
        canvas.restore()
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
        origPageHint: Int,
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

        fun measureRow(cells: List<String>, paint: TextPaint): Pair<Float, List<StaticLayout>> {
            val innerW = (colWidth - cellPadH * 2).toInt().coerceAtLeast(24)
            val layouts = cells.map { cell ->
                buildStaticLayout(buildStyledText(cell, paint.typeface), paint, innerW, lineSpacingMult = 1.2f)
            }
            val maxH = (layouts.maxOfOrNull { it.height } ?: 14) + cellPadV * 2
            return maxH to layouts
        }

        fun renderRow(
            y: Float,
            rowH: Float,
            layouts: List<StaticLayout>,
            bgPaint: Paint?
        ) {
            val c = getCanvas()
            if (bgPaint != null) {
                c.drawRect(marginH, y, marginH + contentWidth, y + rowH, bgPaint)
            }
            layouts.forEachIndexed { idx, layout ->
                val x = marginH + idx * colWidth
                c.drawRect(x, y, x + colWidth, y + rowH, borderPaint)
                c.save()
                c.translate(x + cellPadH, y + cellPadV)
                layout.draw(c)
                c.restore()
            }
        }

        val (headerH, headerLayouts) = measureRow(table.headers, headerTextPaint)
        ensurePageSpace(headerH + 24f)
        var curY = startY
        if (curY + headerH > pageHeight - marginBottom) {
            curY = startFreshPage()
        }
        renderRow(curY, headerH, headerLayouts, headerBgPaint)
        curY += headerH

        table.rows.forEachIndexed { rowIdx, row ->
            val (rowH, rowLayouts) = measureRow(row, cellTextPaint)
            if (curY + rowH > pageHeight - marginBottom) {
                curY = startFreshPage()
                renderRow(curY, headerH, headerLayouts, headerBgPaint)
                curY += headerH
            }
            val bg = if (rowIdx % 2 == 1) altRowBgPaint else null
            renderRow(curY, rowH, rowLayouts, bg)
            curY += rowH
        }
        return curY
    }

    private fun buildStyledText(text: String, baseTypeface: Typeface): CharSequence {
        val segments = MarkdownDocumentParser.parseInlineSegments(text)
        val ssb = SpannableStringBuilder()
        for (seg in segments) {
            val start = ssb.length
            ssb.append(seg.text)
            val end = ssb.length
            if (seg.isBold) {
                ssb.setSpan(StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else if (seg.isItalic) {
                ssb.setSpan(StyleSpan(Typeface.ITALIC), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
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
}
