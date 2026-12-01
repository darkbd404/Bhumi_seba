package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Looper
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.PaperEngineConfig
import com.example.model.PaperPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.lang.ref.WeakReference
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Shared Vintage Aged / Torn Stamp-Paper & Antique Parchment Renderer (Canvas + Compose).
 * Implements N04 Torn & Antique Document Engine across Deeds, Khatians, Schedules,
 * Historical Recreations, Reports, and Custom Records.
 */
object VintagePaperRenderer {
    const val PARCHMENT_TOP = 0xFFF7EBD0.toInt()
    const val PARCHMENT_MID = 0xFFF0DFB8.toInt()
    const val PARCHMENT_BOTTOM = 0xFFE6CE9C.toInt()
    const val INK_SEPIA_DARK = 0xFF2B1C10.toInt()
    const val INK_STAMP_GREEN = 0xFF174E3D.toInt()
    const val INK_BORDER_BROWN = 0xFF6B4C25.toInt()
    const val INK_RED_SEAL = 0xFF9C251C.toInt()

    const val N04_NON_OFFICIAL_DISCLAIMER_BN =
        "ব্যক্তিগত ব্যবহারের কপি — সরকারি রেজিস্টার/রেকর্ড নয়; নিবন্ধিত দলিল/সরকারি পর্চাই আইনত গ্রাহ্য"

    @Volatile
    private var appContextRef: WeakReference<Context>? = null

    @Volatile
    var defaultConfig: PaperEngineConfig = PaperEngineConfig()

    private val drawableCache = HashMap<Int, Bitmap>()

    fun init(context: Context) {
        appContextRef = WeakReference(context.applicationContext)
    }

    fun inkColorFor(config: PaperEngineConfig = defaultConfig, heading: Boolean = false): Int {
        if (!config.enabled || config.preset == PaperPreset.CLEAN_WHITE) {
            return if (heading) 0xFF0F5B48.toInt() else 0xFF1A2220.toInt()
        }
        val aging = config.inkAgingIntensity.coerceIn(0f, 1f)
        return if (heading) {
            if (config.preset == PaperPreset.BURNT_DARK_ARCHIVE || config.preset == PaperPreset.CS_SA_LEDGER) {
                0xFF2E1E0F.toInt()
            } else {
                INK_STAMP_GREEN
            }
        } else {
            val alpha = (242 - (aging * 42).toInt()).coerceIn(185, 250)
            AndroidColor.argb(alpha, 43, 28, 16)
        }
    }

    fun resolveBanglaTypeface(
        context: Context? = appContextRef?.get(),
        fontStyleId: String = defaultConfig.fontStyleId,
        bold: Boolean = false
    ): Typeface {
        val ctx = context ?: appContextRef?.get()
        val fontRes = when (fontStyleId) {
            "noto_sans" -> R.font.noto_sans_bengali
            "galada" -> R.font.galada
            else -> R.font.noto_serif_bengali
        }
        val base = if (ctx != null) {
            runCatching { ResourcesCompat.getFont(ctx, fontRes) }.getOrNull()
        } else null
        val fallback = if (fontStyleId == "noto_sans") Typeface.SANS_SERIF else Typeface.SERIF
        return Typeface.create(base ?: fallback, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    fun createInkPaint(
        context: Context? = appContextRef?.get(),
        config: PaperEngineConfig = defaultConfig,
        heading: Boolean = false,
        textSize: Float = 24f,
        bold: Boolean = false
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkColorFor(config, heading)
        this.textSize = textSize
        typeface = resolveBanglaTypeface(context, config.fontStyleId, bold)
        isFakeBoldText = bold
        if (config.useMultiplyBlend && config.enabled && config.preset != PaperPreset.CLEAN_WHITE) {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
        }
    }

    fun drawRulerBorder(canvas: AndroidCanvas, w: Int, h: Int, inset: Float = 22f) {
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF475569.toInt()
            strokeWidth = 1.6f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF334155.toInt()
            textSize = 15f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val spanW = (w - inset * 2f).coerceAtLeast(100f)
        val spanH = (h - inset * 2f).coerceAtLeast(100f)
        val pxPerInch = spanW / 7.5f
        for (i in 0..7) {
            val x = inset + i * pxPerInch
            if (x <= w - inset) {
                canvas.drawLine(x, inset - 10f, x, inset + 6f, tickPaint)
                canvas.drawText("${i}\"", x, inset - 12f, labelPaint)
                if (i < 7) {
                    val halfX = x + pxPerInch * 0.5f
                    if (halfX <= w - inset) {
                        canvas.drawLine(halfX, inset - 5f, halfX, inset + 3f, tickPaint)
                    }
                }
            }
            val y = inset + i * (spanH / 7.5f)
            if (y <= h - inset) {
                canvas.drawLine(inset - 10f, y, inset + 6f, y, tickPaint)
                canvas.drawText("${i}\"", inset - 14f, y + 5f, labelPaint)
            }
        }
    }

    private fun loadBundledPaperBitmap(context: Context?, resId: Int): Bitmap? {
        if (context == null) return null
        synchronized(drawableCache) {
            drawableCache[resId]?.takeIf { !it.isRecycled }?.let { return it }
            val bmp = runCatching {
                val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
                BitmapFactory.decodeResource(context.resources, resId, opts)
            }.getOrNull()
            if (bmp != null) drawableCache[resId] = bmp
            return bmp
        }
    }

    fun normalizeUrlOrNull(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        return when {
            trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") && !trimmed.contains("://") && !trimmed.startsWith("/") ->
                "https://$trimmed"
            else -> null
        }
    }

    fun isHttpUrl(uriStr: String?): Boolean {
        val t = uriStr?.trim().orEmpty()
        return t.startsWith("http://", ignoreCase = true) || t.startsWith("https://", ignoreCase = true)
    }

    private fun urlCacheFile(context: Context, urlStr: String): File {
        val dir = File(context.cacheDir, "paper_url_cache").apply { mkdirs() }
        val digest = MessageDigest.getInstance("SHA-256").digest(urlStr.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return File(dir, "$hex.img")
    }

    private fun downloadAndCacheUrlBytesSync(context: Context, urlStr: String): File? = runCatching {
        val cached = urlCacheFile(context, urlStr)
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120.0.0.0 Mobile Safari/537.36")
            setRequestProperty("Accept", "image/webp,image/png,image/jpeg,image/*;q=0.9")
            connectTimeout = 9000
            readTimeout = 9000
        }
        val code = conn.responseCode
        if (code in 200..299) {
            val bytes = conn.inputStream.use { it.readBytes() }
            conn.disconnect()
            if (bytes.isEmpty()) return null
            // Verify decodable bitmap before persisting
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            cached.writeBytes(bytes)
            cached
        } else {
            conn.disconnect()
            null
        }
    }.getOrNull()

    suspend fun preloadUrlBitmap(
        context: Context,
        rawUrl: String,
        maxSample: Int = 1
    ): Pair<String, Bitmap>? = withContext(Dispatchers.IO) {
        val normalized = normalizeUrlOrNull(rawUrl) ?: return@withContext null
        val cacheFile = urlCacheFile(context, normalized)
        val fileToRead = if (cacheFile.exists() && cacheFile.length() > 0L) {
            cacheFile
        } else {
            downloadAndCacheUrlBytesSync(context, normalized) ?: return@withContext null
        }
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inSampleSize = maxSample
        }
        val bmp = BitmapFactory.decodeFile(fileToRead.absolutePath, opts) ?: run {
            cacheFile.delete()
            val refreshed = downloadAndCacheUrlBytesSync(context, normalized) ?: return@withContext null
            BitmapFactory.decodeFile(refreshed.absolutePath, opts)
        }
        bmp?.let { normalized to it }
    }

    internal fun decodeCustomBitmap(context: Context?, uriStr: String?, maxSample: Int = 2): Bitmap? {
        if (context == null || uriStr.isNullOrBlank()) return null
        val trimmed = uriStr.trim()
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inSampleSize = maxSample
        }
        if (isHttpUrl(trimmed)) {
            val cache = urlCacheFile(context, trimmed)
            if (cache.exists() && cache.length() > 0L) {
                runCatching { BitmapFactory.decodeFile(cache.absolutePath, opts) }.getOrNull()?.let { return it }
            }
            if (Looper.myLooper() != Looper.getMainLooper()) {
                val downloaded = downloadAndCacheUrlBytesSync(context, trimmed)
                if (downloaded != null) {
                    runCatching { BitmapFactory.decodeFile(downloaded.absolutePath, opts) }.getOrNull()?.let { return it }
                }
            }
            return null
        }
        if (trimmed.startsWith("/")) {
            return runCatching { BitmapFactory.decodeFile(trimmed, opts) }.getOrNull()
        }
        return runCatching {
            val uri = Uri.parse(trimmed)
            if (uri.scheme.equals("file", ignoreCase = true) && !uri.path.isNullOrBlank()) {
                BitmapFactory.decodeFile(uri.path, opts)
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }
        }.getOrNull()
    }

    private fun decodeCustomSealBitmap(context: Context?, uriStr: String?): Bitmap? =
        decodeCustomBitmap(context, uriStr, maxSample = 2)

    fun drawAgedStampPaperBackground(
        canvas: AndroidCanvas,
        w: Int,
        h: Int,
        headerLabelBn: String = "বাংলাদেশ নন-জুডিশিয়াল স্ট্যাম্প / প্রাচীন দলিল কাগজ শৈলী",
        stampValueLabel: String = "১০০ টাকা (নমুনা)",
        serialTag: String = "নং- BD-REF-2026",
        showStampCrest: Boolean = true,
        config: PaperEngineConfig = defaultConfig,
        context: Context? = appContextRef?.get(),
        showLegalDisclaimer: Boolean = false
    ): Float {
        if (!config.enabled || config.preset == PaperPreset.CLEAN_WHITE) {
            canvas.drawColor(AndroidColor.WHITE)
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF0F6B54.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            canvas.drawRect(24f, 24f, w - 24f, h - 24f, border)
            val hdr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF0F6B54.toInt()
                textSize = 26f
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }
            val startY = if (showStampCrest) {
                canvas.drawText(headerLabelBn, w / 2f, 76f, hdr)
                canvas.drawText(
                    "$stampValueLabel • $serialTag",
                    w / 2f,
                    110f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0xFF455A64.toInt()
                        textSize = 18f
                        textAlign = Paint.Align.CENTER
                    }
                )
                136f
            } else {
                54f
            }
            if (showLegalDisclaimer) {
                drawBottomLegalFooter(canvas, w, h, config)
            }
            return startY
        }

        // 1. Warm aged parchment vertical gradient (guarantees R >= G > B across interior canvas)
        val (topCol, midCol, botCol) = when (config.preset) {
            PaperPreset.BURNT_DARK_ARCHIVE -> Triple(0xFFEBD3A3.toInt(), 0xFFD9B87E.toInt(), 0xFFC59E63.toInt())
            PaperPreset.CS_SA_LEDGER -> Triple(0xFFF3E2BB.toInt(), 0xFFE9D2A2.toInt(), 0xFFDBBE88.toInt())
            PaperPreset.BRITISH_PAK_DEED -> Triple(0xFFF6E7C4.toInt(), 0xFFECD5A6.toInt(), 0xFFDEC18B.toInt())
            else -> Triple(PARCHMENT_TOP, PARCHMENT_MID, PARCHMENT_BOTTOM)
        }
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(topCol, midCol, botCol),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // 2. Composite user-uploaded old paper / URL paper OR bundled authentic torn paper artwork
        val customPaperBmp = decodeCustomBitmap(context, config.customPaperUri, maxSample = 1)
        val hasCustomPaper = customPaperBmp != null
        val baseResId = when (config.preset) {
            PaperPreset.TORN_KHATIAN_FORM -> R.drawable.bg_old_torn_khatian_paper
            else -> R.drawable.bg_old_torn_paper
        }
        val paperBmp = customPaperBmp ?: loadBundledPaperBitmap(context, baseResId)
        val shouldRecyclePaper = customPaperBmp != null
        if (paperBmp != null) {
            val alpha = if (hasCustomPaper) {
                248
            } else if (config.readabilityGuard) {
                (155 + (config.tearIntensity * 65)).toInt().coerceIn(140, 225)
            } else {
                (190 + (config.tearIntensity * 60)).toInt().coerceIn(170, 250)
            }
            val brightness = config.paperBrightness.coerceIn(0.6f, 1.4f)
            val darkScale = if (!hasCustomPaper && (config.preset == PaperPreset.BURNT_DARK_ARCHIVE || config.preset == PaperPreset.CS_SA_LEDGER)) 0.90f else 1.0f
            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                this.alpha = alpha
                val cm = ColorMatrix().apply {
                    if (hasCustomPaper) {
                        setScale(brightness, brightness, brightness, 1f)
                    } else {
                        setScale(brightness * darkScale, brightness * darkScale * 0.98f, brightness * darkScale * 0.93f, 1f)
                    }
                }
                colorFilter = ColorMatrixColorFilter(cm)
            }
            val inset = if (hasCustomPaper) 0f else (w * 0.008f) * config.tearIntensity
            canvas.drawBitmap(
                paperBmp,
                Rect(0, 0, paperBmp.width, paperBmp.height),
                RectF(inset, inset, w - inset, h - inset),
                bmpPaint
            )
            if (shouldRecyclePaper) paperBmp.recycle()
        }

        // If user supplied their own custom paper (gallery photo or URL), keep it pristine:
        // skip procedural tea stains, folds, pinholes, ragged tear notches, duplicate double-borders & 100Tk crest!
        if (hasCustomPaper) {
            val marginInset = 34f
            val sealBmp = decodeCustomSealBitmap(context, config.customSealUri)
            if (sealBmp != null) {
                val targetSize = min(130f, w * 0.11f)
                val dst = RectF(
                    w - marginInset - targetSize - 26f,
                    h - marginInset - targetSize - 56f,
                    w - marginInset - 26f,
                    h - marginInset - 56f
                )
                val sealPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 205 }
                canvas.drawBitmap(sealBmp, null, dst, sealPaint)
                sealBmp.recycle()
            }
            if (config.enableWatermark) {
                val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = AndroidColor.argb(18, 107, 76, 37)
                    textSize = (w * 0.045f).coerceIn(44f, 88f)
                    typeface = resolveBanglaTypeface(context, config.fontStyleId, bold = true)
                    textAlign = Paint.Align.CENTER
                }
                canvas.save()
                canvas.translate(w / 2f, h / 2f)
                canvas.rotate(-26f)
                canvas.drawText("ভূমি সেবা ডিজিটাল", 0f, 0f, wmPaint)
                canvas.restore()
            }
            return marginInset + 28f
        }

        // 3. Deterministic procedural paper fibers, foxing/tea stains, fold creases & pinholes
        var s = (config.seed.toLong() * 2654435761L) xor (w * 31L + h * 17L)
        fun nextRand(): Float {
            s = (s * 1103515245L + 12345L) and 0x7fffffffL
            return (s % 10000L) / 10000f
        }

        // Tea/foxing spots (readabilityGuard reduces interior opacity)
        val stainAlphaBase = if (config.readabilityGuard) 24 else 42
        val stainCount = (28 + (config.stainIntensity * 42).toInt()).coerceIn(10, 80)
        for (i in 0 until stainCount) {
            val fx = nextRand() * w
            val fy = nextRand() * h
            val isEdgeZone = fx < w * 0.14f || fx > w * 0.86f || fy < h * 0.14f || fy > h * 0.86f
            val r = (10f + nextRand() * 44f) * (0.5f + config.stainIntensity * 0.8f)
            val a = ((if (isEdgeZone) stainAlphaBase + 14 else stainAlphaBase / 2) * config.stainIntensity)
                .toInt().coerceIn(4, 56)
            val stainP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    fx, fy, r,
                    intArrayOf(AndroidColor.argb(a, 118, 74, 28), AndroidColor.argb(0, 118, 74, 28)),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(fx, fy, r, stainP)
        }

        // Fine grain specks
        val fiberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(18, 110, 74, 34)
            style = Paint.Style.FILL
        }
        for (i in 0 until 240) {
            val fx = nextRand() * w
            val fy = nextRand() * h
            canvas.drawCircle(fx, fy, 1.0f + (i % 4) * 0.7f, fiberPaint)
        }

        // Traditional 3-fold / quarter-fold crease lines + slight shadow
        if (config.foldIntensity > 0.05f) {
            val foldAlpha = (14 + config.foldIntensity * 34).toInt().coerceIn(8, 52)
            val creaseShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.argb(foldAlpha, 84, 54, 22)
                strokeWidth = 3.2f
            }
            val creaseHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.argb((foldAlpha * 0.75f).toInt(), 255, 248, 226)
                strokeWidth = 1.6f
            }
            listOf(0.34f, 0.67f, 0.5f).forEachIndexed { idx, ratio ->
                if (idx == 2 && config.foldIntensity < 0.45f) return@forEachIndexed
                val fy = h * ratio
                canvas.drawLine(24f, fy, w - 24f, fy + (nextRand() - 0.5f) * 6f, creaseShadow)
                canvas.drawLine(24f, fy + 2.5f, w - 24f, fy + 2.5f, creaseHighlight)
            }
            if (config.foldIntensity > 0.55f) {
                val vx = w * 0.5f
                canvas.drawLine(vx, 32f, vx + (nextRand() - 0.5f) * 6f, h - 32f, creaseShadow)
            }
        }

        // Moth/pinhole tiny archival dots near margins
        if (config.pinholeIntensity > 0.08f) {
            val holeCount = (4 + config.pinholeIntensity * 12).toInt()
            val holeRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.argb(72, 96, 62, 24) }
            val holeCore = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.argb(55, 48, 30, 14) }
            for (i in 0 until holeCount) {
                val onLeft = i % 2 == 0
                val hx = if (onLeft) (18f + nextRand() * (w * 0.09f)) else (w - 18f - nextRand() * (w * 0.09f))
                val hy = 40f + nextRand() * (h - 90f)
                val hr = 2.2f + nextRand() * 3.5f
                canvas.drawCircle(hx, hy, hr + 1.4f, holeRing)
                canvas.drawCircle(hx, hy, hr, holeCore)
            }
        }

        // Subtle burnt/aged vignette border
        if (config.vignetteIntensity > 0.05f) {
            val vigAlpha = (14 + config.vignetteIntensity * 34).toInt().coerceIn(8, 52)
            val vigWidth = 28f + config.vignetteIntensity * 28f
            val edgeShadow = Paint().apply {
                color = AndroidColor.argb(vigAlpha, 88, 56, 22)
                style = Paint.Style.STROKE
                strokeWidth = vigWidth
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), edgeShadow)
        }

        // Irregular ragged outer tear notches along perimeter edges
        if (config.tearIntensity > 0.1f) {
            val notchCount = (18 + config.tearIntensity * 24).toInt()
            val frayColor = AndroidColor.argb((75 + config.tearIntensity * 85).toInt().coerceAtMost(180), 92, 62, 26)
            val frayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = frayColor
                style = Paint.Style.STROKE
                strokeWidth = 2.2f
            }
            val notchDepth = 4f + config.tearIntensity * 10f
            for (i in 0 until notchCount) {
                val side = i % 4
                val d = 3f + nextRand() * notchDepth
                val path = Path()
                when (side) {
                    0 -> {
                        val px = 40f + nextRand() * (w - 80f)
                        path.moveTo(px - 8f, 0f); path.lineTo(px, d); path.lineTo(px + 9f, 0f)
                    }
                    1 -> {
                        val px = 40f + nextRand() * (w - 80f)
                        path.moveTo(px - 8f, h.toFloat()); path.lineTo(px, h - d); path.lineTo(px + 9f, h.toFloat())
                    }
                    2 -> {
                        val py = 40f + nextRand() * (h - 80f)
                        path.moveTo(0f, py - 8f); path.lineTo(d, py); path.lineTo(0f, py + 9f)
                    }
                    else -> {
                        val py = 40f + nextRand() * (h - 80f)
                        path.moveTo(w.toFloat(), py - 8f); path.lineTo(w - d, py); path.lineTo(w.toFloat(), py + 9f)
                    }
                }
                canvas.drawPath(path, frayPaint)
            }
        }

        // Ornamental double antique borders (inset safely inside readability margin)
        val marginInset = if (config.readabilityGuard) 28f else 22f
        val outerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_BORDER_BROWN
            style = Paint.Style.STROKE
            strokeWidth = 4.5f
        }
        val innerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_STAMP_GREEN
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
        }
        canvas.drawRect(marginInset, marginInset, w - marginInset, h - marginInset, outerBorder)
        canvas.drawRect(marginInset + 9f, marginInset + 9f, w - marginInset - 9f, h - marginInset - 9f, innerBorder)

        // Optional personal surveyor / user-uploaded custom stamp or signature at lower-right corner
        val sealBmp = decodeCustomSealBitmap(context, config.customSealUri)
        if (sealBmp != null) {
            val targetSize = min(130f, w * 0.11f)
            val dst = RectF(
                w - marginInset - targetSize - 26f,
                h - marginInset - targetSize - 56f,
                w - marginInset - 26f,
                h - marginInset - 56f
            )
            val sealPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 205 }
            canvas.drawBitmap(sealBmp, null, dst, sealPaint)
            sealBmp.recycle()
        }

        if (config.enableWatermark) {
            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.argb(20, 107, 76, 37)
                textSize = (w * 0.048f).coerceIn(48f, 96f)
                typeface = resolveBanglaTypeface(context, config.fontStyleId, bold = true)
                textAlign = Paint.Align.CENTER
            }
            canvas.save()
            canvas.translate(w / 2f, h / 2f)
            canvas.rotate(-26f)
            canvas.drawText("ভূমি সেবা ডিজিটাল", 0f, 0f, wmPaint)
            canvas.restore()
        }

        if (showLegalDisclaimer) {
            drawBottomLegalFooter(canvas, w, h, config)
        }

        if (!showStampCrest) return marginInset + 32f

        // 4. Stamp Crest Header Box
        // When preset == TORN_100_STAMP and bundled asset is available, composite the authentic torn 100Tk crest
        // strictly above y = min(332f, h * 0.19f) so interior parchment at (120, 420) stays warm sepia (R >= G > B).
        val stampBmp = if (config.preset == PaperPreset.TORN_100_STAMP) {
            loadBundledPaperBitmap(context, R.drawable.bg_old_torn_stamp_paper)
        } else null

        if (stampBmp != null) {
            val crestTop = marginInset + 6f
            val crestHeight = min(296f, h * 0.16f)
            val crestBottom = crestTop + crestHeight
            val srcBottomPx = (stampBmp.height * 0.285f).toInt().coerceIn(80, stampBmp.height)
            val srcRect = Rect(0, 0, stampBmp.width, srcBottomPx)
            val dstRect = RectF(marginInset + 6f, crestTop, w - marginInset - 6f, crestBottom)
            val scLayer = canvas.saveLayer(dstRect, null)
            canvas.drawBitmap(stampBmp, srcRect, dstRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            // Smooth linear fade across bottom 32px of the crest so it blends naturally onto the parchment sheet
            val fadePaint = Paint().apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                shader = LinearGradient(
                    0f, crestBottom - 36f, 0f, crestBottom,
                    intArrayOf(AndroidColor.BLACK, AndroidColor.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(dstRect.left, crestBottom - 36f, dstRect.right, crestBottom, fadePaint)
            canvas.restoreToCount(scLayer)

            // Crisp document title strip immediately below the 100Tk torn crest
            val stripTop = crestBottom + 6f
            val hdrTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_STAMP_GREEN
                textSize = 25f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val metaTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_SEPIA_DARK
                textSize = 16.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(headerLabelBn, w / 2f, stripTop + 26f, hdrTitle)
            canvas.drawText("$stampValueLabel • $serialTag", w / 2f, stripTop + 52f, metaTitle)
            return stripTop + 70f
        }

        // Procedural Vector Antique Crest Header (used for non-stamp presets or headless unit tests)
        val crestTop = 48f
        val crestBottom = 174f
        val crestRect = RectF(52f, crestTop, w - 52f, crestBottom)
        val crestFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(28, 23, 78, 61)
        }
        canvas.drawRoundRect(crestRect, 12f, 12f, crestFill)
        canvas.drawRoundRect(crestRect, 12f, 12f, innerBorder)

        val sealStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_STAMP_GREEN
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val sealLeftX = 116f
        val sealRightX = w - 116f
        val sealY = (crestTop + crestBottom) / 2f
        canvas.drawCircle(sealLeftX, sealY, 42f, sealStroke)
        canvas.drawCircle(sealLeftX, sealY, 34f, outerBorder)
        canvas.drawCircle(sealRightX, sealY, 42f, sealStroke)
        canvas.drawCircle(sealRightX, sealY, 34f, outerBorder)

        val sealText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_STAMP_GREEN
            textSize = 18f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("নমুনা", sealLeftX, sealY - 2f, sealText)
        canvas.drawText("স্ট্যাম্প", sealLeftX, sealY + 18f, sealText)
        canvas.drawText("খসড়া", sealRightX, sealY - 2f, sealText)
        canvas.drawText("দলিল", sealRightX, sealY + 18f, sealText)

        val hdrTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_STAMP_GREEN
            textSize = 27f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val stampBadgeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_RED_SEAL
            textSize = 22f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val serialP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_SEPIA_DARK
            textSize = 17f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(headerLabelBn, w / 2f, crestTop + 42f, hdrTitle)
        canvas.drawText("মূল্যমান / ধরন: $stampValueLabel", w / 2f, crestTop + 76f, stampBadgeP)
        canvas.drawText("$serialTag  •  আনসার্টিফায়েড খসড়া/পুনর্গঠন (আসল সরকারি স্ট্যাম্প নয়)", w / 2f, crestTop + 108f, serialP)

        return crestBottom + 22f
    }

    fun drawBottomLegalFooter(
        canvas: AndroidCanvas,
        w: Int,
        h: Int,
        config: PaperEngineConfig = defaultConfig
    ) {
        val barH = 34f
        val barTop = h - 52f
        val bg = Paint().apply {
            color = if (!config.enabled || config.preset == PaperPreset.CLEAN_WHITE) {
                AndroidColor.argb(235, 252, 240, 240)
            } else {
                AndroidColor.argb(215, 244, 224, 184)
            }
        }
        canvas.drawRect(36f, barTop, w - 36f, barTop + barH, bg)
        val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_RED_SEAL
            textSize = (w * 0.0125f).coerceIn(14f, 22f)
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(N04_NON_OFFICIAL_DISCLAIMER_BN, w / 2f, barTop + 23f, txtP)
    }
}

@Composable
fun resolveComposeFontFamily(fontStyleId: String): FontFamily = remember(fontStyleId) {
    when (fontStyleId) {
        "noto_sans" -> FontFamily(Font(R.font.noto_sans_bengali))
        "galada" -> FontFamily(Font(R.font.galada))
        else -> FontFamily(Font(R.font.noto_serif_bengali))
    }
}

/**
 * Compose wrapper rendering Deeds, Khatians, Agreements, Schedules, and Custom Legal Papers
 * inside an authentic torn/aged Bangladeshi stamp-paper / old parchment frame.
 */
@Composable
fun VintageStampPaperCard(
    headerTitle: String,
    stampBadge: String = "প্রাচীন ছেঁড়া কাগজ শৈলী (খসড়া)",
    serialNumber: String = "BD-DRAFT-2026",
    disclaimerText: String = VintagePaperRenderer.N04_NON_OFFICIAL_DISCLAIMER_BN,
    paperConfig: PaperEngineConfig = VintagePaperRenderer.defaultConfig,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val context = LocalContext.current
    val isOldPaper = paperConfig.enabled && paperConfig.preset != PaperPreset.CLEAN_WHITE
    val selectedFont = resolveComposeFontFamily(paperConfig.fontStyleId)

    var customImageBmp by remember(paperConfig.customPaperUri) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(paperConfig.customPaperUri) {
        val uriStr = paperConfig.customPaperUri
        customImageBmp = if (uriStr.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                val bmp = if (VintagePaperRenderer.isHttpUrl(uriStr)) {
                    VintagePaperRenderer.preloadUrlBitmap(context, uriStr, maxSample = 2)?.second
                } else {
                    VintagePaperRenderer.decodeCustomBitmap(context, uriStr, maxSample = 2)
                }
                bmp?.asImageBitmap()
            }
        }
    }

    val hasCustomImg = customImageBmp != null
    val parchmentBrush = if (isOldPaper && !hasCustomImg) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFF7EBD0),
                Color(0xFFF0DFB8),
                Color(0xFFE7D09F)
            )
        )
    } else {
        Brush.verticalGradient(listOf(Color.White, Color(0xFFFAFAFA)))
    }

    val borderBrown = if (hasCustomImg) Color.Transparent else if (isOldPaper) Color(0xFF6B4C25) else Color(0xFF0F6B54)
    val borderInner = if (hasCustomImg) Color(0x336B4C25) else if (isOldPaper) Color(0xFF174E3D) else Color(0xFF0F6B54).copy(alpha = 0.45f)
    val brightness = paperConfig.paperBrightness.coerceIn(0.6f, 1.4f)
    val brightnessFilter = remember(brightness) {
        ColorFilter.colorMatrix(
            androidx.compose.ui.graphics.ColorMatrix().apply {
                setToScale(brightness, brightness, brightness, 1f)
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(parchmentBrush)
            .border(if (hasCustomImg) 1.dp else 2.dp, borderBrown, RoundedCornerShape(14.dp))
            .padding(if (hasCustomImg) 2.dp else 5.dp)
            .border(1.dp, borderInner, RoundedCornerShape(10.dp))
    ) {
        val customImg = customImageBmp
        if (customImg != null) {
            Image(
                bitmap = customImg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = brightnessFilter,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(0.92f)
            )
        } else if (isOldPaper) {
            val paperDrawableRes = when (paperConfig.preset) {
                PaperPreset.TORN_100_STAMP -> R.drawable.bg_old_torn_stamp_paper
                PaperPreset.TORN_KHATIAN_FORM -> R.drawable.bg_old_torn_khatian_paper
                else -> R.drawable.bg_old_torn_paper
            }
            Image(
                painter = painterResource(id = paperDrawableRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = brightnessFilter,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(if (paperConfig.readabilityGuard) 0.24f else 0.42f)
            )

            // Procedural aged paper spots and traditional mid-fold crease overlay
            Canvas(modifier = Modifier.matchParentSize()) {
                val spotColor = Color(0x186B4C25)
                val count = (16 + paperConfig.stainIntensity * 26).toInt()
                for (i in 0 until count) {
                    val x = ((i * 137 + paperConfig.seed) % 100) / 100f * size.width
                    val y = ((i * 251 + paperConfig.seed * 3) % 100) / 100f * size.height
                    drawCircle(spotColor, radius = (2 + (i % 5)).toFloat(), center = Offset(x, y))
                }
                if (paperConfig.foldIntensity > 0.1f) {
                    val creaseColor = Color(0x286B4C25).copy(alpha = 0.22f * paperConfig.foldIntensity)
                    drawLine(
                        color = creaseColor,
                        start = Offset(10f, size.height * 0.34f),
                        end = Offset(size.width - 10f, size.height * 0.34f),
                        strokeWidth = 2.2f
                    )
                    drawLine(
                        color = creaseColor,
                        start = Offset(10f, size.height * 0.67f),
                        end = Offset(size.width - 10f, size.height * 0.67f),
                        strokeWidth = 2.2f
                    )
                }
            }
        }

        if (paperConfig.enableWatermark) {
            Text(
                text = "ভূমি সেবা ডিজিটাল",
                fontFamily = selectedFont,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0x146B4C25),
                modifier = Modifier
                    .align(Alignment.Center)
                    .rotate(-24f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = if (hasCustomImg) Color(0xCCFAF6EC) else if (isOldPaper) Color(0x22174E3D) else Color(0x120F6B54),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, borderInner.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = selectedFont,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF174E3D),
                        textAlign = TextAlign.Center
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stampBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = selectedFont,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF9C251C)
                        )
                        Text(
                            text = serialNumber,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF3E2916)
                        )
                    }
                }
            }

            HorizontalDivider(color = borderBrown.copy(alpha = 0.35f))

            CompositionLocalProvider(LocalTextStyle provides TextStyle(fontFamily = selectedFont)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset {
                            IntOffset(
                                paperConfig.textOffsetX.roundToInt(),
                                paperConfig.textOffsetY.roundToInt()
                            )
                        },
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    content = content
                )
            }

            Spacer(Modifier.height(4.dp))
            HorizontalDivider(color = Color(0xFF9C251C).copy(alpha = 0.35f))
            Text(
                text = disclaimerText,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = selectedFont,
                color = Color(0xFF8C1D18),
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Shared control block for Custom Paper Presets, Gallery Image Upload, Image URL / Link Loading,
 * Fonts, Brightness, Multiply Blend & Watermark across Khatian, Deed, Report & Historical Deed screens.
 */
@Composable
fun PaperBackgroundAndUrlControl(
    paperConfig: PaperEngineConfig,
    onUpdateConfig: (PaperEngineConfig) -> Unit,
    onPickGalleryImage: () -> Unit,
    presets: List<PaperPreset> = PaperPreset.entries,
    onFeedback: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var urlInput by remember(paperConfig.customPaperUri) {
        mutableStateOf(
            if (VintagePaperRenderer.isHttpUrl(paperConfig.customPaperUri)) {
                paperConfig.customPaperUri.orEmpty()
            } else ""
        )
    }
    var isFetchingUrl by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { preset ->
                FilterChip(
                    selected = paperConfig.preset == preset,
                    onClick = {
                        onUpdateConfig(paperConfig.copy(preset = preset, enabled = preset != PaperPreset.CLEAN_WHITE))
                    },
                    label = { Text(preset.labelBn, maxLines = 1) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onPickGalleryImage,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (paperConfig.customPaperUri != null) "নিজস্ব কাগজ বদলান" else "পুরাতন কাগজ আপলোড",
                    maxLines = 1
                )
            }
            if (!paperConfig.customPaperUri.isNullOrBlank()) {
                TextButton(onClick = {
                    urlInput = ""
                    onUpdateConfig(paperConfig.copy(customPaperUri = null))
                    onFeedback("নিজস্ব কাগজ রিসেট হয়েছে")
                }) {
                    Text("রিসেট")
                }
            }
        }

        // Image Link / URL Input + Load Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                label = { Text("ছবির লিংক / URL (https://...)") },
                placeholder = { Text("https://example.com/paper.png") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val raw = urlInput.trim()
                    if (raw.isBlank()) {
                        onFeedback("আগে ছবির লিংক / URL দিন")
                        return@Button
                    }
                    isFetchingUrl = true
                    scope.launch {
                        val loaded = VintagePaperRenderer.preloadUrlBitmap(context, raw, maxSample = 1)
                        isFetchingUrl = false
                        if (loaded != null) {
                            val (normalizedUrl, bmp) = loaded
                            bmp.recycle()
                            urlInput = normalizedUrl
                            onUpdateConfig(paperConfig.copy(customPaperUri = normalizedUrl, enabled = true))
                            onFeedback("✓ ছবির লিংক সফলভাবে লোড হয়েছে")
                        } else {
                            onFeedback("ছবির লিংক লোড করা যায়নি — সঠিক ইমেজ URL দিন")
                        }
                    }
                },
                enabled = !isFetchingUrl,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F6B54)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                modifier = Modifier.height(52.dp)
            ) {
                if (isFetchingUrl) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("লিংক লোড", maxLines = 1)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "noto_serif" to "Noto Serif (সরকারি)",
                "noto_sans" to "Noto Sans (আধুনিক)",
                "galada" to "হাতের লেখা (Galada)"
            ).forEach { (id, lbl) ->
                FilterChip(
                    selected = paperConfig.fontStyleId == id,
                    onClick = { onUpdateConfig(paperConfig.copy(fontStyleId = id)) },
                    label = { Text(lbl, maxLines = 1) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("কাগজ উজ্জ্বলতা", style = MaterialTheme.typography.labelSmall)
            Slider(
                value = paperConfig.paperBrightness,
                onValueChange = { onUpdateConfig(paperConfig.copy(paperBrightness = it)) },
                valueRange = 0.7f..1.35f,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("কালি মিশ্রণ (Multiply Blend)", style = MaterialTheme.typography.bodySmall)
            Switch(
                checked = paperConfig.useMultiplyBlend,
                onCheckedChange = { onUpdateConfig(paperConfig.copy(useMultiplyBlend = it)) }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("ওয়াটারমার্ক (ভূমি সেবা ডিজিটাল)", style = MaterialTheme.typography.bodySmall)
            Switch(
                checked = paperConfig.enableWatermark,
                onCheckedChange = { onUpdateConfig(paperConfig.copy(enableWatermark = it)) }
            )
        }
    }
}

