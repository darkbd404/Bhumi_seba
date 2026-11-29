package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

data class ExportArtifactRef(
    val uri: Uri?,
    val displayPath: String,
    val mimeType: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

/**
 * Platform-agnostic OutputStream / FileOutputStream wrapper for saving PNG, PDF, DOCX, CSV, KMZ,
 * and ZIP exports reliably across Android (MediaStore Q+, FileProvider fallback) and JVM/PC tests.
 */
object ExportStreamWriter {

    private val _lastExport = MutableStateFlow<ExportArtifactRef?>(null)
    val lastExport: StateFlow<ExportArtifactRef?> = _lastExport.asStateFlow()

    fun recordExport(uri: Uri?, displayPath: String, mimeType: String) {
        _lastExport.value = ExportArtifactRef(
            uri = uri,
            displayPath = displayPath,
            mimeType = mimeType,
            timestampMillis = System.currentTimeMillis()
        )
    }

    fun writeToStream(
        outputStream: OutputStream,
        writeBlock: (OutputStream) -> Unit
    ) {
        BufferedOutputStream(outputStream).use { buffered ->
            writeBlock(buffered)
            buffered.flush()
        }
    }

    fun writeToFile(
        targetFile: File,
        writeBlock: (OutputStream) -> Unit
    ): File {
        targetFile.parentFile?.let { parent ->
            if (!parent.exists()) parent.mkdirs()
        }
        FileOutputStream(targetFile).use { fos ->
            writeToStream(fos, writeBlock)
        }
        return targetFile
    }

    fun encodeToByteArray(writeBlock: (OutputStream) -> Unit): ByteArray {
        val baos = ByteArrayOutputStream()
        writeToStream(baos, writeBlock)
        return baos.toByteArray()
    }

    fun resolveDesktopFallbackDir(
        subFolder: String = "BhumiSebaDigital",
        preferDocuments: Boolean = false
    ): File {
        val home = System.getProperty("user.home")?.takeIf { it.isNotBlank() } ?: "."
        val baseFolder = if (preferDocuments) "Documents" else "Pictures"
        return File(File(home, baseFolder), subFolder).apply { mkdirs() }
    }

    fun toSafeUri(context: Context, file: File): Uri {
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrElse {
            Uri.fromFile(file)
        }
    }

    internal fun sanitizeFileName(rawName: String, requiredExt: String): String {
        val cleanExt = requiredExt.trim().trimStart('.').lowercase()
        val cleaned = rawName
            .trim()
            .replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), "_")
            .replace(Regex("""\s+"""), "_")
            .trim('.', '_')
            .ifBlank { "bhumi_export_${System.currentTimeMillis()}" }
        val base = if (cleanExt.isNotEmpty() && cleaned.endsWith(".$cleanExt", ignoreCase = true)) {
            cleaned
        } else if (cleanExt.isNotEmpty()) {
            "$cleaned.$cleanExt"
        } else {
            cleaned
        }
        return if (base.length > 140) {
            val suffix = if (cleanExt.isNotEmpty()) ".$cleanExt" else ""
            base.take(140 - suffix.length) + suffix
        } else base
    }

    private fun withUniqueSuffix(fileName: String, attempt: Int): String {
        if (attempt <= 0) return fileName
        val dot = fileName.lastIndexOf('.')
        return if (dot > 0) {
            "${fileName.substring(0, dot)}_${System.currentTimeMillis() % 100000}_${attempt}${fileName.substring(dot)}"
        } else {
            "${fileName}_${System.currentTimeMillis() % 100000}_${attempt}"
        }
    }

    private fun prepareExportBitmap(src: Bitmap, flattenOpaque: Boolean, maxDim: Int): Bitmap {
        require(!src.isRecycled && src.width > 0 && src.height > 0) {
            "রপ্তানির জন্য ছবিটি খালি বা নষ্ট হয়ে গেছে।"
        }
        val softwareSrc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && src.config == Bitmap.Config.HARDWARE) {
            src.copy(Bitmap.Config.ARGB_8888, false)
        } else src

        val maxSide = maxOf(softwareSrc.width, softwareSrc.height)
        val scale = if (maxDim in 1 until maxSide) maxDim.toFloat() / maxSide.toFloat() else 1f
        val targetW = (softwareSrc.width * scale).toInt().coerceAtLeast(1)
        val targetH = (softwareSrc.height * scale).toInt().coerceAtLeast(1)

        if (!flattenOpaque && scale >= 0.999f && softwareSrc.config == Bitmap.Config.ARGB_8888) {
            return softwareSrc
        }
        val out = Bitmap.createBitmap(
            targetW,
            targetH,
            if (flattenOpaque) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        )
        val canvas = android.graphics.Canvas(out)
        if (flattenOpaque) canvas.drawColor(android.graphics.Color.WHITE)
        val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(
            softwareSrc,
            null,
            android.graphics.RectF(0f, 0f, targetW.toFloat(), targetH.toFloat()),
            paint
        )
        if (softwareSrc !== src && !softwareSrc.isRecycled) softwareSrc.recycle()
        return out
    }

    private fun uniqueFile(dir: File, requestedName: String): File {
        val dotIdx = requestedName.lastIndexOf('.')
        val stem = if (dotIdx > 0) requestedName.substring(0, dotIdx) else requestedName
        val ext = if (dotIdx > 0) requestedName.substring(dotIdx) else ""
        var candidate = File(dir, requestedName)
        var counter = 1
        while (candidate.exists() && counter < 500) {
            candidate = File(dir, "${stem}_${counter}${ext}")
            counter++
        }
        return candidate
    }

    fun savePngBitmap(
        context: Context?,
        bitmap: Bitmap,
        fileName: String,
        subFolder: String = "BhumiSebaDigital",
        desktopFallbackDir: File? = null
    ): PngExporter.ExportResult {
        val w = bitmap.width
        val h = bitmap.height
        val safeName = sanitizeFileName(fileName, "png")
        val exportBmp = prepareExportBitmap(bitmap, flattenOpaque = false, maxDim = 0)

        return try {
            if (desktopFallbackDir != null || context == null) {
                val dir = desktopFallbackDir ?: resolveDesktopFallbackDir(subFolder, preferDocuments = false)
                val file = writeToFile(uniqueFile(dir, safeName)) { out ->
                    check(exportBmp.compress(Bitmap.CompressFormat.PNG, 100, out)) { "PNG compress failed" }
                }
                val uri = Uri.fromFile(file)
                recordExport(uri, file.absolutePath, "image/png")
                return PngExporter.ExportResult(uri, file.absolutePath, w, h)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                var savedMedia: Pair<Uri, String>? = null
                for (attempt in 0..1) {
                    val candidateName = withUniqueSuffix(safeName, attempt)
                    val mediaUri = runCatching {
                        val relativePath = "${Environment.DIRECTORY_PICTURES}/$subFolder"
                        val values = ContentValues().apply {
                            put(MediaStore.Images.Media.DISPLAY_NAME, candidateName)
                            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                            put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
                            put(MediaStore.Images.Media.IS_PENDING, 1)
                        }
                        val resolver = context.contentResolver
                        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                            ?: error("MediaStore insert returned null")
                        try {
                            val stream = resolver.openOutputStream(uri)
                                ?: error("Cannot open output stream for $uri")
                            stream.use { out ->
                                writeToStream(out) { buffered ->
                                    check(exportBmp.compress(Bitmap.CompressFormat.PNG, 100, buffered)) {
                                        "PNG compress returned false"
                                    }
                                }
                            }
                            values.clear()
                            values.put(MediaStore.Images.Media.IS_PENDING, 0)
                            resolver.update(uri, values, null, null)
                            uri
                        } catch (t: Throwable) {
                            runCatching { resolver.delete(uri, null, null) }
                            throw t
                        }
                    }.getOrNull()
                    if (mediaUri != null) {
                        savedMedia = mediaUri to "Pictures/$subFolder/$candidateName"
                        break
                    }
                }
                if (savedMedia != null) {
                    recordExport(savedMedia.first, savedMedia.second, "image/png")
                    return PngExporter.ExportResult(savedMedia.first, savedMedia.second, w, h)
                }
            } else {
                val legacyPublic = runCatching {
                    @Suppress("DEPRECATION")
                    val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                    val targetDir = File(picturesDir, subFolder).apply { mkdirs() }
                    writeToFile(uniqueFile(targetDir, safeName)) { out ->
                        check(exportBmp.compress(Bitmap.CompressFormat.PNG, 100, out)) { "PNG compress failed" }
                    }
                }.getOrNull()
                if (legacyPublic != null && legacyPublic.exists() && legacyPublic.length() > 0) {
                    val uri = toSafeUri(context, legacyPublic)
                    recordExport(uri, legacyPublic.absolutePath, "image/png")
                    return PngExporter.ExportResult(uri, legacyPublic.absolutePath, w, h)
                }
            }

            // Guaranteed fallback to app external Pictures / filesDir with FileProvider Uri
            val fallbackBase = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
            val fallbackDir = File(fallbackBase, subFolder).apply { mkdirs() }
            val fallbackFile = writeToFile(uniqueFile(fallbackDir, safeName)) { out ->
                check(exportBmp.compress(Bitmap.CompressFormat.PNG, 100, out)) { "PNG compress failed" }
            }
            val uri = toSafeUri(context, fallbackFile)
            recordExport(uri, fallbackFile.absolutePath, "image/png")
            PngExporter.ExportResult(uri, fallbackFile.absolutePath, w, h)
        } finally {
            if (exportBmp !== bitmap && !exportBmp.isRecycled) exportBmp.recycle()
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    fun savePdfBitmap(
        context: Context?,
        bitmap: Bitmap,
        fileName: String,
        subFolder: String = "BhumiSebaDigital",
        desktopFallbackDir: File? = null
    ): PngExporter.ExportResult {
        val w = bitmap.width
        val h = bitmap.height
        val safeName = sanitizeFileName(fileName, "pdf")

        return try {
            val pdfBytes = encodeBitmapAsPortablePdfBytes(bitmap)
            check(pdfBytes.isNotEmpty()) { "PDF ডাটা তৈরি করা যায়নি।" }
            val res = saveBinaryFileToDownloadsWithResult(
                context = context,
                bytes = pdfBytes,
                fileName = safeName,
                mimeType = "application/pdf",
                subFolder = subFolder,
                desktopFallbackDir = desktopFallbackDir,
                preferDocumentsForDesktop = true
            )
            PngExporter.ExportResult(res.uri, res.displayPath, w, h)
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    internal fun encodeBitmapAsPortablePdfBytes(bitmap: Bitmap): ByteArray =
        encodeBitmapsAsPortablePdfBytes(listOf(bitmap))

    internal fun encodeBitmapsAsPortablePdfBytes(bitmaps: List<Bitmap>): ByteArray {
        val safePages = bitmaps.filter { !it.isRecycled && it.width > 0 && it.height > 0 }
            .ifEmpty { return ByteArray(0) }
        return encodeToByteArray { out ->
            val offsets = mutableListOf(0L)
            var pos = 0L
            fun writeAscii(s: String) {
                val b = s.toByteArray(Charsets.US_ASCII)
                out.write(b)
                pos += b.size
            }
            fun writeRaw(b: ByteArray) {
                out.write(b)
                pos += b.size
            }

            val pageObjIds = safePages.indices.map { 3 + it * 3 }
            writeAscii("%PDF-1.4\n%BSD\n")
            offsets += pos
            writeAscii("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
            offsets += pos
            writeAscii("2 0 obj\n<< /Type /Pages /Kids [${pageObjIds.joinToString(" ") { "$it 0 R" }}] /Count ${safePages.size} >>\nendobj\n")

            safePages.forEachIndexed { idx, rawBitmap ->
                val flatBmp = prepareExportBitmap(rawBitmap, flattenOpaque = true, maxDim = 3600)
                val w = flatBmp.width.coerceAtLeast(1)
                val h = flatBmp.height.coerceAtLeast(1)
                val imgBytes = try {
                    encodeToByteArray { bOut ->
                        check(flatBmp.compress(Bitmap.CompressFormat.JPEG, 92, bOut)) {
                            "JPEG PDF embed compress failed"
                        }
                    }
                } finally {
                    if (flatBmp !== rawBitmap && !flatBmp.isRecycled) flatBmp.recycle()
                }
                val pageW = if (w > h) 842 else 595
                val pageH = ((pageW.toDouble() * h) / w).toInt().coerceAtLeast(1)
                val pageObj = 3 + idx * 3
                val imgObj = pageObj + 1
                val contentObj = pageObj + 2

                offsets += pos
                writeAscii("$pageObj 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $pageW $pageH] /Resources << /XObject << /Im0 $imgObj 0 R >> >> /Contents $contentObj 0 R >>\nendobj\n")
                offsets += pos
                writeAscii("$imgObj 0 obj\n<< /Type /XObject /Subtype /Image /Width $w /Height $h /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${imgBytes.size} >>\nstream\n")
                writeRaw(imgBytes)
                writeAscii("\nendstream\nendobj\n")
                val contentStream = "q\n$pageW 0 0 $pageH 0 0 cm\n/Im0 Do\nQ\n"
                offsets += pos
                writeAscii("$contentObj 0 obj\n<< /Length ${contentStream.length} >>\nstream\n${contentStream}endstream\nendobj\n")
            }

            val xrefPos = pos
            writeAscii("xref\n0 ${offsets.size}\n0000000000 65535 f \n")
            for (i in 1 until offsets.size) {
                writeAscii(offsets[i].toString().padStart(10, '0') + " 00000 n \n")
            }
            writeAscii("trailer\n<< /Size ${offsets.size} /Root 1 0 R >>\nstartxref\n$xrefPos\n%%EOF")
        }
    }

    fun savePdfDocument(
        context: Context?,
        pdfDoc: PdfDocument,
        width: Int,
        height: Int,
        fileName: String,
        subFolder: String = "BhumiSebaDigital",
        desktopFallbackDir: File? = null
    ): PngExporter.ExportResult {
        val safeName = sanitizeFileName(fileName, "pdf")
        val pdfBytes = encodeToByteArray { out -> pdfDoc.writeTo(out) }
        val res = saveBinaryFileToDownloadsWithResult(
            context = context,
            bytes = pdfBytes,
            fileName = safeName,
            mimeType = "application/pdf",
            subFolder = subFolder,
            desktopFallbackDir = desktopFallbackDir,
            preferDocumentsForDesktop = true
        )
        return PngExporter.ExportResult(res.uri, res.displayPath, width, height)
    }

    fun saveBinaryFileToDownloads(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        subFolder: String = "BhumiSebaDigital"
    ): String {
        return saveBinaryFileToDownloadsWithResult(
            context = context,
            bytes = bytes,
            fileName = fileName,
            mimeType = mimeType,
            subFolder = subFolder
        ).displayPath
    }

    fun saveBinaryFileToDownloadsWithResult(
        context: Context?,
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        subFolder: String = "BhumiSebaDigital",
        desktopFallbackDir: File? = null,
        preferDocumentsForDesktop: Boolean = true
    ): PngExporter.ExportResult {
        require(bytes.isNotEmpty()) { "ফাইলের তথ্য খালি।" }
        val extHint = fileName.substringAfterLast('.', "").takeIf { it.length in 1..6 }.orEmpty()
        val safeFileName = sanitizeFileName(fileName, extHint)

        if (desktopFallbackDir != null || context == null) {
            val dir = desktopFallbackDir ?: resolveDesktopFallbackDir(subFolder, preferDocuments = preferDocumentsForDesktop)
            val file = writeToFile(uniqueFile(dir, safeFileName)) { out -> out.write(bytes) }
            val uri = Uri.fromFile(file)
            recordExport(uri, file.absolutePath, mimeType)
            return PngExporter.ExportResult(uri, file.absolutePath, 0, 0)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            var savedMedia: Pair<Uri, String>? = null
            for (attempt in 0..1) {
                val candidateName = withUniqueSuffix(safeFileName, attempt)
                val mediaUri = runCatching {
                    val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$subFolder"
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, candidateName)
                        put(MediaStore.Downloads.MIME_TYPE, mimeType)
                        put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: error("MediaStore Downloads insert returned null")
                    try {
                        val stream = resolver.openOutputStream(uri)
                            ?: error("Cannot open Downloads stream for $uri")
                        stream.use { out ->
                            writeToStream(out) { buffered -> buffered.write(bytes) }
                        }
                        values.clear()
                        values.put(MediaStore.Downloads.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                        uri
                    } catch (t: Throwable) {
                        runCatching { resolver.delete(uri, null, null) }
                        throw t
                    }
                }.getOrNull()

                if (mediaUri != null) {
                    savedMedia = mediaUri to "Downloads/$subFolder/$candidateName"
                    break
                }
            }
            if (savedMedia != null) {
                recordExport(savedMedia.first, savedMedia.second, mimeType)
                return PngExporter.ExportResult(savedMedia.first, savedMedia.second, 0, 0)
            }
        } else {
            val legacyFile = runCatching {
                @Suppress("DEPRECATION")
                val dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val targetDir = File(dlDir, subFolder).apply { mkdirs() }
                writeToFile(uniqueFile(targetDir, safeFileName)) { out -> out.write(bytes) }
            }.getOrNull()
            if (legacyFile != null && legacyFile.exists() && legacyFile.length() >= bytes.size) {
                val uri = toSafeUri(context, legacyFile)
                recordExport(uri, legacyFile.absolutePath, mimeType)
                return PngExporter.ExportResult(uri, legacyFile.absolutePath, 0, 0)
            }
        }

        // Guaranteed fallback to app external Downloads / filesDir with safe FileProvider URI
        val fallbackBase = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        val fallbackDir = File(fallbackBase, subFolder).apply { mkdirs() }
        val fallbackFile = writeToFile(uniqueFile(fallbackDir, safeFileName)) { out -> out.write(bytes) }
        val uri = toSafeUri(context, fallbackFile)
        recordExport(uri, fallbackFile.absolutePath, mimeType)
        return PngExporter.ExportResult(uri, fallbackFile.absolutePath, 0, 0)
    }

    fun openExportedUri(context: Context, uri: Uri, mimeType: String): Boolean {
        return runCatching {
            val resolvedUri = if (uri.scheme == "file") {
                val f = uri.path?.let { File(it) }
                if (f != null && f.exists()) toSafeUri(context, f) else uri
            } else uri
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(resolvedUri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "ফাইল খুলুন"))
            true
        }.getOrDefault(false)
    }

    fun shareExportedUri(context: Context, uri: Uri, mimeType: String, title: String = "ফাইল শেয়ার"): Boolean {
        return runCatching {
            val resolvedUri = if (uri.scheme == "file") {
                val f = uri.path?.let { File(it) }
                if (f != null && f.exists()) toSafeUri(context, f) else uri
            } else uri
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, resolvedUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }
}
