package com.example.data.model

import kotlin.math.roundToInt

data class ChapterReadingProgress(
    val chapterTitle: String,
    val currentPageInChapter: Int,
    val totalPagesInChapter: Int,
    val startPage: Int,
    val endPage: Int,
    val intraPageFraction: Float,
    val chapterFraction: Float,
    val percentageInt: Int
)

fun calculateChapterScrollProgress(
    currentPage: Int,
    totalDocumentPages: Int,
    currentSection: BookSection?,
    documentTitle: String,
    scrollValue: Int,
    scrollMaxValue: Int,
    hasScrollableText: Boolean,
    isOriginalOnlyMode: Boolean = false
): ChapterReadingProgress {
    val start = (currentSection?.startPdfPage ?: 1).coerceAtLeast(1)
    val safeDocTotal = totalDocumentPages.coerceAtLeast(1)
    val end = (currentSection?.endPdfPage ?: safeDocTotal).coerceAtLeast(start)
    val totalInChapter = (end - start + 1).coerceAtLeast(1)
    val pageIndexInChapter = (currentPage - start).coerceIn(0, totalInChapter - 1)

    val intraPageFraction = when {
        hasScrollableText && scrollMaxValue > 0 && scrollMaxValue < Int.MAX_VALUE -> {
            (scrollValue.toFloat() / scrollMaxValue.toFloat()).coerceIn(0f, 1f)
        }
        hasScrollableText && scrollMaxValue == 0 -> 1f
        isOriginalOnlyMode -> 1f
        else -> 0f
    }

    val chapterFraction = ((pageIndexInChapter + intraPageFraction) / totalInChapter.toFloat())
        .coerceIn(0f, 1f)

    return ChapterReadingProgress(
        chapterTitle = currentSection?.titleFr ?: documentTitle,
        currentPageInChapter = pageIndexInChapter + 1,
        totalPagesInChapter = totalInChapter,
        startPage = start,
        endPage = end,
        intraPageFraction = intraPageFraction,
        chapterFraction = chapterFraction,
        percentageInt = (chapterFraction * 100f).roundToInt().coerceIn(0, 100)
    )
}
