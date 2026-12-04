package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.format.FormattedBlock
import com.example.data.format.GeomanticGlyphs
import com.example.data.format.MarkdownDocumentParser
import com.example.data.format.ParsedGeomanticDiagram
import com.example.ui.theme.DisplaySerifFamily
import com.example.ui.theme.ManuscriptSerifFamily
import com.example.ui.theme.MonoGlyphFamily
import com.example.ui.theme.UiSansFamily

@Composable
fun FormattedFrenchContent(
    markdown: String,
    modifier: Modifier = Modifier,
    fontScale: Float = 1.0f
) {
    val blocks = remember(markdown) { MarkdownDocumentParser.parse(markdown) }
    val scale = fontScale.coerceIn(0.85f, 1.45f)

    SelectionContainer(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            blocks.forEach { block ->
                when (block) {
                    is FormattedBlock.Heading -> HeadingView(block, scale)
                    is FormattedBlock.Paragraph -> ParagraphView(block, scale)
                    is FormattedBlock.Quote -> QuoteView(block, scale)
                    is FormattedBlock.Diagram -> DiagramView(block, scale)
                    is FormattedBlock.ListItem -> ListItemView(block, scale)
                    is FormattedBlock.Table -> TableView(block, scale)
                    FormattedBlock.Divider -> {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeadingView(block: FormattedBlock.Heading, scale: Float) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = if (block.level == 1) 6.dp else 4.dp)) {
        val style = when (block.level) {
            1 -> MaterialTheme.typography.headlineSmall.copy(
                fontFamily = DisplaySerifFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (20f * scale).sp,
                lineHeight = (28f * scale).sp,
                color = MaterialTheme.colorScheme.primary
            )
            2 -> MaterialTheme.typography.titleLarge.copy(
                fontFamily = DisplaySerifFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = (18.5f * scale).sp,
                lineHeight = (25f * scale).sp,
                color = MaterialTheme.colorScheme.tertiary
            )
            else -> MaterialTheme.typography.titleMedium.copy(
                fontFamily = UiSansFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (16f * scale).sp,
                lineHeight = (22f * scale).sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = rememberInlineAnnotatedString(block.text),
            style = style
        )
        if (block.level == 1) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(2.dp)
                    .background(MaterialTheme.colorScheme.secondary)
            )
        }
    }
}

@Composable
private fun ParagraphView(block: FormattedBlock.Paragraph, scale: Float) {
    Text(
        text = rememberInlineAnnotatedString(block.text),
        style = MaterialTheme.typography.bodyLarge.copy(
            fontFamily = ManuscriptSerifFamily,
            fontSize = (16f * scale).sp,
            lineHeight = (25f * scale).sp
        ),
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun QuoteView(block: FormattedBlock.Quote, scale: Float) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.secondary)
            )
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                block.lines.forEach { line ->
                    Text(
                        text = rememberInlineAnnotatedString(line),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = ManuscriptSerifFamily,
                            fontStyle = FontStyle.Italic,
                            fontSize = (15.5f * scale).sp,
                            lineHeight = (24f * scale).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagramView(block: FormattedBlock.Diagram, scale: Float) {
    val parsed = remember(block.lines) { GeomanticGlyphs.parseDiagram(block.lines) }
    when (parsed) {
        is ParsedGeomanticDiagram.Takht -> TakhtPyramidView(takht = parsed, scale = scale)
        is ParsedGeomanticDiagram.FigureGrid -> GeomanticFigureGridView(grid = parsed, scale = scale)
        is ParsedGeomanticDiagram.SingleFigure -> SingleGeomanticFigureCardView(diagram = parsed, scale = scale)
        is ParsedGeomanticDiagram.Raw -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(14.dp)
                ) {
                    Text(
                        text = parsed.lines.joinToString("\n"),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = MonoGlyphFamily,
                            fontSize = (14f * scale).sp,
                            lineHeight = (20f * scale).sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun ListItemView(block: FormattedBlock.ListItem, scale: Float) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = block.marker,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = UiSansFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (15.5f * scale).sp,
                lineHeight = (24f * scale).sp
            ),
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = rememberInlineAnnotatedString(block.text),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = ManuscriptSerifFamily,
                fontSize = (16f * scale).sp,
                lineHeight = (24f * scale).sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TableView(block: FormattedBlock.Table, scale: Float) {
    val colCount = block.headers.size.coerceAtLeast(1)
    val baseWidth = if (colCount <= 3) 145f else 125f
    val colWidth = (baseWidth * scale.coerceAtLeast(1f)).dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .height(IntrinsicSize.Min)
        ) {
            block.headers.forEachIndexed { idx, header ->
                Box(
                    modifier = Modifier
                        .width(colWidth)
                        .fillMaxHeight()
                        .padding(10.dp)
                ) {
                    Text(
                        text = rememberInlineAnnotatedString(header),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = UiSansFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = (13.5f * scale).sp,
                            lineHeight = (19f * scale).sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (idx < block.headers.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                }
            }
        }

        block.rows.forEachIndexed { rowIdx, row ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val rowBg = if (rowIdx % 2 == 1) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surface
            }
            Row(
                modifier = Modifier
                    .background(rowBg)
                    .height(IntrinsicSize.Min)
            ) {
                row.forEachIndexed { idx, cell ->
                    val geomanticShape = GeomanticGlyphs.parseCellToken(cell)
                    Box(
                        modifier = Modifier
                            .width(colWidth)
                            .fillMaxHeight()
                            .padding(10.dp),
                        contentAlignment = if (geomanticShape != null) {
                            Alignment.Center
                        } else {
                            Alignment.CenterStart
                        }
                    ) {
                        if (geomanticShape != null) {
                            GeomanticFigureDotGlyph(
                                shape = geomanticShape,
                                width = (32f * scale).dp,
                                height = (48f * scale).dp
                            )
                        } else {
                            Text(
                                text = rememberInlineAnnotatedString(cell),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = ManuscriptSerifFamily,
                                    fontSize = (14f * scale).sp,
                                    lineHeight = (20f * scale).sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    if (idx < row.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberInlineAnnotatedString(text: String): AnnotatedString {
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHigh
    return remember(text, codeBg) {
        val segments = MarkdownDocumentParser.parseInlineSegments(text)
        buildAnnotatedString {
            segments.forEach { seg ->
                when {
                    seg.isBold && seg.isItalic -> withStyle(
                        SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)
                    ) {
                        append(seg.text)
                    }
                    seg.isBold -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(seg.text)
                    }
                    seg.isItalic -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(seg.text)
                    }
                    seg.isCode -> withStyle(
                        SpanStyle(
                            fontFamily = MonoGlyphFamily,
                            background = codeBg
                        )
                    ) {
                        append(seg.text)
                    }
                    else -> append(seg.text)
                }
            }
        }
    }
}
