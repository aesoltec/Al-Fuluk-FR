package com.example.data.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.LruCache
import com.example.data.model.ActiveDocument
import com.example.data.model.TreatiseCatalog
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class PdfDocumentManager(private val context: Context) {

    private val renderMutex = Mutex()

    private val bitmapCache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private fun pdfDir(): File = File(context.filesDir, "pdfs").apply { mkdirs() }

    suspend fun openBundledTreatise(): ActiveDocument = withContext(Dispatchers.IO) {
        val targetFile = File(pdfDir(), TreatiseCatalog.BUNDLED_ASSET_NAME)
        if (!targetFile.exists() || targetFile.length() == 0L) {
            context.assets.open(TreatiseCatalog.BUNDLED_ASSET_NAME).use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            }
        }
        val pageCount = countPages(targetFile)
        ActiveDocument(
            id = TreatiseCatalog.BUNDLED_DOC_ID,
            title = TreatiseCatalog.BUNDLED_TITLE,
            subtitle = TreatiseCatalog.BUNDLED_SUBTITLE,
            localFilePath = targetFile.absolutePath,
            pageCount = pageCount,
            isBundledTreatise = true
        )
    }

    suspend fun importExternalPdf(uri: Uri): ActiveDocument = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(uri)
        val docId = "ext_" + sha256Short(uri.toString() + "_" + displayName)
        val targetFile = File(pdfDir(), "$docId.pdf")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(targetFile).use { output ->
                input.copyTo(output)
            }
        } ?: error("Impossible d’ouvrir le fichier PDF sélectionné.")

        val pageCount = countPages(targetFile)
        require(pageCount > 0) { "Le fichier PDF sélectionné ne contient aucune page lisible." }

        ActiveDocument(
            id = docId,
            title = displayName.removeSuffix(".pdf").ifBlank { "Document PDF importé" },
            subtitle = "Document importé ($pageCount pages)",
            localFilePath = targetFile.absolutePath,
            pageCount = pageCount,
            isBundledTreatise = false
        )
    }

    suspend fun openSavedLocalPdf(
        documentId: String,
        title: String,
        localFilePath: String,
        isBundledTreatise: Boolean
    ): ActiveDocument = withContext(Dispatchers.IO) {
        if (isBundledTreatise) {
            return@withContext openBundledTreatise()
        }
        val file = File(localFilePath)
        require(file.exists()) { "Le fichier PDF local associé à cet historique n’est plus présent." }
        val pageCount = countPages(file)
        ActiveDocument(
            id = documentId,
            title = title,
            subtitle = "Document importé ($pageCount pages)",
            localFilePath = file.absolutePath,
            pageCount = pageCount,
            isBundledTreatise = false
        )
    }

    private suspend fun countPages(file: File): Int = renderMutex.withLock {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                renderer.pageCount
            }
        }
    }

    suspend fun renderPageForDisplay(
        filePath: String,
        pageNumber1Based: Int,
        targetWidthPx: Int = 1100
    ): Bitmap = renderPageInternal(filePath, pageNumber1Based, targetWidthPx, cacheResult = true)

    suspend fun renderPageForTranslation(
        filePath: String,
        pageNumber1Based: Int,
        targetWidthPx: Int = 1200
    ): Bitmap = renderPageInternal(filePath, pageNumber1Based, targetWidthPx, cacheResult = false)

    private suspend fun renderPageInternal(
        filePath: String,
        pageNumber1Based: Int,
        targetWidthPx: Int,
        cacheResult: Boolean
    ): Bitmap = withContext(Dispatchers.IO) {
        val cacheKey = "$filePath#$pageNumber1Based#$targetWidthPx"
        if (cacheResult) {
            bitmapCache.get(cacheKey)?.let { cached ->
                if (!cached.isRecycled) return@withContext cached
            }
        }

        renderMutex.withLock {
            if (cacheResult) {
                bitmapCache.get(cacheKey)?.let { cached ->
                    if (!cached.isRecycled) return@withLock cached
                }
            }

            val file = File(filePath)
            require(file.exists()) { "Fichier PDF introuvable sur l’appareil." }

            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val index = (pageNumber1Based - 1).coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                    renderer.openPage(index).use { page ->
                        val width = targetWidthPx.coerceIn(600, 1800)
                        val ratio = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                        val height = (width * ratio).toInt().coerceAtLeast(400)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        Canvas(bitmap).drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        if (cacheResult) {
                            bitmapCache.put(cacheKey, bitmap)
                        }
                        bitmap
                    }
                }
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "document.pdf"
    }

    private fun sha256Short(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return bytes.take(8).joinToString("") { "%02x".format(it) }
    }
}
