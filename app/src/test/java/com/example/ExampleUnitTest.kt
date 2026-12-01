package com.example

import androidx.compose.ui.graphics.Color
import com.example.engine.LandCalculators
import com.example.engine.MouzaPdfEngine
import com.example.engine.PlotWallIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun landUnitConversions_areAccurate() {
        val oneAcre = LandCalculators.fromAcre(1.0)
        assertEquals(100.0, oneAcre.decimal, 0.001)
        assertEquals(43560.0, oneAcre.sqFeet, 0.01)
        assertEquals(60.5, oneAcre.katha, 0.001)
        assertEquals(3.025, oneAcre.bigha, 0.001)
    }

    @Test
    fun hissaCalculator_eightAnaIsHalf() {
        val ratio = LandCalculators.hissaToRatio(ana = 8, gonda = 0, kora = 0, kranti = 0, til = 0)
        assertEquals(0.5, ratio, 0.0001)
    }

    @Test
    fun faraizCalculator_allocatesFullEstate() {
        val shares = LandCalculators.calculateFaraiz(
            totalDecimal = 100.0,
            deceasedIsMale = true,
            hasSpouse = true,
            sons = 2,
            daughters = 1,
            hasFather = false,
            hasMother = true
        )
        val sum = shares.sumOf { it.totalDecimal }
        assertEquals(100.0, sum, 0.01)
        assertTrue(shares.any { it.relationBn.contains("পুত্র") })
    }

    @Test
    fun plotWallIndex_selectsExactPlotWithoutLeaking() {
        val w = 200
        val h = 200
        val wall = ByteArray(w * h)
        // Draw two sealed plot boxes: Plot 1 (20..100, 20..180) and Plot 2 (100..180, 20..180)
        for (x in 20..180) {
            wall[20 * w + x] = 1
            wall[180 * w + x] = 1
        }
        for (y in 20..180) {
            wall[y * w + 20] = 1
            wall[y * w + 100] = 1
            wall[y * w + 180] = 1
        }

        val index = PlotWallIndex(w, h, wall)
        val res = index.selectPlotAt(
            normX = 0.30f, // x = 60 (inside Plot 1)
            normY = 0.50f, // y = 100
            plotId = 1,
            plotIndex = 1,
            color = Color.Green,
            existingPlots = emptyList()
        )
        assertTrue(res is PlotWallIndex.TapResult.Success)
        val plot = (res as PlotWallIndex.TapResult.Success).plot
        // Interior of Plot 1 is (21..99) x (21..179) = 79 * 159 = 12,561 pixels
        assertEquals(79 * 159, plot.pixelCount)
    }

    @Test
    fun manualPolygonBuilder_computesPolygonInterior() {
        val poly = listOf(
            0.1f to 0.1f,
            0.5f to 0.1f,
            0.5f to 0.5f,
            0.1f to 0.5f
        )
        val plot = MouzaPdfEngine.buildManualPolygonPlot(
            normalizedPoints = poly,
            gridWidth = 100,
            gridHeight = 100,
            plotId = 1,
            plotIndex = 1,
            color = Color.Blue
        )
        // 40x40 square in 100x100 grid (~1600 px)
        assertTrue(plot.pixelCount in 1500..1700)
    }

    @Test
    fun lengthConverter_chainLinkFeetMatchesSurveyStandard() {
        val oneChain = LandCalculators.convertLength(1.0, com.example.engine.LengthUnit.CHAIN)
        assertEquals(66.0, oneChain[com.example.engine.LengthUnit.FEET] ?: 0.0, 0.001)
        assertEquals(100.0, oneChain[com.example.engine.LengthUnit.LINK] ?: 0.0, 0.001)
        assertEquals(22.0, oneChain[com.example.engine.LengthUnit.YARD] ?: 0.0, 0.001)
    }

    @Test
    fun mouzaPolygonAreaAndDistance_matchExactGeometry() {
        // 720 pts = 10 inches; at SCALE_16 (330 ft/inch) => 3300 x 3300 ft
        val square = listOf(
            0.0f to 0.0f,
            0.1f to 0.0f,
            0.1f to 0.1f,
            0.0f to 0.1f
        )
        val areaSqFt = MouzaPdfEngine.computePolygonAreaSqFeet(
            polygonNorm = square,
            pageWidthPts = 720,
            pageHeightPts = 720,
            scale = com.example.model.MouzaScale.SCALE_16
        )
        // Side is 1 inch = 330 ft => area = 330 * 330 = 108,900 sq ft
        assertEquals(108900.0, areaSqFt, 1.0)

        val sideFt = MouzaPdfEngine.computeDistanceFeet(
            p1Norm = 0.0f to 0.0f,
            p2Norm = 0.1f to 0.0f,
            pageWidthPts = 720,
            pageHeightPts = 720,
            scale = com.example.model.MouzaScale.SCALE_16
        )
        assertEquals(330.0, sideFt, 0.1)
    }

    @Test
    fun polygonDivider_boundaryMoveAndFitArea_achieveExactTargetDecimal() {
        val rect = listOf(
            com.example.model.PolygonVertex(0.0, 0.0),
            com.example.model.PolygonVertex(100.0, 0.0),
            com.example.model.PolygonVertex(100.0, 87.12),
            com.example.model.PolygonVertex(0.0, 87.12)
        )
        // Initial area = 8712 sq ft = 20.0 decimals
        assertEquals(20.0, com.example.engine.PolygonDividerEngine.polygonAreaSqFt(rect) / 435.6, 0.01)

        // Increase boundary edge 1 (+3.5 শতক) -> 23.5 শতক
        val grown = com.example.engine.PolygonDividerEngine.adjustBoundaryByTargetDeltaDecimal(
            poly = rect,
            edgeIndex = 1,
            deltaDecimal = 3.5
        )
        assertEquals(23.5, grown.areaAfterDecimal, 0.01)
        assertEquals(3.5, grown.achievedDeltaDecimal, 0.01)

        // Decrease boundary edge 2 (-2.5 শতক) -> 17.5 শতক
        val shrunk = com.example.engine.PolygonDividerEngine.adjustBoundaryByTargetDeltaDecimal(
            poly = rect,
            edgeIndex = 2,
            deltaDecimal = -2.5
        )
        assertEquals(17.5, shrunk.areaAfterDecimal, 0.01)

        // Fit 5.0 decimal parcel anchored at corner 0 strictly inside bounds
        val fitted = com.example.engine.PolygonDividerEngine.fitTargetRectangleParcel(
            boundsPoly = rect,
            targetDecimal = 5.0,
            anchorCornerIndex = 0,
            aspectRatio = 1.5
        )
        assertTrue(fitted.insideBounds)
        assertEquals(5.0, fitted.actualDecimal, 0.02)
        assertTrue(fitted.parcelVertices.all { it.x in -0.01..100.01 && it.y in -0.01..87.13 })
    }

    @Test
    fun documentEngine_bangabdaDateAndTakaWords_formatAccurately() {
        assertEquals("দশ লক্ষ পঁচিশ হাজার টাকা মাত্র", com.example.engine.DocumentAndReportEngine.takaToBanglaWords("10,25,000"))
        assertEquals("পাঁচ লক্ষ টাকা মাত্র", com.example.engine.DocumentAndReportEngine.takaToBanglaWords("৫০০০০০"))
        val bangabda = com.example.engine.DocumentAndReportEngine.formatBangabdaDate()
        assertTrue("Expected বঙ্গাব্দ in formatted date: $bangabda", bangabda.contains("বঙ্গাব্দ"))
    }

    @Test
    fun demarcationEngine_bigDecimalShoelaceMatchesTriangulation_andUtm46NWorks() {
        val pentagonNorm = listOf(
            0.20f to 0.20f,
            0.60f to 0.20f,
            0.70f to 0.45f,
            0.40f to 0.65f,
            0.15f to 0.45f
        )
        val analysis = com.example.engine.DemarcationReportEngine.analyzeNormalizedPolygon(
            polygonNorm = pentagonNorm,
            pageFtW = 500.0,
            pageFtH = 500.0,
            feetPerInch = 330.0,
            dagNumber = "1042",
            khatianNumber = "412",
            ownerName = "আব্দুস সালাম"
        )
        assertEquals(5, analysis.vertices.size)
        assertEquals(5, analysis.edges.size)
        assertEquals(5, analysis.diagonals.size)
        assertTrue("Shoelace and Triangulation discrepancy should be < 1e-4", analysis.areaDiscrepancySqFt < 1e-4)
        assertEquals(analysis.shoelaceAreaSqFt, analysis.triangulatedAreaSqFt, 1e-4)
        assertTrue(analysis.areaSqMeters > 0.0 && analysis.areaHatSq > 0.0)

        // UTM Zone 46N Lat/Lon polygon around Gazipur/Pubail
        val latLonPoly = listOf(
            23.93010 to 90.47110,
            23.93010 to 90.47140,
            23.92980 to 90.47140,
            23.92980 to 90.47110
        )
        val utmAnalysis = com.example.engine.DemarcationReportEngine.analyzeLatLonPolygon(
            pointsLatLon = latLonPoly,
            dagNumber = "205",
            sourceName = "Satellite Map"
        )
        assertEquals(4, utmAnalysis.vertices.size)
        assertTrue("Expected realistic decimal area > 20", utmAnalysis.areaDecimal in 20.0..30.0)
        assertTrue(utmAnalysis.areaDiscrepancySqFt < 1e-4)
    }

    @Test
    fun mouzaScalePresets_andSpatialExporters_produceValidOutputs() {
        assertEquals(16.0, com.example.model.MouzaScale.SCALE_1_16FT.feetPerInch, 0.001)
        assertEquals(20.0, com.example.model.MouzaScale.SCALE_1_20FT.feetPerInch, 0.001)
        assertEquals(32.0, com.example.model.MouzaScale.SCALE_1_32FT.feetPerInch, 0.001)

        val pts = listOf(
            23.8100 to 90.4120,
            23.8100 to 90.4125,
            23.8104 to 90.4125,
            23.8104 to 90.4120
        )
        val meta = com.example.engine.KmzDemarcationMetadata(dagNumber = "1042")
        val geoJson = com.example.engine.SpatialParcelEngine.buildGeoJsonString(pts, meta)
        val kml = com.example.engine.SpatialParcelEngine.buildKmlString(pts, meta)
        val dxf = com.example.engine.SpatialParcelEngine.buildDxfString(pts, meta)

        assertTrue(geoJson.contains("\"FeatureCollection\"") && geoJson.contains("1042"))
        assertTrue(kml.contains("<kml") && kml.contains("<Polygon>"))
        assertTrue(dxf.contains("LWPOLYLINE") && dxf.contains("EOF"))
    }

    @Test
    fun demarcationPolygon_preservesNorthUpYOrientation_andExportModesOrder() {
        val rectNorm = listOf(
            0.20f to 0.20f, // Top-Left (should have higher yFt)
            0.70f to 0.20f, // Top-Right
            0.70f to 0.70f, // Bottom-Right (should have lower yFt)
            0.20f to 0.70f  // Bottom-Left
        )
        val analysis = com.example.engine.DemarcationReportEngine.analyzeNormalizedPolygon(
            polygonNorm = rectNorm,
            pageFtW = 1000.0,
            pageFtH = 1000.0,
            feetPerInch = 330.0
        )
        assertTrue(
            "Top vertex (ny=0.20) must have strictly larger yFt than bottom vertex (ny=0.70) to avoid vertical flip",
            analysis.vertices[0].yFt > analysis.vertices[2].yFt
        )
        assertEquals(800.0, analysis.vertices[0].yFt, 0.01)
        assertEquals(300.0, analysis.vertices[2].yFt, 0.01)

        // Verify top edge runs East (~90 deg) and right edge runs South (~180 deg)
        assertEquals(90.0, analysis.edges[0].bearingDeg, 0.5)
        assertEquals(180.0, analysis.edges[1].bearingDeg, 0.5)

        val modes = com.example.engine.DemarcationExportMode.entries
        assertEquals(com.example.engine.DemarcationExportMode.DEMARCATION_ONLY, modes[0])
        assertEquals(com.example.engine.DemarcationExportMode.DUAL_SIDE_BY_SIDE, modes[1])
        assertEquals(com.example.engine.DemarcationExportMode.MOUZA_ONLY, modes[2])
        assertEquals(com.example.engine.DemarcationExportMode.MOUZA_REPORT, modes[3])
    }

    @Test
    fun vintagePaperUrlHelper_validatesHttpAndHttpsUrls() {
        assertEquals(
            "https://www.salam.whf.bz/Dalil.png",
            com.example.ui.components.VintagePaperRenderer.normalizeUrlOrNull("  https://www.salam.whf.bz/Dalil.png  ")
        )
        assertEquals(
            "http://example.com/Khotan.png",
            com.example.ui.components.VintagePaperRenderer.normalizeUrlOrNull("http://example.com/Khotan.png")
        )
        assertEquals(
            null,
            com.example.ui.components.VintagePaperRenderer.normalizeUrlOrNull("content://media/external/images/1")
        )
        assertEquals(
            null,
            com.example.ui.components.VintagePaperRenderer.normalizeUrlOrNull("   ")
        )
    }
}
