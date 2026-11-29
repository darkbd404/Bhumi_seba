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
import com.example.model.SurveyorProfile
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
    DUAL_SIDE_BY_SIDE(
        "যৌথ ডুয়াল শিট (মৌজা ও ডিমার্কেশন পাশাপাশি)",
        "বাম পাশে মৌজা/স্যাটেলাইট ক্রপ + ডান পাশে নিট ডিমার্কেশন ভেক্টর নকশা ও মাপের তালিকা"
    ),
    DEMARCATION_ONLY(
        "শুধু ডিমার্কেশন নকশা (গ্রাহক কপি)",
        "গ্রাহকের জন্য আলাদা পরিচ্ছন্ন কোণা-বাহু-কর্ণ ডিমার্কেশন নকশা শিট"
    ),
    MOUZA_ONLY(
        "শুধু মৌজা / স্যাটেলাইট শিট",
        "দাগের সীমানাসহ মূল মৌজা বা স্যাটেলাইট ক্রপ শিট"
    ),
    MOUZA_REPORT(
        "মৌজা পরিমাপ রিপোর্ট (Moza Report)",
        "জমির পরিমাণ, দাগ, বাহু, শতক, দুরত্ব, কোনা শেপ ও আঁকাবাকা জায়গার হিসাব রিপোর্ট"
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
    val sourceName: String
) {
    val areaDecimal: Double get() = areaSqFt / LandCalculators.SQ_FT_PER_DECIMAL
    val areaKatha: Double get() = areaSqFt / LandCalculators.SQ_FT_PER_KATHA_BD
    val areaBigha: Double get() = areaSqFt / LandCalculators.SQ_FT_PER_BIGHA_BD
    val areaAcre: Double get() = areaSqFt / LandCalculators.SQ_FT_PER_ACRE
    val perimeterLinks: Double get() = perimeterFt / 0.66
}

object DemarcationReportEngine {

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

        val verts = polygonNorm.mapIndexed { idx, (nx, ny) ->
            VertexPoint(
                label = vertexName(idx),
                xFt = nx.toDouble() * pageFtW,
                yFt = ny.toDouble() * pageFtH,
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
     * Analyzes Lat/Lon polygon from Real Satellite Map.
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

        val centerLat = pointsLatLon.map { it.first }.average()
        val centerLon = pointsLatLon.map { it.second }.average()
        val cosLat = cos(Math.toRadians(centerLat))
        val ftPerDegLat = 111132.954 * 3.280839895
        val ftPerDegLon = 111412.84 * cosLat * 3.280839895

        val verts = pointsLatLon.mapIndexed { idx, (lat, lon) ->
            val xFt = (lon - centerLon) * ftPerDegLon
            val yFt = (lat - centerLat) * ftPerDegLat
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

        // Compute Shoelace area in Sq.Ft
        var crossSum = 0.0
        for (i in 0 until n) {
            val a = vertices[i]
            val b = vertices[(i + 1) % n]
            crossSum += (a.xFt * b.yFt - b.xFt * a.yFt)
        }
        val areaSqFt = abs(crossSum) * 0.5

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
            sourceName = sourceName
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
     * Renders a clean, crisp, high-contrast Customer Demarcation Vector Panel
     * with vertices A, B, C, D..., arm lengths, diagonals, angles, north arrow, and scale bar.
     */
    fun drawCleanDemarcationVectorPanel(
        canvas: Canvas,
        panelRect: RectF,
        analysis: PlotGeometryAnalysis,
        scaleLabel: String,
        title: String = "গ্রাহক ডিমার্কেশন নকশা (Customer Demarcation Naksha)",
        showDiagonals: Boolean = true
    ) {
        val bgPaint = Paint().apply { color = Color.parseColor("#FDFBF7") }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F6B54")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val gridPaint = Paint().apply {
            color = Color.parseColor("#EAE3D2")
            strokeWidth = 1f
        }
        canvas.drawRoundRect(panelRect, 16f, 16f, bgPaint)
        canvas.drawRoundRect(panelRect, 16f, 16f, borderPaint)

        // Subtle background grid
        var gx = panelRect.left + 30f
        while (gx < panelRect.right - 10f) {
            canvas.drawLine(gx, panelRect.top + 50f, gx, panelRect.bottom - 20f, gridPaint)
            gx += 40f
        }
        var gy = panelRect.top + 70f
        while (gy < panelRect.bottom - 20f) {
            canvas.drawLine(panelRect.left + 15f, gy, panelRect.right - 15f, gy, gridPaint)
            gy += 40f
        }

        // Panel header
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F6B54")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4A5568")
            textSize = 15f
        }
        canvas.drawText(title, panelRect.left + 22f, panelRect.top + 34f, headerPaint)
        val dagKhatTxt = buildString {
            if (analysis.dagNumber.isNotBlank()) append("দাগ: ${analysis.dagNumber}   ")
            if (analysis.khatianNumber.isNotBlank()) append("খতিয়ান: ${analysis.khatianNumber}   ")
            append("স্কেল: $scaleLabel")
        }
        canvas.drawText(dagKhatTxt, panelRect.left + 22f, panelRect.top + 56f, subHeaderPaint)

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
            panelRect.left + 40f,
            panelRect.top + 75f,
            panelRect.right - 40f,
            panelRect.bottom - 45f
        )
        val scale = min(plotAreaRect.width() / spanX, plotAreaRect.height() / spanY) * 0.82
        val plotW = spanX * scale
        val plotH = spanY * scale
        val offsetX = plotAreaRect.centerX() - (plotW / 2.0)
        val offsetY = plotAreaRect.centerY() + (plotH / 2.0) // Invert Y for Cartesian ground coordinates

        fun toScreen(pt: VertexPoint): Pair<Float, Float> {
            val sx = (offsetX + (pt.xFt - minX) * scale).toFloat()
            val sy = (offsetY - (pt.yFt - minY) * scale).toFloat()
            return sx to sy
        }

        val screenPts = verts.map { toScreen(it) }

        // Draw Diagonals (dashed golden/amber)
        if (showDiagonals && analysis.diagonals.isNotEmpty()) {
            val diagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D97706")
                strokeWidth = 2.4f
                style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
            }
            val diagTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#92400E")
                textSize = 15f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val diagStrokePaint = Paint(diagTextPaint).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 4f
            }

            analysis.diagonals.take(4).forEach { diag ->
                val p1 = verts.indexOfFirst { it.label == diag.fromLabel }.takeIf { it >= 0 }?.let { screenPts[it] }
                val p2 = verts.indexOfFirst { it.label == diag.toLabel }.takeIf { it >= 0 }?.let { screenPts[it] }
                if (p1 != null && p2 != null) {
                    canvas.drawLine(p1.first, p1.second, p2.first, p2.second, diagPaint)
                    val mx = (p1.first + p2.first) / 2f
                    val my = (p1.second + p2.second) / 2f
                    val lbl = "${diag.displayLabel}: ${diag.formattedFt}"
                    canvas.drawText(lbl, mx, my - 6f, diagStrokePaint)
                    canvas.drawText(lbl, mx, my - 6f, diagTextPaint)
                }
            }
        }

        // Draw Polygon fill and outline
        val polyPath = Path()
        screenPts.forEachIndexed { idx, (sx, sy) ->
            if (idx == 0) polyPath.moveTo(sx, sy) else polyPath.lineTo(sx, sy)
        }
        polyPath.close()

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(45, 15, 107, 84)
            style = Paint.Style.FILL
        }
        val edgeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F6B54")
            strokeWidth = 4.5f
            style = Paint.Style.STROKE
        }
        canvas.drawPath(polyPath, fillPaint)
        canvas.drawPath(polyPath, edgeStroke)

        // Draw Edge length labels
        val edgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#064E3B")
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val edgeStrokePaint = Paint(edgeTextPaint).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 4.5f
        }

        for (i in screenPts.indices) {
            val j = (i + 1) % screenPts.size
            val sA = screenPts[i]
            val sB = screenPts[j]
            val mx = (sA.first + sB.first) / 2f
            val my = (sA.second + sB.second) / 2f
            val edge = analysis.edges.getOrNull(i)
            val lbl = if (edge != null) "${edge.formattedFt}'" else ""
            var ang = Math.toDegrees(atan2((sB.second - sA.second).toDouble(), (sB.first - sA.first).toDouble())).toFloat()
            if (ang > 90f) ang -= 180f
            if (ang < -90f) ang += 180f

            canvas.save()
            canvas.translate(mx, my)
            canvas.rotate(ang)
            canvas.drawText(lbl, 0f, -12f, edgeStrokePaint)
            canvas.drawText(lbl, 0f, -12f, edgeTextPaint)
            canvas.restore()
        }

        // Draw Corner Vertices: Circle + Vertex Label (A, B, C...)
        val vertexCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D97706")
            style = Paint.Style.FILL
        }
        val vertexStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val vertexLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val vertexLabelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        }

        val polyCentroidX = screenPts.map { it.first }.average().toFloat()
        val polyCentroidY = screenPts.map { it.second }.average().toFloat()

        screenPts.forEachIndexed { idx, (sx, sy) ->
            canvas.drawCircle(sx, sy, 8.5f, vertexCirclePaint)
            canvas.drawCircle(sx, sy, 8.5f, vertexStrokePaint)

            // Offset label outward away from centroid
            val dx = sx - polyCentroidX
            val dy = sy - polyCentroidY
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            val lx = sx + (dx / dist) * 26f
            val ly = sy + (dy / dist) * 26f

            val lbl = verts[idx].label
            canvas.drawCircle(lx, ly - 5f, 13f, vertexLabelBgPaint)
            canvas.drawCircle(lx, ly - 5f, 13f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F6B54"); style = Paint.Style.STROKE; strokeWidth = 1.5f
            })
            canvas.drawText(lbl, lx, ly + 1f, vertexLabelPaint)
        }

        // Center Area Badge
        val areaText = String.format(Locale.US, "%.2f শতক (%.2f কাঠা)", analysis.areaDecimal, analysis.areaKatha)
        val areaBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F6B54")
        }
        val tw = areaBadgePaint.measureText(areaText)
        val pillRect = RectF(
            polyCentroidX - tw / 2f - 18f,
            polyCentroidY - 20f,
            polyCentroidX + tw / 2f + 18f,
            polyCentroidY + 14f
        )
        canvas.drawRoundRect(pillRect, 14f, 14f, pillBgPaint)
        canvas.drawText(areaText, polyCentroidX, polyCentroidY + 5f, areaBadgePaint)

        // North Arrow
        drawNorthArrow(canvas, panelRect.right - 48f, panelRect.top + 48f)

        // Scale bar
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F6B54"); strokeWidth = 3f }
        val barText = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#334155"); textSize = 13f }
        val barLenPx = 80f
        val barFeet = (barLenPx / scale).roundToInt()
        val bx = panelRect.left + 24f
        val by = panelRect.bottom - 16f
        canvas.drawLine(bx, by, bx + barLenPx, by, barPaint)
        canvas.drawLine(bx, by - 6f, bx, by + 6f, barPaint)
        canvas.drawLine(bx + barLenPx, by - 6f, bx + barLenPx, by + 6f, barPaint)
        canvas.drawText("০", bx - 4f, by - 8f, barText)
        canvas.drawText("$barFeet ফুট", bx + barLenPx - 16f, by - 8f, barText)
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
        canvas.drawText("১. মূল মৌজা নকশা ক্রপ (Annotated Mouza)", leftRect.left + 20f, leftRect.top + 32f, paneTitlePaint)

        // RIGHT PANE: Clean Vector Demarcation
        val rightRect = RectF(leftRect.right + 20f, dualTop, sheetW - 20f, dualTop + dualH)
        drawCleanDemarcationVectorPanel(
            canvas = canvas,
            panelRect = rightRect,
            analysis = analysis,
            scaleLabel = scale.ratioLabel,
            title = "২. গ্রাহক ডিমার্কেশন নকশা (Customer Demarcation)",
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
     * Builds Customer Demarcation-Only Sheet (Clean A4 Landscape Vector).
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
        canvas.drawColor(Color.parseColor("#FAF8F5"))

        // Header
        val headerPaint = Paint().apply { color = Color.parseColor("#0F6B54") }
        canvas.drawRect(0f, 0f, sheetW.toFloat(), 110f, headerPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D1FAE5")
            textSize = 19f
        }
        canvas.drawText("ভূমি সেবা ডিজিটাল • গ্রাহক জমি ডিমার্কেশন নকশা (Customer Demarcation Naksha)", 44f, 50f, titlePaint)
        val metaTop = buildString {
            if (analysis.dagNumber.isNotBlank()) append("দাগ নং: ${analysis.dagNumber}   |   ")
            if (analysis.khatianNumber.isNotBlank()) append("খতিয়ান: ${analysis.khatianNumber}   |   ")
            if (analysis.ownerName.isNotBlank()) append("মালিক: ${analysis.ownerName}   |   ")
            append("স্কেল: ${scale.labelBn} (${scale.ratioLabel})")
        }
        canvas.drawText(metaTop, 44f, 88f, subtitlePaint)

        // Main Vector Demarcation Drawing
        val drawRect = RectF(24f, 128f, sheetW - 24f, 1020f)
        drawCleanDemarcationVectorPanel(
            canvas = canvas,
            panelRect = drawRect,
            analysis = analysis,
            scaleLabel = scale.ratioLabel,
            title = "সীমানা ও কর্ণ পরিমাপ নকশা (Boundary & Diagonals)",
            showDiagonals = true
        )

        // Bottom Breakdown & Certification
        val bottomRect = RectF(24f, 1040f, sheetW - 24f, sheetH - 24f)
        canvas.drawRoundRect(bottomRect, 14f, 14f, Paint().apply { color = Color.WHITE })
        canvas.drawRoundRect(bottomRect, 14f, 14f, Paint().apply {
            color = Color.parseColor("#CBD5E1"); style = Paint.Style.STROKE; strokeWidth = 2.5f
        })

        drawTablesAndSurveyorCard(canvas, bottomRect, analysis, scale, surveyorProfile, context)

        return bmp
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
            String.format(Locale.US, "বর্গফুট: %.1f Sq.Ft   |   পরিসীমা: %.1f ফুট", analysis.areaSqFt, analysis.perimeterFt),
            col3Left + 16f,
            y + 74f,
            tdPaint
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
