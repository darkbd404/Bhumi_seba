package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.example.model.MouzaScale
import com.example.model.SketchVertexFt
import com.example.model.SurveyorProfile
import java.math.BigDecimal
import java.math.MathContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

enum class DemarcationExportMode(val labelBn: String, val subtitleBn: String) {
    DEMARCATION_ONLY(
        "১. মাঠ পর্যায়ের নকশা (কলম ও পেন্সিল স্কেচ)",
        "কলম-পেন্সিলে আঁকা বাহু-কর্ণ-মাপসহ গ্রাহকের মাঠ পর্যায়ের হাতে-আঁকা নকশা"
    ),
    DUAL_SIDE_BY_SIDE(
        "২. মৌজা/ম্যাপ ও মাঠ পর্যায়ের নকশা (২ পাশে)",
        "বাম পাশে মূল মৌজা/স্যাটেলাইট নকশা + ডান পাশে কলম-পেন্সিল মাঠ পর্যায়ের স্কেচ"
    ),
    MOUZA_ONLY(
        "৩. শুধু মৌজা / স্যাটেলাইট নকশা",
        "চিহ্নিত দাগসহ শুধু মূল মৌজা বা স্যাটেলাইট নকশা শিট"
    ),
    MOUZA_REPORT(
        "৪. বিস্তারিত মৌজা পরিমাপ রিপোর্ট",
        "জমির পরিমাণ, দাগ, বাহু, শতক, দূরত্ব, কোনা শেপ ও আঁকাবাঁকা জায়গার পূর্ণাঙ্গ হিসাব"
    )
}

data class VertexPoint(
    val label: String, // "A", "B", "C"...
    val xFt: Double,
    val yFt: Double,
    val normX: Float = 0f,
    val normY: Float = 0f,
    val lat: Double = 0.0,
    val lon: Double = 0.0
)

data class EdgeMeasurement(
    val fromLabel: String,
    val toLabel: String,
    val lengthFt: Double,
    val lengthLinks: Double,
    val lengthMouzaInches: Double,
    val bearingDeg: Double
) {
    val displayLabel: String get() = "$fromLabel-$toLabel"
    val formattedFt: String get() = LandCalculators.formatCompactFeet(lengthFt)
}

data class DiagonalMeasurement(
    val fromLabel: String,
    val toLabel: String,
    val lengthFt: Double,
    val lengthLinks: Double
) {
    val displayLabel: String get() = "$fromLabel↔$toLabel"
    val formattedFt: String get() = LandCalculators.formatCompactFeet(lengthFt)
}

data class CornerAngleInfo(
    val vertexLabel: String,
    val interiorAngleDeg: Double
) {
    val displayLabel: String get() = "∠$vertexLabel"
    val formattedDeg: String get() = String.format(Locale.US, "%.1f°", interiorAngleDeg)
}

data class CurvedBoundaryStats(
    val totalCurvedLengthFt: Double,
    val directChordFt: Double,
    val sinuosityRatio: Double,
    val segmentCount: Int,
    val segmentLengthsFt: List<Double>,
    val isCurvedBoundary: Boolean
)

data class PlotGeometryAnalysis(
    val vertices: List<VertexPoint>,
    val edges: List<EdgeMeasurement>,
    val diagonals: List<DiagonalMeasurement>,
    val cornerAngles: List<CornerAngleInfo>,
    val curveStats: CurvedBoundaryStats,
    val areaSqFt: Double,
    val perimeterFt: Double,
    val dagNumber: String,
    val khatianNumber: String,
    val ownerName: String,
    val sourceName: String,
    val shoelaceAreaSqFt: Double = areaSqFt,
    val triangulatedAreaSqFt: Double = areaSqFt,
    val areaDiscrepancySqFt: Double = 0.0,
    val closureErrorFt: Double = 0.0,
    val areaSqMeters: Double = areaSqFt / LandCalculators.SQ_FT_PER_SQ_METER,
    val areaHatSq: Double = areaSqFt / LandCalculators.SQ_FT_PER_SQ_HAT
) {
    val areaDecimal: Double get() = areaSqFt / LandCalculators.SQ_FT_PER_DECIMAL
    val areaKatha: Double get() = areaSqFt / LandCalculators.SQ_FT_PER_KATHA_BD
    val areaBigha: Double get() = areaSqFt / LandCalculators.SQ_FT_PER_BIGHA_BD
    val areaAcre: Double get() = areaSqFt / LandCalculators.SQ_FT_PER_ACRE
    val perimeterLinks: Double get() = perimeterFt / 0.66
}

object DemarcationReportEngine {

    private val MC = MathContext.DECIMAL128
    private const val FT_PER_METER = 3.280839895

    fun formatFeetInchesDisplay(feet: Double, useBanglaDigits: Boolean = true): String {
        val totalInches = (feet.coerceAtLeast(0.0) * 12.0).roundToInt()
        val ft = totalInches / 12
        val inches = totalInches % 12
        val raw = "$ft'-$inches\""
        return if (useBanglaDigits) LandCalculators.toBanglaDigits(raw) else raw
    }

    private fun fmtNum(v: Double, prec: Int = 2, bangla: Boolean = true): String =
        LandCalculators.formatNumber(v, prec, bangla)

    private fun vertexName(index: Int): String {
        return if (index < 26) {
            ('A'.code + index).toChar().toString()
        } else {
            val first = ('A'.code + (index / 26) - 1).toChar()
            val second = ('A'.code + (index % 26)).toChar()
            "$first$second"
        }
    }

    /**
     * Analyzes normalized polygon from Mouza PDF or image at calibrated feet dimensions.
     */
    fun analyzeNormalizedPolygon(
        polygonNorm: List<Pair<Float, Float>>,
        pageFtW: Double,
        pageFtH: Double,
        feetPerInch: Double,
        dagNumber: String = "",
        khatianNumber: String = "",
        ownerName: String = "",
        sourceName: String = "Mouza PDF"
    ): PlotGeometryAnalysis {
        val n = polygonNorm.size
        if (n < 3) {
            return emptyAnalysis(dagNumber, khatianNumber, ownerName, sourceName)
        }

        // Convert top-down normalized PDF/Image Y (0=top, 1=bottom) to upward Cartesian feet (North=up)
        // so screen projection (`offsetY - (yFt - minY) * scale`) and compass bearings align exactly with the map.
        val verts = polygonNorm.mapIndexed { idx, (nx, ny) ->
            VertexPoint(
                label = vertexName(idx),
                xFt = nx.toDouble() * pageFtW,
                yFt = (1.0 - ny.toDouble()) * pageFtH,
                normX = nx,
                normY = ny
            )
        }

        return computeAnalysisFromFeetVertices(
            vertices = verts,
            feetPerInch = feetPerInch,
            dagNumber = dagNumber,
            khatianNumber = khatianNumber,
            ownerName = ownerName,
            sourceName = sourceName
        )
    }

    /**
     * Analyzes Lat/Lon polygon from Real Satellite Map using WGS84 -> UTM Zone 46N metric projection.
     */
    fun analyzeLatLonPolygon(
        pointsLatLon: List<Pair<Double, Double>>,
        feetPerInch: Double = 330.0,
        dagNumber: String = "",
        khatianNumber: String = "",
        ownerName: String = "",
        sourceName: String = "Satellite Map"
    ): PlotGeometryAnalysis {
        val n = pointsLatLon.size
        if (n < 3) {
            return emptyAnalysis(dagNumber, khatianNumber, ownerName, sourceName)
        }

        val utmPts = pointsLatLon.map { (lat, lon) ->
            GisCoordinateEngine.latLonToUtm(lat, lon, forcedZone = 46)
        }
        val originE = utmPts.map { it.easting }.average()
        val originN = utmPts.map { it.northing }.average()

        val verts = pointsLatLon.mapIndexed { idx, (lat, lon) ->
            val u = utmPts[idx]
            val xFt = (u.easting - originE) * FT_PER_METER
            val yFt = (u.northing - originN) * FT_PER_METER
            VertexPoint(
                label = vertexName(idx),
                xFt = xFt,
                yFt = yFt,
                lat = lat,
                lon = lon
            )
        }

        return computeAnalysisFromFeetVertices(
            vertices = verts,
            feetPerInch = feetPerInch,
            dagNumber = dagNumber,
            khatianNumber = khatianNumber,
            ownerName = ownerName,
            sourceName = sourceName
        )
    }

    private fun computeAnalysisFromFeetVertices(
        vertices: List<VertexPoint>,
        feetPerInch: Double,
        dagNumber: String,
        khatianNumber: String,
        ownerName: String,
        sourceName: String
    ): PlotGeometryAnalysis {
        val n = vertices.size
        val edges = mutableListOf<EdgeMeasurement>()
        var totalPerim = 0.0

        for (i in 0 until n) {
            val a = vertices[i]
            val b = vertices[(i + 1) % n]
            val dx = b.xFt - a.xFt
            val dy = b.yFt - a.yFt
            val lenFt = hypot(dx, dy)
            totalPerim += lenFt
            val bearing = ((Math.toDegrees(atan2(dx, dy)) + 360.0) % 360.0)
            edges.add(
                EdgeMeasurement(
                    fromLabel = a.label,
                    toLabel = b.label,
                    lengthFt = lenFt,
                    lengthLinks = lenFt / 0.66,
                    lengthMouzaInches = lenFt / feetPerInch.coerceAtLeast(1.0),
                    bearingDeg = bearing
                )
            )
        }

        // Compute High-Precision BigDecimal Shoelace area in Sq.Ft
        var crossSumBd = BigDecimal.ZERO
        for (i in 0 until n) {
            val a = vertices[i]
            val b = vertices[(i + 1) % n]
            val ax = BigDecimal.valueOf(a.xFt)
            val ay = BigDecimal.valueOf(a.yFt)
            val bx = BigDecimal.valueOf(b.xFt)
            val by = BigDecimal.valueOf(b.yFt)
            val term = ax.multiply(by, MC).subtract(bx.multiply(ay, MC), MC)
            crossSumBd = crossSumBd.add(term, MC)
        }
        val shoelaceAreaSqFt = crossSumBd.abs(MC).multiply(BigDecimal("0.5"), MC).toDouble()

        // Cross-check via Signed Fan Triangulation from Vertex 0 (also exact for simple polygons)
        val anchor = vertices[0]
        val x0 = BigDecimal.valueOf(anchor.xFt)
        val y0 = BigDecimal.valueOf(anchor.yFt)
        var triSignedBd = BigDecimal.ZERO
        for (i in 1 until n - 1) {
            val p1 = vertices[i]
            val p2 = vertices[i + 1]
            val ux = BigDecimal.valueOf(p1.xFt).subtract(x0, MC)
            val uy = BigDecimal.valueOf(p1.yFt).subtract(y0, MC)
            val vx = BigDecimal.valueOf(p2.xFt).subtract(x0, MC)
            val vy = BigDecimal.valueOf(p2.yFt).subtract(y0, MC)
            val cross = ux.multiply(vy, MC).subtract(uy.multiply(vx, MC), MC)
            triSignedBd = triSignedBd.add(cross.multiply(BigDecimal("0.5"), MC), MC)
        }
        val triangulatedAreaSqFt = triSignedBd.abs(MC).toDouble()
        val areaDiscrepancySqFt = abs(shoelaceAreaSqFt - triangulatedAreaSqFt)
        val areaSqFt = shoelaceAreaSqFt

        // Vector closure check along closed polygon leg deltas
        var sumDx = BigDecimal.ZERO
        var sumDy = BigDecimal.ZERO
        for (i in 0 until n) {
            val a = vertices[i]
            val b = vertices[(i + 1) % n]
            sumDx = sumDx.add(BigDecimal.valueOf(b.xFt).subtract(BigDecimal.valueOf(a.xFt), MC), MC)
            sumDy = sumDy.add(BigDecimal.valueOf(b.yFt).subtract(BigDecimal.valueOf(a.yFt), MC), MC)
        }
        val closureErrorFt = hypot(sumDx.toDouble(), sumDy.toDouble())

        // Diagonals
        val diagonals = mutableListOf<DiagonalMeasurement>()
        if (n == 4) {
            // Quadrilateral: exactly 2 opposite diagonals A-C and B-D
            val ac = hypot(vertices[2].xFt - vertices[0].xFt, vertices[2].yFt - vertices[0].yFt)
            val bd = hypot(vertices[3].xFt - vertices[1].xFt, vertices[3].yFt - vertices[1].yFt)
            diagonals.add(DiagonalMeasurement("A", "C", ac, ac / 0.66))
            diagonals.add(DiagonalMeasurement("B", "D", bd, bd / 0.66))
        } else if (n in 5..8) {
            for (i in 0 until n) {
                for (j in (i + 2) until n) {
                    if (i == 0 && j == n - 1) continue
                    val dist = hypot(vertices[j].xFt - vertices[i].xFt, vertices[j].yFt - vertices[i].yFt)
                    diagonals.add(DiagonalMeasurement(vertices[i].label, vertices[j].label, dist, dist / 0.66))
                }
            }
        } else if (n > 8) {
            // Pick major span diagonals (e.g. from 0 to n/2, etc.)
            val opp1 = n / 2
            val d1 = hypot(vertices[opp1].xFt - vertices[0].xFt, vertices[opp1].yFt - vertices[0].yFt)
            diagonals.add(DiagonalMeasurement(vertices[0].label, vertices[opp1].label, d1, d1 / 0.66))
            val q1 = n / 4
            val q3 = (n * 3) / 4
            val d2 = hypot(vertices[q3].xFt - vertices[q1].xFt, vertices[q3].yFt - vertices[q1].yFt)
            diagonals.add(DiagonalMeasurement(vertices[q1].label, vertices[q3].label, d2, d2 / 0.66))
        }

        // Corner interior angles
        val cornerAngles = mutableListOf<CornerAngleInfo>()
        for (i in 0 until n) {
            val prev = vertices[(i - 1 + n) % n]
            val curr = vertices[i]
            val next = vertices[(i + 1) % n]
            val v1x = prev.xFt - curr.xFt
            val v1y = prev.yFt - curr.yFt
            val v2x = next.xFt - curr.xFt
            val v2y = next.yFt - curr.yFt
            val dot = v1x * v2x + v1y * v2y
            val cross = v1x * v2y - v1y * v2x
            var deg = Math.toDegrees(atan2(abs(cross), dot))
            if (deg < 0.0) deg += 360.0
            cornerAngles.add(CornerAngleInfo(curr.label, deg))
        }

        // Curved / Irregular boundary analysis
        val segmentLengths = edges.map { it.lengthFt }
        val avgLen = if (segmentLengths.isNotEmpty()) segmentLengths.average() else 0.0
        val shortBends = segmentLengths.count { it < avgLen * 0.45 && it < 35.0 }
        val isCurved = n >= 6 || shortBends >= 3
        val firstToLastChord = if (n >= 4) {
            val half = n / 2
            hypot(vertices[half].xFt - vertices[0].xFt, vertices[half].yFt - vertices[0].yFt)
        } else 0.0
        val halfPerim = edges.take(n / 2).sumOf { it.lengthFt }
        val sinuosity = if (firstToLastChord > 1.0) halfPerim / firstToLastChord else 1.0

        val curveStats = CurvedBoundaryStats(
            totalCurvedLengthFt = totalPerim,
            directChordFt = firstToLastChord,
            sinuosityRatio = sinuosity,
            segmentCount = n,
            segmentLengthsFt = segmentLengths,
            isCurvedBoundary = isCurved
        )

        return PlotGeometryAnalysis(
            vertices = vertices,
            edges = edges,
            diagonals = diagonals,
            cornerAngles = cornerAngles,
            curveStats = curveStats,
            areaSqFt = areaSqFt,
            perimeterFt = totalPerim,
            dagNumber = dagNumber,
            khatianNumber = khatianNumber,
            ownerName = ownerName,
            sourceName = sourceName,
            shoelaceAreaSqFt = shoelaceAreaSqFt,
            triangulatedAreaSqFt = triangulatedAreaSqFt,
            areaDiscrepancySqFt = areaDiscrepancySqFt,
            closureErrorFt = closureErrorFt,
            areaSqMeters = areaSqFt / LandCalculators.SQ_FT_PER_SQ_METER,
            areaHatSq = areaSqFt / LandCalculators.SQ_FT_PER_SQ_HAT
        )
    }

    private fun emptyAnalysis(
        dagNumber: String,
        khatianNumber: String,
        ownerName: String,
        sourceName: String
    ) = PlotGeometryAnalysis(
        vertices = emptyList(),
        edges = emptyList(),
        diagonals = emptyList(),
        cornerAngles = emptyList(),
        curveStats = CurvedBoundaryStats(0.0, 0.0, 1.0, 0, emptyList(), false),
        areaSqFt = 0.0,
        perimeterFt = 0.0,
        dagNumber = dagNumber,
        khatianNumber = khatianNumber,
        ownerName = ownerName,
        sourceName = sourceName
    )

    /**
     * Renders an authentic Amin Field-Sketch Demarcation Vector Panel (কলম ও পেন্সিল মাঠ পর্যায়ের নকশা):
     * cream field-book sheet, soft pencil grid & diagonals, fountain-pen ink plot outline with hand-drafted
     * corner over-ticks, foot-inch dimension callouts, open pen vertex circles, compass North arrow & scale bar.
     */
    fun drawCleanDemarcationVectorPanel(
        canvas: Canvas,
        panelRect: RectF,
        analysis: PlotGeometryAnalysis,
        scaleLabel: String,
        title: String = "মাঠ পর্যায়ের নকশা (কলম ও পেন্সিল স্কেচ)",
        showDiagonals: Boolean = true,
        useBanglaDigits: Boolean = true,
        enableWatermark: Boolean = false
    ) {
        val bgPaint = Paint().apply { color = Color.parseColor("#FCF8EC") }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2B2620")
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
        }
        val innerFramePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8C7A5B")
            style = Paint.Style.STROKE
            strokeWidth = 1.1f
        }
        val gridPaint = Paint().apply {
            color = Color.argb(65, 168, 158, 134)
            strokeWidth = 1.0f
        }
        canvas.drawRoundRect(panelRect, 10f, 10f, bgPaint)
        canvas.drawRoundRect(panelRect, 10f, 10f, borderPaint)
        canvas.drawRoundRect(
            RectF(panelRect.left + 6f, panelRect.top + 6f, panelRect.right - 6f, panelRect.bottom - 6f),
            8f,
            8f,
            innerFramePaint
        )

        // Subtle field-book pencil graph grid
        var gx = panelRect.left + 32f
        while (gx < panelRect.right - 14f) {
            canvas.drawLine(gx, panelRect.top + 68f, gx, panelRect.bottom - 26f, gridPaint)
            gx += 44f
        }
        var gy = panelRect.top + 72f
        while (gy < panelRect.bottom - 24f) {
            canvas.drawLine(panelRect.left + 16f, gy, panelRect.right - 16f, gy, gridPaint)
            gy += 44f
        }

        // Clean ink header
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 23f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#57534E")
            textSize = 15f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        canvas.drawText(title, panelRect.left + 22f, panelRect.top + 34f, headerPaint)
        val dagKhatTxt = buildString {
            if (analysis.dagNumber.isNotBlank()) append("দাগ নং: ${analysis.dagNumber}   |   ")
            if (analysis.khatianNumber.isNotBlank()) append("খতিয়ান: ${analysis.khatianNumber}   |   ")
            append("স্কেল: $scaleLabel")
        }
        canvas.drawText(dagKhatTxt, panelRect.left + 22f, panelRect.top + 56f, subHeaderPaint)
        canvas.drawLine(
            panelRect.left + 18f,
            panelRect.top + 64f,
            panelRect.right - 88f,
            panelRect.top + 64f,
            Paint().apply { color = Color.argb(90, 100, 90, 70); strokeWidth = 1.2f }
        )

        val verts = analysis.vertices
        if (verts.size < 3) return

        // Compute fit bounding box
        val minX = verts.minOf { it.xFt }
        val maxX = verts.maxOf { it.xFt }
        val minY = verts.minOf { it.yFt }
        val maxY = verts.maxOf { it.yFt }
        val spanX = (maxX - minX).coerceAtLeast(1.0)
        val spanY = (maxY - minY).coerceAtLeast(1.0)

        val plotAreaRect = RectF(
            panelRect.left + 44f,
            panelRect.top + 82f,
            panelRect.right - 44f,
            panelRect.bottom - 52f
        )
        val scale = min(plotAreaRect.width() / spanX, plotAreaRect.height() / spanY) * 0.78
        val plotW = spanX * scale
        val plotH = spanY * scale
        val offsetX = plotAreaRect.centerX() - (plotW / 2.0)
        val offsetY = plotAreaRect.centerY() + (plotH / 2.0)

        fun toScreen(pt: VertexPoint): Pair<Float, Float> {
            val sx = (offsetX + (pt.xFt - minX) * scale).toFloat()
            val sy = (offsetY - (pt.yFt - minY) * scale).toFloat()
            return sx to sy
        }

        val screenPts = verts.map { toScreen(it) }

        // Soft graphite pencil diagonals (like Amin's pencil construction lines)
        if (showDiagonals && analysis.diagonals.isNotEmpty()) {
            val pencilDiagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(175, 110, 96, 78)
                strokeWidth = 2.0f
                style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(11f, 7f), 0f)
            }
            val diagTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6D4C2F")
                textSize = 15f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val diagHaloPaint = Paint(diagTextPaint).apply {
                color = Color.parseColor("#FCF8EC")
                style = Paint.Style.STROKE
                strokeWidth = 4.5f
            }

            analysis.diagonals.take(4).forEach { diag ->
                val p1 = verts.indexOfFirst { it.label == diag.fromLabel }.takeIf { it >= 0 }?.let { screenPts[it] }
                val p2 = verts.indexOfFirst { it.label == diag.toLabel }.takeIf { it >= 0 }?.let { screenPts[it] }
                if (p1 != null && p2 != null) {
                    canvas.drawLine(p1.first, p1.second, p2.first, p2.second, pencilDiagPaint)
                    val mx = (p1.first + p2.first) / 2f
                    val my = (p1.second + p2.second) / 2f
                    val lbl = "${diag.displayLabel}: ${formatFeetInchesDisplay(diag.lengthFt, useBanglaDigits)}"
                    canvas.drawText(lbl, mx, my - 6f, diagHaloPaint)
                    canvas.drawText(lbl, mx, my - 6f, diagTextPaint)
                }
            }
        }

        // Polygon light pencil shading + double-pass fountain-pen boundary outline
        val polyPath = Path()
        screenPts.forEachIndexed { idx, (sx, sy) ->
            if (idx == 0) polyPath.moveTo(sx, sy) else polyPath.lineTo(sx, sy)
        }
        polyPath.close()

        val pencilShadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(18, 87, 83, 78)
            style = Paint.Style.FILL
        }
        val pencilUnderlayStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(75, 100, 95, 86)
            strokeWidth = 6.2f
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
        val penInkStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B263B") // Fountain-pen deep blue-black ink
            strokeWidth = 3.6f
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawPath(polyPath, pencilShadePaint)
        canvas.drawPath(polyPath, pencilUnderlayStroke)
        canvas.drawPath(polyPath, penInkStroke)

        // Subtle hand-drafted corner tick over-extensions at each segment end
        val overTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(115, 71, 68, 62)
            strokeWidth = 1.3f
            strokeCap = Paint.Cap.ROUND
        }

        // Red-ink & pencil dimension callouts (e.g., ৬৭'-২")
        val redDimLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(165, 166, 38, 38)
            strokeWidth = 1.5f
            style = Paint.Style.STROKE
        }
        val edgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#991B1B")
            textSize = 17.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val edgeStrokePaint = Paint(edgeTextPaint).apply {
            color = Color.parseColor("#FCF8EC")
            style = Paint.Style.STROKE
            strokeWidth = 4.5f
        }

        val rawCx = screenPts.map { it.first }.average().toFloat()
        val rawCy = screenPts.map { it.second }.average().toFloat()

        for (i in screenPts.indices) {
            val j = (i + 1) % screenPts.size
            val sA = screenPts[i]
            val sB = screenPts[j]
            val dx = sB.first - sA.first
            val dy = sB.second - sA.second
            val segLen = hypot(dx, dy).coerceAtLeast(1f)
            val ux = dx / segLen
            val uy = dy / segLen
            // Hand-sketched pencil corner extensions (7px beyond vertex along edge tangent)
            canvas.drawLine(sA.first - ux * 7f, sA.second - uy * 7f, sA.first, sA.second, overTickPaint)
            canvas.drawLine(sB.first, sB.second, sB.first + ux * 7f, sB.second + uy * 7f, overTickPaint)

            // Normal pointing outward from centroid
            var nx = -uy
            var ny = ux
            val mx = (sA.first + sB.first) / 2f
            val my = (sA.second + sB.second) / 2f
            if ((mx - rawCx) * nx + (my - rawCy) * ny < 0f) {
                nx = -nx; ny = -ny
            }
            val dimOffset = 15f
            val dAx = sA.first + nx * dimOffset
            val dAy = sA.second + ny * dimOffset
            val dBx = sB.first + nx * dimOffset
            val dBy = sB.second + ny * dimOffset
            if (segLen > 32f) {
                canvas.drawLine(dAx, dAy, dBx, dBy, redDimLinePaint)
                canvas.drawLine(sA.first, sA.second, dAx, dAy, redDimLinePaint)
                canvas.drawLine(sB.first, sB.second, dBx, dBy, redDimLinePaint)
            }

            val edge = analysis.edges.getOrNull(i)
            val lbl = if (edge != null) formatFeetInchesDisplay(edge.lengthFt, useBanglaDigits) else ""
            var ang = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
            if (ang > 90f) ang -= 180f
            if (ang < -90f) ang += 180f

            val lx = mx + nx * (dimOffset + 11f)
            val ly = my + ny * (dimOffset + 11f)
            canvas.save()
            canvas.translate(lx, ly)
            canvas.rotate(ang)
            canvas.drawText(lbl, 0f, 4f, edgeStrokePaint)
            canvas.drawText(lbl, 0f, 4f, edgeTextPaint)
            canvas.restore()
        }

        // Hand-sketched corner markers: open circle + center pen dot + vertex letter (A, B, C...)
        val vertexInnerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FCF8EC")
            style = Paint.Style.FILL
        }
        val vertexRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B263B")
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
        }
        val vertexDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#991B1B")
            style = Paint.Style.FILL
        }
        val vertexLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 18f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val vertexLabelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FCF8EC")
        }

        val polyCentroidX = rawCx
        val polyCentroidY = rawCy

        screenPts.forEachIndexed { idx, (sx, sy) ->
            canvas.drawCircle(sx, sy, 7.2f, vertexInnerBg)
            canvas.drawCircle(sx, sy, 7.2f, vertexRingPaint)
            canvas.drawCircle(sx, sy, 2.8f, vertexDotPaint)

            val dx = sx - polyCentroidX
            val dy = sy - polyCentroidY
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            val lx = sx + (dx / dist) * 28f
            val ly = sy + (dy / dist) * 28f

            val lbl = verts[idx].label
            canvas.drawCircle(lx, ly - 5f, 12.5f, vertexLabelBgPaint)
            canvas.drawCircle(lx, ly - 5f, 12.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#475569"); style = Paint.Style.STROKE; strokeWidth = 1.4f
            })
            canvas.drawText(lbl, lx, ly + 1f, vertexLabelPaint)
        }

        // Clean Pen-Ruled Interior Area Label (authentic field notebook style, not neon pill)
        val areaText = "${fmtNum(analysis.areaDecimal, 2, useBanglaDigits)} শতক (${fmtNum(analysis.areaKatha, 2, useBanglaDigits)} কাঠা)"
        val areaBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B263B")
            textSize = 20f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val boxBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(232, 252, 248, 236)
        }
        val boxBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B263B")
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
        }
        val tw = areaBadgePaint.measureText(areaText)
        val pillRect = RectF(
            polyCentroidX - tw / 2f - 16f,
            polyCentroidY - 19f,
            polyCentroidX + tw / 2f + 16f,
            polyCentroidY + 13f
        )
        canvas.drawRoundRect(pillRect, 6f, 6f, boxBgPaint)
        canvas.drawRoundRect(pillRect, 6f, 6f, boxBorderPaint)
        canvas.drawText(areaText, polyCentroidX, polyCentroidY + 4f, areaBadgePaint)

        // North Arrow
        drawNorthArrow(canvas, panelRect.right - 46f, panelRect.top + 46f)

        // Scale bar + pen/pencil legend
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1B263B"); strokeWidth = 2.6f }
        val barText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#44403C")
            textSize = 13f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val barLenPx = 80f
        val barFeet = (barLenPx / scale).roundToInt().coerceAtLeast(1)
        val bx = panelRect.left + 24f
        val by = panelRect.bottom - 16f
        canvas.drawLine(bx, by, bx + barLenPx, by, barPaint)
        canvas.drawLine(bx, by - 5f, bx, by + 5f, barPaint)
        canvas.drawLine(bx + barLenPx, by - 5f, bx + barLenPx, by + 5f, barPaint)
        canvas.drawText("০", bx - 4f, by - 8f, barText)
        canvas.drawText("${fmtNum(barFeet.toDouble(), 0, useBanglaDigits)} ফুট", bx + barLenPx - 16f, by - 8f, barText)

        val legendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#57534E")
            textSize = 13f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(
            "সীমানা = কলম কালি  •  দৈর্ঘ্য = লাল  •  কর্ণ = পেন্সিল",
            panelRect.right - 20f,
            panelRect.bottom - 16f,
            legendPaint
        )

        if (enableWatermark) {
            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(22, 68, 64, 60)
                textSize = 42f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.save()
            canvas.rotate(-25f, panelRect.centerX(), panelRect.centerY())
            canvas.drawText("ভূমি সেবা ডিজিটাল", panelRect.centerX(), panelRect.centerY() + 60f, wmPaint)
            canvas.restore()
        }
    }

    private fun drawPanelRulerTicks(canvas: Canvas, rect: RectF, useBanglaDigits: Boolean) {
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            strokeWidth = 1.4f
        }
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 11f
            textAlign = Paint.Align.CENTER
        }
        val usableW = (rect.width() - 80f).coerceAtLeast(100f)
        val startX = rect.left + 40f
        val yTop = rect.bottom - 34f
        for (inch in 0..7) {
            val x = startX + (inch / 7f) * usableW
            canvas.drawLine(x, yTop, x, yTop + 6f, tickPaint)
            val lbl = if (useBanglaDigits) LandCalculators.toBanglaDigits("$inch\"") else "$inch\""
            canvas.drawText(lbl, x, yTop - 3f, numPaint)
        }
    }

    fun buildCroppedPlotInsetBitmap(
        sourceBitmap: Bitmap,
        polygonNorm: List<Pair<Float, Float>>,
        dagLabel: String = "",
        sizePx: Int = 520
    ): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        val w = sourceBitmap.width.toFloat().coerceAtLeast(1f)
        val h = sourceBitmap.height.toFloat().coerceAtLeast(1f)
        val minX = (polygonNorm.minOfOrNull { it.first } ?: 0.2f).coerceIn(0f, 1f)
        val maxX = (polygonNorm.maxOfOrNull { it.first } ?: 0.8f).coerceIn(0f, 1f)
        val minY = (polygonNorm.minOfOrNull { it.second } ?: 0.2f).coerceIn(0f, 1f)
        val maxY = (polygonNorm.maxOfOrNull { it.second } ?: 0.8f).coerceIn(0f, 1f)
        val padX = ((maxX - minX) * 0.45f).coerceAtLeast(0.08f)
        val padY = ((maxY - minY) * 0.45f).coerceAtLeast(0.08f)
        val srcRect = android.graphics.Rect(
            ((minX - padX).coerceAtLeast(0f) * w).toInt(),
            ((minY - padY).coerceAtLeast(0f) * h).toInt(),
            ((maxX + padX).coerceAtMost(1f) * w).toInt().coerceAtLeast(1),
            ((maxY + padY).coerceAtMost(1f) * h).toInt().coerceAtLeast(1)
        )
        val dstRect = RectF(10f, 10f, sizePx - 10f, sizePx - 10f)
        canvas.drawBitmap(sourceBitmap, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))

        if (polygonNorm.size >= 3) {
            val path = Path()
            val sw = (srcRect.width()).toFloat().coerceAtLeast(1f)
            val sh = (srcRect.height()).toFloat().coerceAtLeast(1f)
            polygonNorm.forEachIndexed { idx, (nx, ny) ->
                val px = dstRect.left + ((nx * w - srcRect.left) / sw) * dstRect.width()
                val py = dstRect.top + ((ny * h - srcRect.top) / sh) * dstRect.height()
                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(45, 220, 38, 38); style = Paint.Style.FILL
            })
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111827"); style = Paint.Style.STROKE; strokeWidth = 4f
            })
        }
        if (dagLabel.isNotBlank()) {
            val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F6B54")
            }
            canvas.drawRoundRect(RectF(16f, 16f, 170f, 50f), 8f, 8f, tagPaint)
            canvas.drawText("দাগ: $dagLabel", 26f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = 18f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            })
        }
        return out
    }

    private fun drawNorthArrow(canvas: Canvas, cx: Float, cy: Float) {
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F6B54") }
        val arrowStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F6B54")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F6B54")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val path = Path().apply {
            moveTo(cx, cy - 24f)
            lineTo(cx - 9f, cy + 8f)
            lineTo(cx, cy + 2f)
            close()
        }
        canvas.drawPath(path, arrowPaint)
        val pathRight = Path().apply {
            moveTo(cx, cy - 24f)
            lineTo(cx + 9f, cy + 8f)
            lineTo(cx, cy + 2f)
            close()
        }
        canvas.drawPath(pathRight, arrowStroke)
        canvas.drawCircle(cx, cy + 2f, 18f, Paint().apply {
            color = Color.argb(30, 15, 107, 84); style = Paint.Style.STROKE; strokeWidth = 1.2f
        })
        canvas.drawText("N / উ", cx, cy + 22f, textPaint)
    }

    /**
     * Builds the combined Side-by-Side Dual Sheet:
     * Left side: Annotated Mouza/Satellite crop
     * Right side: Clean Customer Demarcation Naksha
     * Bottom strip: Arm-to-arm table, Diagonals & Corner Angles table, Curved Boundary breakdown, Surveyor card
     */
    fun buildDualSideBySideBitmap(
        context: Context,
        mouzaCropBitmap: Bitmap,
        analysis: PlotGeometryAnalysis,
        scale: MouzaScale,
        surveyorProfile: SurveyorProfile
    ): Bitmap {
        val sheetW = 2400
        val sheetH = 1600
        val bmp = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#FAF8F5"))

        // Top Header
        val headerH = 110f
        val headerPaint = Paint().apply { color = Color.parseColor("#0F6B54") }
        canvas.drawRect(0f, 0f, sheetW.toFloat(), headerH, headerPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D1FAE5")
            textSize = 19f
        }
        canvas.drawText("ভূমি সেবা ডিজিটাল • যৌথ মৌজা নকশা ও গ্রাহক ডিমার্কেশন শিট", 44f, 52f, titlePaint)
        val metaTop = buildString {
            if (analysis.dagNumber.isNotBlank()) append("দাগ: ${analysis.dagNumber}   |   ")
            if (analysis.khatianNumber.isNotBlank()) append("খতিয়ান: ${analysis.khatianNumber}   |   ")
            if (analysis.ownerName.isNotBlank()) append("মালিক: ${analysis.ownerName}   |   ")
            append("স্কেল: ${scale.labelBn} (${scale.ratioLabel})   |   উৎস: ${analysis.sourceName}")
        }
        canvas.drawText(metaTop, 44f, 88f, subtitlePaint)

        // Middle Dual Pane: Left = Mouza Crop, Right = Vector Demarcation
        val dualTop = headerH + 20f
        val dualH = 880f
        val halfW = (sheetW - 60f) / 2f

        // LEFT PANE: Mouza Crop
        val leftRect = RectF(20f, dualTop, 20f + halfW, dualTop + dualH)
        val paneBorder = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRoundRect(leftRect, 14f, 14f, Paint().apply { color = Color.WHITE })
        canvas.drawRoundRect(leftRect, 14f, 14f, paneBorder)

        // Draw crop inside left pane
        val pad = 12f
        val cropDrawRect = RectF(leftRect.left + pad, leftRect.top + 46f, leftRect.right - pad, leftRect.bottom - pad)
        val bmpW = mouzaCropBitmap.width.toFloat().coerceAtLeast(1f)
        val bmpH = mouzaCropBitmap.height.toFloat().coerceAtLeast(1f)
        val aspectBmp = bmpW / bmpH
        val aspectBox = cropDrawRect.width() / cropDrawRect.height()
        val fittedRect = if (aspectBmp > aspectBox) {
            val h = cropDrawRect.width() / aspectBmp
            val t = cropDrawRect.centerY() - h / 2f
            RectF(cropDrawRect.left, t, cropDrawRect.right, t + h)
        } else {
            val w = cropDrawRect.height() * aspectBmp
            val l = cropDrawRect.centerX() - w / 2f
            RectF(l, cropDrawRect.top, l + w, cropDrawRect.bottom)
        }
        canvas.drawBitmap(mouzaCropBitmap, null, fittedRect, Paint(Paint.FILTER_BITMAP_FLAG))

        val paneTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F6B54")
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("১. মূল নকশা ক্রপ (${analysis.sourceName})", leftRect.left + 20f, leftRect.top + 32f, paneTitlePaint)

        // RIGHT PANE: Clean Pen/Pencil Field Sketch
        val rightRect = RectF(leftRect.right + 20f, dualTop, sheetW - 20f, dualTop + dualH)
        drawCleanDemarcationVectorPanel(
            canvas = canvas,
            panelRect = rightRect,
            analysis = analysis,
            scaleLabel = scale.ratioLabel,
            title = "২. মাঠ পর্যায়ের নকশা (কলম ও পেন্সিল স্কেচ)",
            showDiagonals = true
        )

        // BOTTOM DATA STRIP: Tables & Surveyor details
        val bottomTop = dualTop + dualH + 18f
        val bottomH = sheetH - bottomTop - 18f
        val bottomRect = RectF(20f, bottomTop, sheetW - 20f, bottomTop + bottomH)
        canvas.drawRoundRect(bottomRect, 14f, 14f, Paint().apply { color = Color.WHITE })
        canvas.drawRoundRect(bottomRect, 14f, 14f, paneBorder)

        drawTablesAndSurveyorCard(canvas, bottomRect, analysis, scale, surveyorProfile, context)

        return bmp
    }

    /**
     * Builds Authentic Field-Level Pen/Pencil Sketch Sheet ("১. মাঠ পর্যায়ের নকশা — কলম ও পেন্সিল স্কেচ").
     */
    fun buildCustomerDemarcationOnlyBitmap(
        context: Context,
        analysis: PlotGeometryAnalysis,
        scale: MouzaScale,
        surveyorProfile: SurveyorProfile
    ): Bitmap {
        val sheetW = 2200
        val sheetH = 1550
        val bmp = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#FAF6EA"))

        // Clean field-notebook pen header (no bulky neon banner)
        val hdrLine = Paint().apply { color = Color.parseColor("#1B263B"); strokeWidth = 2.5f }
        canvas.drawLine(28f, 98f, sheetW - 28f, 98f, hdrLine)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B263B")
            textSize = 31f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#57534E")
            textSize = 18f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        canvas.drawText("মাঠ পর্যায়ের জমি পরিমাপ ও ডিমার্কেশন স্কেচ (কলম ও পেন্সিল নকশা)", 36f, 48f, titlePaint)
        val metaTop = buildString {
            if (analysis.dagNumber.isNotBlank()) append("দাগ নং: ${analysis.dagNumber}   |   ")
            if (analysis.khatianNumber.isNotBlank()) append("খতিয়ান: ${analysis.khatianNumber}   |   ")
            if (analysis.ownerName.isNotBlank()) append("মালিক: ${analysis.ownerName}   |   ")
            append("স্কেল: ${scale.labelBn} (${scale.ratioLabel})")
        }
        canvas.drawText(metaTop, 36f, 82f, subtitlePaint)

        // Main Field-Sketch Drawing
        val drawRect = RectF(24f, 114f, sheetW - 24f, 1020f)
        drawCleanDemarcationVectorPanel(
            canvas = canvas,
            panelRect = drawRect,
            analysis = analysis,
            scaleLabel = scale.ratioLabel,
            title = "হাতে-আঁকা সীমানা, বাহু ও কর্ণ স্কেচ",
            showDiagonals = true
        )

        // Bottom Breakdown & Surveyor Sign-off
        val bottomRect = RectF(24f, 1040f, sheetW - 24f, sheetH - 24f)
        canvas.drawRoundRect(bottomRect, 12f, 12f, Paint().apply { color = Color.parseColor("#FCF8EC") })
        canvas.drawRoundRect(bottomRect, 12f, 12f, Paint().apply {
            color = Color.parseColor("#475569"); style = Paint.Style.STROKE; strokeWidth = 2.0f
        })

        drawTablesAndSurveyorCard(canvas, bottomRect, analysis, scale, surveyorProfile, context)

        return bmp
    }

    /**
     * Renders a compact square field-sketch bitmap from saved vertex coordinates (used in Report Studio inset).
     */
    fun buildMiniFieldSketchBitmap(
        verticesFt: List<SketchVertexFt>,
        dagLabel: String = "",
        areaDecimal: Double = 0.0,
        sizePx: Int = 520
    ): Bitmap? {
        if (verticesFt.size < 3) return null
        val verts = verticesFt.mapIndexed { idx, v ->
            VertexPoint(
                label = v.label.ifBlank { vertexName(idx) },
                xFt = v.xFt,
                yFt = v.yFt
            )
        }
        val analysis = computeAnalysisFromFeetVertices(
            vertices = verts,
            feetPerInch = 330.0,
            dagNumber = dagLabel,
            khatianNumber = "",
            ownerName = "",
            sourceName = "Field Sketch"
        )
        val effectiveAnalysis = if (areaDecimal > 0.0 && analysis.areaSqFt <= 0.0) {
            analysis.copy(areaSqFt = areaDecimal * LandCalculators.SQ_FT_PER_DECIMAL)
        } else analysis
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        drawCleanDemarcationVectorPanel(
            canvas = canvas,
            panelRect = RectF(4f, 4f, sizePx - 4f, sizePx - 4f),
            analysis = effectiveAnalysis,
            scaleLabel = "স্কেচ",
            title = if (dagLabel.isNotBlank()) "দাগ $dagLabel স্কেচ" else "মাঠ স্কেচ",
            showDiagonals = true
        )
        return out
    }

    /**
     * Renders `moza_report.png` style full measurement report
     * matching the layout of https://www.salam.whf.bz/moza_report.png
     */
    fun buildMozaReportBitmap(
        context: Context,
        analysis: PlotGeometryAnalysis,
        scale: MouzaScale,
        surveyorProfile: SurveyorProfile
    ): Bitmap {
        val sheetW = 1800
        val sheetH = 2500
        val bmp = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#FAF8F5"))

        // Top Govt / App Header Banner
        val headerH = 140f
        val headerPaint = Paint().apply { color = Color.parseColor("#0F6B54") }
        canvas.drawRect(0f, 0f, sheetW.toFloat(), headerH, headerPaint)

        val appTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val appSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D1FAE5")
            textSize = 21f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("ভূমি সেবা ডিজিটাল • মৌজা জমি পরিমাপ ও ডিমার্কেশন রিপোর্ট", sheetW / 2f, 54f, appTitlePaint)
        canvas.drawText("Moza Land Measurement & Arm-by-Arm Demarcation Report", sheetW / 2f, 92f, appSubPaint)

        // Metadata Ledger Card
        val metaRect = RectF(30f, headerH + 20f, sheetW - 30f, headerH + 190f)
        val metaBg = Paint().apply { color = Color.WHITE }
        val metaBorder = Paint().apply {
            color = Color.parseColor("#0F6B54"); style = Paint.Style.STROKE; strokeWidth = 2f
        }
        canvas.drawRoundRect(metaRect, 12f, 12f, metaBg)
        canvas.drawRoundRect(metaRect, 12f, 12f, metaBorder)

        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 20f
        }

        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        val col1 = metaRect.left + 24f
        val col2 = metaRect.left + 460f
        val col3 = metaRect.left + 920f
        val col4 = metaRect.left + 1340f

        var my = metaRect.top + 42f
        canvas.drawText("দাগ নং:", col1, my, lblPaint)
        canvas.drawText(analysis.dagNumber.ifBlank { "অনির্ধারিত" }, col1 + 80f, my, valPaint)

        canvas.drawText("খতিয়ান নং:", col2, my, lblPaint)
        canvas.drawText(analysis.khatianNumber.ifBlank { "অনির্ধারিত" }, col2 + 110f, my, valPaint)

        canvas.drawText("মালিক:", col3, my, lblPaint)
        canvas.drawText(analysis.ownerName.ifBlank { "অনির্ধারিত" }, col3 + 70f, my, valPaint)

        canvas.drawText("তারিখ:", col4, my, lblPaint)
        canvas.drawText(dateStr, col4 + 70f, my, valPaint)

        my += 52f
        canvas.drawText("স্কেল:", col1, my, lblPaint)
        canvas.drawText("${scale.labelBn} (${scale.ratioLabel})", col1 + 65f, my, valPaint)

        canvas.drawText("উৎস:", col2, my, lblPaint)
        canvas.drawText(analysis.sourceName, col2 + 60f, my, valPaint)

        canvas.drawText("সার্ভেয়ার:", col3, my, lblPaint)
        canvas.drawText(surveyorProfile.name.ifBlank { "Abdus Salam" }, col3 + 90f, my, valPaint)

        canvas.drawText("মোবাইল:", col4, my, lblPaint)
        canvas.drawText(surveyorProfile.phone.ifBlank { "01620230864" }, col4 + 85f, my, valPaint)

        // Middle Vector Demarcation Sketch
        val sketchRect = RectF(30f, metaRect.bottom + 20f, sheetW - 30f, metaRect.bottom + 840f)
        drawCleanDemarcationVectorPanel(
            canvas = canvas,
            panelRect = sketchRect,
            analysis = analysis,
            scaleLabel = scale.ratioLabel,
            title = "জমি ডিমার্কেশন নকশা স্কেচ (A, B, C, D... কোণা ও বাহু)",
            showDiagonals = true
        )

        // Tables & Breakdown
        val breakdownRect = RectF(30f, sketchRect.bottom + 20f, sheetW - 30f, sheetH - 30f)
        canvas.drawRoundRect(breakdownRect, 14f, 14f, metaBg)
        canvas.drawRoundRect(breakdownRect, 14f, 14f, metaBorder)

        drawTablesAndSurveyorCard(canvas, breakdownRect, analysis, scale, surveyorProfile, context)

        return bmp
    }

    private fun drawTablesAndSurveyorCard(
        canvas: Canvas,
        rect: RectF,
        analysis: PlotGeometryAnalysis,
        scale: MouzaScale,
        surveyorProfile: SurveyorProfile,
        context: Context
    ) {
        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F6B54")
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val tdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 17f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 1.2f
        }

        val colW = (rect.width() - 40f) / 3f
        val col1Left = rect.left + 20f
        val col2Left = col1Left + colW
        val col3Left = col2Left + colW

        // COLUMN 1: এক বাহু থেকে আরেক বাহু সঠিক পরিমাপ (Arm-to-Arm Edges)
        var y = rect.top + 34f
        canvas.drawText("এক বাহু থেকে আরেক বাহু পরিমাপ", col1Left, y, hdrPaint)
        y += 24f
        canvas.drawLine(col1Left, y, col1Left + colW - 20f, y, linePaint)
        y += 22f
        canvas.drawText("বাহু         ফুট          লিংক        নকশা (\")", col1Left, y, thPaint)
        y += 10f
        canvas.drawLine(col1Left, y, col1Left + colW - 20f, y, linePaint)
        y += 24f

        analysis.edges.take(10).forEach { edge ->
            val txt = String.format(
                Locale.US,
                "%-8s %-10.1f %-10.1f %.2f\"",
                edge.displayLabel, edge.lengthFt, edge.lengthLinks, edge.lengthMouzaInches
            )
            canvas.drawText(txt, col1Left, y, tdPaint)
            y += 24f
        }
        if (analysis.edges.size > 10) {
            canvas.drawText("... মোট ${analysis.edges.size}টি বাহু", col1Left, y, tdPaint)
        }

        // COLUMN 2: কোনা শেপ, কর্ণ ও আঁকাবাকা হিসাব (Diagonals, Angles, Curved)
        y = rect.top + 34f
        canvas.drawText("কোনা শেপ, কর্ণ ও আঁকাবাকা হিসাব", col2Left, y, hdrPaint)
        y += 24f
        canvas.drawLine(col2Left, y, col2Left + colW - 20f, y, linePaint)
        y += 22f

        canvas.drawText("১. কোনা/কর্ণ পরিমাপ (Diagonals):", col2Left, y, thPaint)
        y += 24f
        if (analysis.diagonals.isNotEmpty()) {
            analysis.diagonals.take(4).forEach { diag ->
                canvas.drawText("${diag.displayLabel}: ${String.format(Locale.US, "%.1f ফুট (%.1f লিংক)", diag.lengthFt, diag.lengthLinks)}", col2Left + 10f, y, tdPaint)
                y += 22f
            }
        } else {
            canvas.drawText("কর্ণ পরিমাপ প্রযোজ্য নয়", col2Left + 10f, y, tdPaint)
            y += 22f
        }

        y += 6f
        canvas.drawText("২. কোণ পরিমাপ (Interior Angles):", col2Left, y, thPaint)
        y += 24f
        val anglesStr = analysis.cornerAngles.take(6).joinToString("  ") { "${it.displayLabel}=${it.formattedDeg}" }
        canvas.drawText(anglesStr, col2Left + 10f, y, tdPaint)
        y += 26f

        canvas.drawText("৩. আঁকাবাকা সীমানা হিসাব:", col2Left, y, thPaint)
        y += 24f
        val curve = analysis.curveStats
        canvas.drawText("বক্র পরিধি: ${String.format(Locale.US, "%.1f ফুট (%.1f লিংক)", curve.totalCurvedLengthFt, curve.totalCurvedLengthFt / 0.66)}", col2Left + 10f, y, tdPaint)
        y += 22f
        if (curve.isCurvedBoundary) {
            canvas.drawText("সরলরেখা জ্যা: ${String.format(Locale.US, "%.1f ফুট", curve.directChordFt)} | অনুপাত: ${String.format(Locale.US, "%.2f", curve.sinuosityRatio)}", col2Left + 10f, y, tdPaint)
        } else {
            canvas.drawText("সরলরেখায় সীমানা পরিমাপকৃত", col2Left + 10f, y, tdPaint)
        }

        // COLUMN 3: জমির চূড়ান্ত পরিমাণ ও সার্ভেয়ার সনদ
        y = rect.top + 34f
        canvas.drawText("জমির পরিমাণ ও সার্ভেয়ার বিবরণ", col3Left, y, hdrPaint)
        y += 24f
        canvas.drawLine(col3Left, y, rect.right - 20f, y, linePaint)
        y += 26f

        val areaBoxPaint = Paint().apply { color = Color.parseColor("#ECFDF5") }
        val areaBoxBorder = Paint().apply {
            color = Color.parseColor("#059669"); style = Paint.Style.STROKE; strokeWidth = 1.5f
        }
        val areaBoxRect = RectF(col3Left, y, rect.right - 20f, y + 100f)
        canvas.drawRoundRect(areaBoxRect, 10f, 10f, areaBoxPaint)
        canvas.drawRoundRect(areaBoxRect, 10f, 10f, areaBoxBorder)

        val areaBigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#065F46")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            String.format(Locale.US, "মোট জমি: %.3f শতাংশ (%.2f কাঠা)", analysis.areaDecimal, analysis.areaKatha),
            col3Left + 16f,
            y + 36f,
            areaBigPaint
        )
        canvas.drawText(
            String.format(Locale.US, "বর্গফুট: %.2f Sq.Ft  |  বর্গমি: %.2f m²  |  বর্গহাত: %.1f", analysis.areaSqFt, analysis.areaSqMeters, analysis.areaHatSq),
            col3Left + 16f,
            y + 66f,
            tdPaint
        )
        canvas.drawText(
            String.format(Locale.US, "বিঘা: %.3f | একর: %.4f | ক্রস-চেক ত্রুটি: %.4f ft² (ক্লোজার %.4f')", analysis.areaBigha, analysis.areaAcre, analysis.areaDiscrepancySqFt, analysis.closureErrorFt),
            col3Left + 16f,
            y + 92f,
            Paint(tdPaint).apply { textSize = 13f }
        )

        y += 120f
        val surveyorName = surveyorProfile.name.ifBlank { "Abdus Salam" }
        val surveyorPhone = surveyorProfile.phone.ifBlank { "01620230864" }
        val surveyorEmail = surveyorProfile.email.ifBlank { "salam230864@gmail.com" }
        canvas.drawText("সার্ভেয়ার: $surveyorName", col3Left, y, thPaint)
        y += 22f
        canvas.drawText("মোবাইল: $surveyorPhone   |   Gmail: $surveyorEmail", col3Left, y, tdPaint)
        y += 24f

        val sealRect = RectF(col3Left, y, rect.right - 20f, y + 42f)
        canvas.drawRoundRect(sealRect, 8f, 8f, Paint().apply { color = Color.parseColor("#0F6B54") })
        val sealTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("ডিজিটাল ডিমার্কেশন প্রত্যায়িত • ভূমি সেবা ডিজিটাল", sealRect.centerX(), sealRect.centerY() + 6f, sealTextPaint)
    }
}
