package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.format.CanonicalGeomanticFigure
import com.example.data.format.GeomanticElement
import com.example.data.format.GeomanticFigureShape
import com.example.data.format.GeomanticGlyphs
import com.example.data.format.ParsedGeomanticDiagram
import com.example.data.format.TakhtHouse
import com.example.data.format.TakhtTaskinType
import com.example.ui.theme.DisplaySerifFamily
import com.example.ui.theme.ManuscriptSerifFamily
import com.example.ui.theme.UiSansFamily

private data class ElementColorPalette(
    val feu: Color,
    val air: Color,
    val eau: Color,
    val terre: Color,
    val outerParchmentBg: Color,
    val cardBg: Color,
    val cardMutedText: Color
) {
    fun colorFor(element: GeomanticElement): Color = when (element) {
        GeomanticElement.FEU -> feu
        GeomanticElement.AIR -> air
        GeomanticElement.EAU -> eau
        GeomanticElement.TERRE -> terre
    }

    fun colorForLevel(index: Int): Color = when (index) {
        0 -> feu
        1 -> air
        2 -> eau
        else -> terre
    }
}

@Composable
private fun rememberElementColorPalette(): ElementColorPalette {
    val surface = MaterialTheme.colorScheme.surface
    val isDark = surface.luminance() < 0.35f
    val surfaceLow = MaterialTheme.colorScheme.surfaceContainerLow
    val onSurfaceVar = MaterialTheme.colorScheme.onSurfaceVariant

    return remember(isDark, surface, surfaceLow, onSurfaceVar) {
        if (isDark) {
            ElementColorPalette(
                feu = Color(0xFFFF8C38),   // Orange vif
                air = Color(0xFF4EC287),   // Vert émeraude
                eau = Color(0xFF5FA3FF),   // Bleu saphir
                terre = Color(0xFFD1965A), // Marron ocre
                outerParchmentBg = surfaceLow,
                cardBg = surface,
                cardMutedText = onSurfaceVar
            )
        } else {
            ElementColorPalette(
                feu = Color(0xFFDE5700),   // Orange (Feu)
                air = Color(0xFF1D7A4C),   // Vert (Air)
                eau = Color(0xFF1D5FD1),   // Bleu (Eau)
                terre = Color(0xFF8A521C), // Marron / Terre
                outerParchmentBg = Color(0xFFF3EBD9),
                cardBg = Color(0xFFFAF6EC),
                cardMutedText = Color(0xFF5F5142)
            )
        }
    }
}

/**
 * Draws an upright 4-rank geomantic figure using realistic glowing dot pairs
 * (1 centered dot = open/odd; 2 side-by-side dots = closed/even).
 * When [uniformColor] is specified (inside Takht houses), all 4 ranks adopt the
 * visiting figure's elemental color (e.g. Orange for a Feu figure occupying an Eau house).
 */
@Composable
fun GeomanticFigureDotGlyph(
    shape: GeomanticFigureShape,
    modifier: Modifier = Modifier,
    width: Dp = 32.dp,
    height: Dp = 46.dp,
    uniformColor: Color? = null
) {
    val palette = rememberElementColorPalette()
    val description = remember(shape) {
        val canonicalName = GeomanticGlyphs.findCanonicalFigure(shape)?.westAfricanName
        val levelsDesc = shape.levelsOpen.mapIndexed { idx, open ->
            val elem = GeomanticElement.entries[idx].frenchLabel
            val count = if (open) "1 point" else "2 points"
            "$elem $count"
        }.joinToString(", ")
        if (canonicalName != null) {
            "Figure géomantique $canonicalName ($levelsDesc)"
        } else {
            "Figure géomantique verticale ($levelsDesc)"
        }
    }

    Canvas(
        modifier = modifier
            .size(width = width, height = height)
            .semantics { contentDescription = description }
    ) {
        val centerX = size.width / 2f
        val stepY = size.height / 4f
        val dotRadius = (minOf(size.width * 0.135f, stepY * 0.30f)).coerceAtLeast(2.3f)
        val haloRadius = dotRadius * 1.62f
        val pairOffset = (size.width * 0.255f).coerceAtLeast(dotRadius * 1.65f)

        shape.levelsOpen.forEachIndexed { index, isOpen ->
            val y = stepY * (index + 0.5f)
            val dotColor = uniformColor ?: palette.colorForLevel(index)
            val haloColor = dotColor.copy(alpha = 0.22f)

            if (isOpen) {
                drawCircle(color = haloColor, radius = haloRadius, center = Offset(centerX, y))
                drawCircle(color = dotColor, radius = dotRadius, center = Offset(centerX, y))
            } else {
                val leftX = centerX - pairOffset
                val rightX = centerX + pairOffset
                drawCircle(color = haloColor, radius = haloRadius, center = Offset(leftX, y))
                drawCircle(color = haloColor, radius = haloRadius, center = Offset(rightX, y))
                drawCircle(color = dotColor, radius = dotRadius, center = Offset(leftX, y))
                drawCircle(color = dotColor, radius = dotRadius, center = Offset(rightX, y))
            }
        }
    }
}

@Composable
fun TakhtPyramidView(
    takht: ParsedGeomanticDiagram.Takht,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val palette = rememberElementColorPalette()
    val houseMap = remember(takht) { takht.houses.associateBy { it.houseNumber } }
    var activeTaskin by remember { mutableStateOf(TakhtTaskinType.HURUF) }
    var selectedHouse by remember { mutableStateOf<TakhtHouse?>(null) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("takht_pyramid_card"),
        color = palette.outerParchmentBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.terre.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.GridView,
                        contentDescription = null,
                        tint = palette.terre,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Thème du Takht (droite → gauche)",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = UiSansFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = (12.5f * scale.coerceAtMost(1.2f)).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "${takht.houses.size} maisons",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = UiSansFamily),
                    color = palette.cardMutedText
                )
            }

            // Taskin selector so resting house elements reflect the chosen Taskin
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TakhtTaskinType.entries.forEach { taskin ->
                    val selected = taskin == activeTaskin
                    Surface(
                        color = if (selected) palette.cardBg else palette.cardBg.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            width = if (selected) 1.2.dp else 0.8.dp,
                            color = if (selected) palette.terre else palette.terre.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { activeTaskin = taskin }
                            .testTag("taskin_selector_${taskin.name.lowercase()}")
                    ) {
                        Text(
                            text = taskin.labelFr,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = UiSansFamily,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 10.sp
                            ),
                            color = if (selected) MaterialTheme.colorScheme.primary else palette.cardMutedText,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Tier 1: M8 .. M1 (8 equal cards, Right -> Left, full width)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (num in 8 downTo 1) {
                    val house = houseMap[num]
                    if (house != null) {
                        TakhtHouseCard(
                            house = house,
                            activeTaskin = activeTaskin,
                            compact = true,
                            scale = scale,
                            onClick = { selectedHouse = house },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // Tier 2: M12 .. M9 (4 equal wider cards spanning full width under pairs M8..M1, Right -> Left)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (num in 12 downTo 9) {
                    val house = houseMap[num]
                    if (house != null) {
                        TakhtHouseCard(
                            house = house,
                            activeTaskin = activeTaskin,
                            compact = false,
                            scale = scale,
                            onClick = { selectedHouse = house },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // Tier 3: M14, M13 (2 wide cards centered under M12..M9, Right -> Left)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Spacer(modifier = Modifier.weight(0.08f))
                for (num in 14 downTo 13) {
                    val house = houseMap[num]
                    if (house != null) {
                        TakhtHouseCard(
                            house = house,
                            activeTaskin = activeTaskin,
                            compact = false,
                            scale = scale,
                            onClick = { selectedHouse = house },
                            modifier = Modifier.weight(0.42f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(0.42f))
                    }
                }
                Spacer(modifier = Modifier.weight(0.08f))
            }

            // Tier 4 (8/4/2/2): M15 centered + M16 aligned on the right
            val m15 = houseMap[15]
            val m16 = houseMap[16]
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.weight(0.3825f))
                if (m15 != null) {
                    TakhtHouseCard(
                        house = m15,
                        activeTaskin = activeTaskin,
                        compact = false,
                        scale = scale,
                        onClick = { selectedHouse = m15 },
                        modifier = Modifier.weight(0.235f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(0.235f))
                }
                Spacer(modifier = Modifier.weight(0.0925f))
                if (m16 != null) {
                    TakhtHouseCard(
                        house = m16,
                        activeTaskin = activeTaskin,
                        compact = false,
                        scale = scale,
                        onClick = { selectedHouse = m16 },
                        modifier = Modifier.weight(0.235f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(0.235f))
                }
                Spacer(modifier = Modifier.weight(0.055f))
            }

            // Elemental color legend
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, start = 4.dp, end = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Fond 28% : maison au repos • Figure : occupant",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = UiSansFamily,
                        fontSize = 9.sp
                    ),
                    color = palette.cardMutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GeomanticElement.entries.forEach { elem ->
                        val elemColor = palette.colorFor(elem)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(elemColor)
                            )
                            Text(
                                text = elem.frenchLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = UiSansFamily,
                                    fontSize = 9.sp
                                ),
                                color = palette.cardMutedText
                            )
                        }
                    }
                }
            }
        }
    }

    selectedHouse?.let { house ->
        GeomanticFigureDetailDialog(
            title = "Maison ${house.houseNumber} (${houseCategoryLabel(house.houseNumber)})",
            figureName = house.figureName,
            shape = house.shape,
            canonical = house.canonicalFigure,
            restingInfo = house.houseNumber to activeTaskin,
            onDismiss = { selectedHouse = null }
        )
    }
}

@Composable
private fun TakhtHouseCard(
    house: TakhtHouse,
    activeTaskin: TakhtTaskinType,
    compact: Boolean,
    scale: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberElementColorPalette()
    val restingElement = remember(house.houseNumber, activeTaskin) {
        GeomanticGlyphs.restingElementForHouse(house.houseNumber, activeTaskin)
    }
    val houseElementColor = palette.colorFor(restingElement)
    // Exact 28% transparency of the resting house element composited over card parchment surface
    val houseBgColor = houseElementColor.copy(alpha = 0.28f).compositeOver(palette.cardBg)

    val occupyingElement = house.canonicalFigure?.primaryElement ?: restingElement
    val occupyingFigureColor = palette.colorFor(occupyingElement)

    val glyphW = if (compact) 22.dp else 28.dp
    val glyphH = if (compact) 36.dp else 42.dp
    val labelSize = if (compact) 9.sp else 11.sp
    val nameSize = if (compact) 8.2.sp else (10.5f * scale.coerceIn(0.95f, 1.15f)).sp

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .testTag("takht_house_M${house.houseNumber}"),
        color = houseBgColor,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, houseElementColor.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 2.dp else 6.dp, vertical = if (compact) 5.dp else 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp)
        ) {
            Text(
                text = "M${house.houseNumber}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = UiSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = labelSize
                ),
                color = houseElementColor,
                maxLines = 1
            )
            GeomanticFigureDotGlyph(
                shape = house.shape,
                width = glyphW,
                height = glyphH,
                uniformColor = occupyingFigureColor
            )
            Text(
                text = house.figureName,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = UiSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = nameSize
                ),
                color = occupyingFigureColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun GeomanticFigureGridView(
    grid: ParsedGeomanticDiagram.FigureGrid,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val palette = rememberElementColorPalette()
    var selectedFigure by remember { mutableStateOf<com.example.data.format.LabeledGeomanticFigure?>(null) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("geomantic_figure_grid_card"),
        color = palette.outerParchmentBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.terre.copy(alpha = 0.32f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            grid.figures.chunked(4).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowItems.forEach { item ->
                        val elem = item.canonicalFigure?.primaryElement ?: GeomanticElement.TERRE
                        val accent = palette.colorFor(elem)
                        val cardBg = accent.copy(alpha = 0.28f).compositeOver(palette.cardBg)
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedFigure = item }
                                .testTag("grid_figure_${item.rankNumber ?: item.label}"),
                            color = cardBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.50f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = item.rankNumber?.let { "$it. ${item.label}" } ?: item.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = UiSansFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = (10f * scale.coerceIn(0.95f, 1.15f)).sp
                                    ),
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                GeomanticFigureDotGlyph(
                                    shape = item.shape,
                                    width = 30.dp,
                                    height = 46.dp,
                                    uniformColor = accent
                                )
                                val arabic = item.canonicalFigure?.arabicTranslit
                                if (!arabic.isNullOrBlank()) {
                                    Text(
                                        text = arabic,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = ManuscriptSerifFamily,
                                            fontSize = 9.sp
                                        ),
                                        color = palette.cardMutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                    repeat(4 - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    selectedFigure?.let { item ->
        GeomanticFigureDetailDialog(
            title = item.rankNumber?.let { "Figure n°$it" } ?: "Figure géomantique",
            figureName = item.label,
            shape = item.shape,
            canonical = item.canonicalFigure,
            restingInfo = null,
            onDismiss = { selectedFigure = null }
        )
    }
}

@Composable
fun SingleGeomanticFigureCardView(
    diagram: ParsedGeomanticDiagram.SingleFigure,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val palette = rememberElementColorPalette()
    val canonical = diagram.canonicalFigure
    val accent = palette.colorFor(canonical?.primaryElement ?: GeomanticElement.TERRE)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("single_geomantic_figure_card"),
        color = palette.cardBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.28f).compositeOver(palette.cardBg))
                    .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                GeomanticFigureDotGlyph(
                    shape = diagram.shape,
                    width = (36f * scale.coerceIn(0.95f, 1.2f)).dp,
                    height = (62f * scale.coerceIn(0.95f, 1.2f)).dp,
                    uniformColor = accent
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val heading = when {
                    canonical != null -> "${canonical.westAfricanName} · ${canonical.arabicTranslit} (${canonical.arabicScript})"
                    !diagram.headerLabel.isNullOrBlank() -> diagram.headerLabel
                    else -> "Figure tracée debout"
                }
                Text(
                    text = heading,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = DisplaySerifFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (14.5f * scale.coerceIn(0.95f, 1.2f)).sp
                    ),
                    color = accent
                )

                diagram.rankLines.forEach { rankLine ->
                    val elemColor = palette.colorFor(rankLine.element)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(elemColor)
                        )
                        Text(
                            text = rankLine.annotation,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = ManuscriptSerifFamily,
                                fontSize = (13f * scale.coerceIn(0.95f, 1.2f)).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GeomanticFigureDetailDialog(
    title: String,
    figureName: String,
    shape: GeomanticFigureShape,
    canonical: CanonicalGeomanticFigure?,
    restingInfo: Pair<Int, TakhtTaskinType>?,
    onDismiss: () -> Unit
) {
    val palette = rememberElementColorPalette()
    val figElement = canonical?.primaryElement ?: GeomanticElement.TERRE
    val figColor = palette.colorFor(figElement)
    val restingElement = restingInfo?.let { (h, t) -> GeomanticGlyphs.restingElementForHouse(h, t) }
    val restingFig = restingInfo?.let { (h, t) -> GeomanticGlyphs.restingFigureForHouse(h, t) }
    val boxBg = if (restingElement != null) {
        palette.colorFor(restingElement).copy(alpha = 0.28f).compositeOver(palette.cardBg)
    } else {
        figColor.copy(alpha = 0.28f).compositeOver(palette.cardBg)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.cardMutedText
                )
                Text(
                    text = if (canonical != null) {
                        "$figureName · ${canonical.arabicTranslit}"
                    } else {
                        figureName
                    },
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = DisplaySerifFamily),
                    color = figColor
                )
                if (canonical != null) {
                    Text(
                        text = canonical.arabicScript,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (restingInfo != null && restingElement != null) {
                    val restingColor = palette.colorFor(restingElement)
                    Surface(
                        color = boxBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, restingColor.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Maison au repos (${restingInfo.second.labelFr}) : ${restingElement.frenchLabel}" +
                                    (restingFig?.let { " — ${it.westAfricanName}" } ?: ""),
                                style = MaterialTheme.typography.labelMedium,
                                color = restingColor,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Figure occupante actuelle : $figureName (${figElement.frenchLabel})",
                                style = MaterialTheme.typography.labelMedium,
                                color = figColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Surface(
                        color = boxBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, figColor.copy(alpha = 0.45f))
                    ) {
                        Box(modifier = Modifier.padding(14.dp)) {
                            GeomanticFigureDotGlyph(
                                shape = shape,
                                width = 42.dp,
                                height = 72.dp,
                                uniformColor = figColor
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        shape.levelsOpen.forEachIndexed { idx, isOpen ->
                            val elem = GeomanticElement.entries[idx]
                            val elemColor = palette.colorFor(elem)
                            val stateWord = when (elem) {
                                GeomanticElement.EAU, GeomanticElement.TERRE -> if (isOpen) "ouverte" else "fermée"
                                GeomanticElement.FEU, GeomanticElement.AIR -> if (isOpen) "ouvert" else "fermé"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(elemColor)
                                )
                                Text(
                                    text = "${elem.frenchLabel} : $stateWord (${if (isOpen) "1 point" else "2 points"})",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ManuscriptSerifFamily)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Somme des points : ${shape.totalDots}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.cardMutedText
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer")
            }
        }
    )
}

private fun houseCategoryLabel(houseNumber: Int): String = when (houseNumber) {
    in 1..4 -> "Mère"
    in 5..8 -> "Fille"
    in 9..12 -> "Nièce"
    13, 14 -> "Témoin"
    15 -> "Juge"
    16 -> "Issue / Bilan"
    else -> "Maison"
}
