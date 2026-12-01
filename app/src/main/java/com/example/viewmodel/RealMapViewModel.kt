package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppPreferences
import com.example.engine.DemarcationExportMode
import com.example.engine.DemarcationReportEngine
import com.example.engine.ExportStreamWriter
import com.example.engine.KmzDemarcationMetadata
import com.example.engine.LandCalculators
import com.example.engine.MouzaPdfEngine
import com.example.engine.PngExporter
import com.example.engine.SpatialParcelEngine
import com.example.model.ImportedSpatialParcel
import com.example.model.KhatianRecord
import com.example.model.MapLayerOption
import com.example.model.MapMeasureCategory
import com.example.model.MeasuredPlotHandoff
import com.example.model.MouzaScale
import com.example.model.SavedMeasurementRecord
import com.example.model.SavedProjectType
import com.example.model.SavedSurveyProject
import com.example.model.SerializableLatLon
import com.example.model.SketchVertexFt
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class MapSearchSuggestion(
    val displayName: String,
    val lat: Double,
    val lon: Double
)

data class RealMapUiState(
    val selectedLayer: MapLayerOption = MapLayerOption.GOOGLE_HYBRID,
    val showLabelsOverlay: Boolean = true,
    val selectedCategory: MapMeasureCategory = MapMeasureCategory.AREA,
    val pointCount: Int = 0,
    val selectedPinIdx: Int = -1,
    val areaSqMeters: Double = 0.0,
    val perimeterMeters: Double = 0.0,
    val splitSharesCount: Int = 2,
    val isGpsWalkActive: Boolean = false,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchResults: List<MapSearchSuggestion> = emptyList(),
    val isExporting: Boolean = false,
    val activeProjectId: String? = null,
    val savedProjects: List<SavedSurveyProject> = emptyList(),
    val pendingRestoreProject: SavedSurveyProject? = null,
    val khatianDocName: String = "",
    val khatianIsPdf: Boolean = true,
    val khatianPageCount: Int = 0,
    val khatianCurrentPage: Int = 0,
    val khatianPreviewBitmap: Bitmap? = null,
    val isLoadingKhatian: Boolean = false,
    val khatianRecords: List<KhatianRecord> = emptyList(),
    val activeSearchTarget: Pair<String, String>? = null, // (khatianNo, dagNo)
    val isPlotLocked: Boolean = false,
    val selectedMouzaScale: MouzaScale = MouzaScale.SCALE_16,
    val showMouzaGrid: Boolean = false,
    val hdSharpMode: Boolean = true,
    val mouzaOverlayDocName: String = "",
    val mouzaOverlayDataUrl: String? = null,
    val mouzaOverlayIsPdf: Boolean = false,
    val mouzaOverlayPageCount: Int = 0,
    val mouzaOverlayCurrentPage: Int = 0,
    val mouzaOverlayOpacity: Float = 0.48f,
    val mouzaOverlayWidthMeters: Double = 450.0,
    val mouzaOverlayRotationDeg: Float = 0f,
    val mouzaOverlayLocked: Boolean = false,
    val isLoadingMouzaOverlay: Boolean = false,
    // N03 Google Map / Satellite Parity extensions
    val importedParcels: List<ImportedSpatialParcel> = emptyList(),
    val selectedImportedParcel: ImportedSpatialParcel? = null,
    val parcelSnapEnabled: Boolean = false,
    val hideMeasures: Boolean = false,
    val splitMouzaSyncEnabled: Boolean = false,
    val maxGpsAccuracyM: Float = 25f,
    val roadSetbackResultFt: Double? = null,
    val pendingFlyToLatLon: Pair<Double, Double>? = null,
    val pendingSnapParcelPoints: List<Pair<Double, Double>>? = null,
    val plotDagNumber: String = "",
    val plotKhatianNumber: String = "",
    val plotOwnerName: String = "",
    val showDiagonals: Boolean = true,
    val statusMessage: String? = null
)

class RealMapViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = AppPreferences(appContext)
    private var activeKhatianFile: File? = null
    private var activeKhatianIsPdf: Boolean = true
    private var activeMouzaOverlayFile: File? = null
    private var activeMouzaOverlayIsPdf: Boolean = false

    private val _uiState = MutableStateFlow(RealMapUiState())
    val uiState: StateFlow<RealMapUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            prefs.savedProjectsFlow.collect { all ->
                _uiState.update {
                    it.copy(savedProjects = all.filter { p -> p.type == SavedProjectType.REAL_MAP })
                }
            }
        }
    }

    fun selectLayer(layer: MapLayerOption) {
        _uiState.update { it.copy(selectedLayer = layer) }
    }

    fun toggleLabelsOverlay() {
        _uiState.update { it.copy(showLabelsOverlay = !it.showLabelsOverlay) }
    }

    fun selectMouzaScale(scale: MouzaScale) {
        _uiState.update {
            it.copy(
                selectedMouzaScale = scale,
                statusMessage = "মৌজা স্কেল: ${scale.labelBn} (${scale.ratioLabel}) — ১\" = ${scale.feetPerInch.toInt()} ফুট"
            )
        }
    }

    fun toggleMouzaGrid() {
        _uiState.update {
            val next = !it.showMouzaGrid
            it.copy(
                showMouzaGrid = next,
                statusMessage = if (next) "মৌজা চেইন/স্কেল গ্রিড চালু হয়েছে" else "মৌজা গ্রিড বন্ধ করা হয়েছে"
            )
        }
    }

    fun toggleHdSharpMode() {
        _uiState.update {
            val next = !it.hdSharpMode
            it.copy(
                hdSharpMode = next,
                statusMessage = if (next) "Google/Satellite Ultra-HD শার্পনেস চালু" else "স্বাভাবিক রেন্ডারিং মোড"
            )
        }
    }

    fun selectCategory(category: MapMeasureCategory) {
        _uiState.update {
            it.copy(
                selectedCategory = category,
                isGpsWalkActive = if (category != MapMeasureCategory.GPS_WALK) false else it.isGpsWalkActive
            )
        }
    }

    fun setGpsWalkActive(active: Boolean) {
        _uiState.update { it.copy(isGpsWalkActive = active) }
    }

    fun setSplitSharesCount(count: Int) {
        _uiState.update { it.copy(splitSharesCount = count.coerceIn(2, 20)) }
    }

    fun updateMeasurementFromBridge(
        points: Int,
        areaSqM: Double,
        perimeterM: Double,
        selectedPinIdx: Int = -1
    ) {
        _uiState.update {
            it.copy(
                pointCount = points,
                selectedPinIdx = selectedPinIdx,
                areaSqMeters = areaSqM.coerceAtLeast(0.0),
                perimeterMeters = perimeterM.coerceAtLeast(0.0),
                isPlotLocked = if (points == 0) false else it.isPlotLocked
            )
        }
    }

    fun togglePlotLock() {
        val current = _uiState.value
        if (current.pointCount == 0 && !current.isPlotLocked) {
            _uiState.update { it.copy(statusMessage = "লক করার আগে ম্যাপে পিন বসিয়ে জমি পরিমাপ করুন") }
            return
        }
        setPlotLocked(!current.isPlotLocked)
    }

    fun setPlotLocked(locked: Boolean) {
        _uiState.update {
            it.copy(
                isPlotLocked = locked,
                selectedPinIdx = if (locked) -1 else it.selectedPinIdx,
                statusMessage = if (locked) {
                    "পরিমাপ লক করা হয়েছে — পিন এডিট, রিসাইজ বা মুভ হবে না"
                } else {
                    "পরিমাপ আনলক করা হয়েছে — এখন পিন এডিট করতে পারবেন"
                }
            )
        }
    }

    fun notifyLockedEditBlocked() {
        _uiState.update {
            it.copy(statusMessage = "এই পরিমাপটি লক করা আছে — এডিট করতে আগে আনলক করুন")
        }
    }

    fun saveMapProject(
        customTitle: String,
        centerLat: Double,
        centerLon: Double,
        zoom: Double,
        pointsLatLon: List<Pair<Double, Double>>,
        modeId: String
    ) {
        val state = _uiState.value
        val sqFeet = state.areaSqMeters * LandCalculators.SQ_FT_PER_SQ_METER
        val area = LandCalculators.fromSqFeet(sqFeet)
        val perimeterFeet = state.perimeterMeters * 3.280839895
        val projId = state.activeProjectId ?: "map_proj_${System.currentTimeMillis()}"
        val cleanTitle = customTitle.trim().ifBlank {
            "${state.selectedCategory.titleBn} (${pointsLatLon.size} পিন)"
        }
        val project = SavedSurveyProject(
            id = projId,
            title = cleanTitle,
            type = SavedProjectType.REAL_MAP,
            timestampMillis = System.currentTimeMillis(),
            decimalArea = area.decimal,
            kathaArea = area.katha,
            sqFeetArea = area.sqFeet,
            perimeterFeet = perimeterFeet,
            itemCount = pointsLatLon.size,
            mapLayerId = state.selectedLayer.id,
            showLabelsOverlay = state.showLabelsOverlay,
            mouzaScaleName = state.selectedMouzaScale.name,
            mapCategoryId = modeId.ifBlank { state.selectedCategory.id },
            mapCenterLat = centerLat,
            mapCenterLon = centerLon,
            mapZoom = zoom,
            mapPoints = pointsLatLon.map { SerializableLatLon(it.first, it.second) },
            mapPlotLocked = state.isPlotLocked,
            splitSharesCount = state.splitSharesCount,
            khatianFilePath = activeKhatianFile?.takeIf { it.exists() }?.absolutePath,
            khatianFileName = state.khatianDocName,
            khatianIsPdf = activeKhatianIsPdf,
            khatianRecords = state.khatianRecords
        )
        viewModelScope.launch {
            prefs.saveSurveyProject(project)
            _uiState.update {
                it.copy(
                    activeProjectId = projId,
                    statusMessage = "ম্যাপ ডাটা সংরক্ষিত হয়েছে — পরে রিস্টোর করতে পারবেন"
                )
            }
        }
    }

    fun restoreMapProjectById(projectId: String) {
        viewModelScope.launch {
            val proj = prefs.getSurveyProjectById(projectId)
            if (proj == null) {
                _uiState.update { it.copy(statusMessage = "সংরক্ষিত ম্যাপ ডাটা খুঁজে পাওয়া যায়নি") }
                return@launch
            }
            restoreMapProject(proj)
        }
    }

    fun restoreMapProject(project: SavedSurveyProject) {
        val layer = MapLayerOption.entries.find { it.id == project.mapLayerId } ?: MapLayerOption.GOOGLE_HYBRID
        val cat = MapMeasureCategory.entries.find { it.id == project.mapCategoryId } ?: MapMeasureCategory.AREA
        val scale = runCatching { MouzaScale.valueOf(project.mouzaScaleName) }.getOrDefault(MouzaScale.SCALE_16)
        viewModelScope.launch {
            val khatianFile = project.khatianFilePath?.let { File(it) }?.takeIf { it.exists() }
            activeKhatianFile = khatianFile
            activeKhatianIsPdf = project.khatianIsPdf
            var restoredKhatianBmp: Bitmap? = null
            var restoredKhatianPages = 0
            if (khatianFile != null) {
                runCatching {
                    restoredKhatianPages = if (project.khatianIsPdf) {
                        withContext(Dispatchers.IO) {
                            android.os.ParcelFileDescriptor.open(khatianFile, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                                android.graphics.pdf.PdfRenderer(pfd).use { it.pageCount }
                            }
                        }
                    } else 1
                    restoredKhatianBmp = MouzaPdfEngine.renderBaseDocument(
                        appContext, khatianFile, project.khatianIsPdf, 0, ultraHd = false
                    ).bitmap
                }
            }
            _uiState.update {
                it.copy(
                    activeProjectId = project.id,
                    selectedLayer = layer,
                    showLabelsOverlay = project.showLabelsOverlay,
                    selectedMouzaScale = scale,
                    selectedCategory = cat,
                    splitSharesCount = project.splitSharesCount.coerceIn(2, 20),
                    pendingRestoreProject = project,
                    khatianDocName = project.khatianFileName,
                    khatianIsPdf = project.khatianIsPdf,
                    khatianPageCount = restoredKhatianPages,
                    khatianCurrentPage = 0,
                    khatianPreviewBitmap = restoredKhatianBmp,
                    khatianRecords = project.khatianRecords,
                    isPlotLocked = project.mapPlotLocked,
                    statusMessage = "রিস্টোর হয়েছে: ${project.title}"
                )
            }
        }
    }

    fun consumePendingRestore() {
        _uiState.update { it.copy(pendingRestoreProject = null) }
    }

    fun deleteSavedProject(projectId: String) {
        viewModelScope.launch {
            prefs.deleteSurveyProject(projectId)
            if (_uiState.value.activeProjectId == projectId) {
                _uiState.update { it.copy(activeProjectId = null) }
            }
        }
    }

    fun updateSearchQuery(q: String) {
        _uiState.update { it.copy(searchQuery = q) }
    }

    fun searchLocation(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true, searchResults = emptyList()) }
            try {
                val results = withContext(Dispatchers.IO) {
                    val encoded = URLEncoder.encode("$trimmed, Bangladesh", "UTF-8")
                    val url = URL("https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=5")
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        setRequestProperty("User-Agent", "BhumiSebaDigital/1.0")
                        connectTimeout = 8000
                        readTimeout = 8000
                    }
                    val body = conn.inputStream.bufferedReader().readText()
                    val arr = JSONArray(body)
                    (0 until arr.length()).map { i ->
                        val obj = arr.getJSONObject(i)
                        MapSearchSuggestion(
                            displayName = obj.getString("display_name"),
                            lat = obj.getString("lat").toDouble(),
                            lon = obj.getString("lon").toDouble()
                        )
                    }
                }
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        searchResults = results,
                        statusMessage = if (results.isEmpty()) "কোনো স্থান পাওয়া যায়নি।" else null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        statusMessage = "লোকেশন খোঁজা যায়নি — ইন্টারনেট সংযোগ পরীক্ষা করুন।"
                    )
                }
            }
        }
    }

    fun clearSearchResults() {
        _uiState.update { it.copy(searchResults = emptyList()) }
    }

    fun exportSelectedMapPlotPng(
        pointsLatLon: List<Pair<Double, Double>>,
        mode: String,
        fallbackBitmap: Bitmap?,
        cropRectNormalized: RectF?,
        asPdf: Boolean = false
    ) {
        val state = _uiState.value
        val sqFeet = state.areaSqMeters * LandCalculators.SQ_FT_PER_SQ_METER
        val area = LandCalculators.fromSqFeet(sqFeet)
        val perimeterFeet = state.perimeterMeters * 3.280839895

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isExporting = true,
                    statusMessage = if (asPdf) "মৌজা স্টাইল PDF তৈরি হচ্ছে..." else "মৌজা স্টাইল PNG সেভ হচ্ছে..."
                )
            }
            try {
                val profile = prefs.surveyorProfileFlow.first()
                val line1 = if (state.areaSqMeters > 0.0) {
                    String.format(
                        Locale.US,
                        "মোট: %.2f শতাংশ  |  %.2f কাঠা  |  %.3f বিঘা",
                        area.decimal, area.katha, area.bigha
                    )
                } else {
                    String.format(
                        Locale.US,
                        "মোট দূরত্ব: %.2f ফুট  |  %.2f মিটার  |  %.2f লিংক",
                        perimeterFeet, state.perimeterMeters, perimeterFeet / 0.66
                    )
                }
                val line2 = String.format(
                    Locale.US,
                    "%.1f বর্গফুট  |  পরিধি: %.1f ফুট (%.1f মিটার)  |  লেয়ার: %s",
                    area.sqFeet, perimeterFeet, state.perimeterMeters, state.selectedLayer.titleEn
                )

                val res = if (asPdf) {
                    PngExporter.exportSelectedMapPlotPdf(
                        context = appContext,
                        pointsLatLon = pointsLatLon,
                        mode = mode,
                        layer = state.selectedLayer,
                        showLabelsOverlay = state.showLabelsOverlay,
                        areaSqMeters = state.areaSqMeters,
                        fallbackBitmap = fallbackBitmap,
                        fallbackCropRect = cropRectNormalized,
                        summaryHeader = "ভূমি সেবা ডিজিটাল • ${state.selectedCategory.titleBn}",
                        mouzaScale = state.selectedMouzaScale,
                        surveyorProfile = profile
                    )
                } else {
                    PngExporter.exportSelectedMapPlotPng(
                        context = appContext,
                        pointsLatLon = pointsLatLon,
                        mode = mode,
                        layer = state.selectedLayer,
                        showLabelsOverlay = state.showLabelsOverlay,
                        areaSqMeters = state.areaSqMeters,
                        fallbackBitmap = fallbackBitmap,
                        fallbackCropRect = cropRectNormalized,
                        summaryHeader = "ভূমি সেবা ডিজিটাল • ${state.selectedCategory.titleBn}",
                        summaryLine1 = line1,
                        summaryLine2 = line2,
                        mouzaScale = state.selectedMouzaScale,
                        surveyorProfile = profile
                    )
                }

                if (state.areaSqMeters > 0.0) {
                    prefs.addMeasurementRecord(
                        SavedMeasurementRecord(
                            id = "map_${System.currentTimeMillis()}",
                            title = "${state.selectedLayer.titleEn} (${state.pointCount} পয়েন্ট)",
                            source = "Real Map",
                            decimalArea = area.decimal,
                            kathaArea = area.katha,
                            sqFeetArea = area.sqFeet,
                            timestampMillis = System.currentTimeMillis()
                        )
                    )
                }

                _uiState.update {
                    it.copy(
                        isExporting = false,
                        statusMessage = "সফলভাবে সেভ হয়েছে: ${res.displayPath}"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        statusMessage = "সেভ করা যায়নি: ${e.localizedMessage ?: "ত্রুটি"}"
                    )
                }
            }
        }
    }

    fun exportSelectedMapPng(
        fullMapBitmap: Bitmap,
        cropRectNormalized: RectF?
    ) = exportSelectedMapPlotPng(
        pointsLatLon = emptyList(),
        mode = _uiState.value.selectedCategory.id,
        fallbackBitmap = fullMapBitmap,
        cropRectNormalized = cropRectNormalized
    )

    fun setPlotMetadata(dag: String, khatian: String, owner: String) {
        _uiState.update {
            it.copy(
                plotDagNumber = dag.trim(),
                plotKhatianNumber = khatian.trim(),
                plotOwnerName = owner.trim(),
                statusMessage = "প্লটের পরিচিতি আপডেট: দাগ ${dag.ifBlank { "-" }} • খতিয়ান ${khatian.ifBlank { "-" }}"
            )
        }
    }

    fun toggleShowDiagonals() {
        _uiState.update { it.copy(showDiagonals = !it.showDiagonals) }
    }

    fun exportDemarcationSheet(
        pointsLatLon: List<Pair<Double, Double>>,
        mode: DemarcationExportMode,
        asPdf: Boolean,
        fallbackBitmap: Bitmap?,
        fallbackCropRect: RectF?
    ) {
        val state = _uiState.value
        if (pointsLatLon.size < 3) {
            _uiState.update { it.copy(statusMessage = "ডিমার্কেশন রপ্তানির আগে ম্যাপে অন্তত ৩টি পিন দিন।") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isExporting = true,
                    statusMessage = if (asPdf) "${mode.labelBn} (PDF) তৈরি হচ্ছে..." else "${mode.labelBn} (PNG) তৈরি হচ্ছে..."
                )
            }
            try {
                val profile = prefs.surveyorProfileFlow.first()
                val res = PngExporter.exportMapDemarcation(
                    context = appContext,
                    pointsLatLon = pointsLatLon,
                    layer = state.selectedLayer,
                    showLabelsOverlay = state.showLabelsOverlay,
                    areaSqMeters = state.areaSqMeters,
                    fallbackBitmap = fallbackBitmap,
                    fallbackCropRect = fallbackCropRect,
                    mouzaScale = state.selectedMouzaScale,
                    dagNumber = state.plotDagNumber,
                    khatianNumber = state.plotKhatianNumber,
                    ownerName = state.plotOwnerName,
                    mode = mode,
                    asPdf = asPdf,
                    surveyorProfile = profile
                )
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        statusMessage = "রপ্তানি সম্পন্ন: ${res.displayPath}"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        statusMessage = "রপ্তানি ব্যর্থ: ${e.localizedMessage ?: "ত্রুটি"}"
                    )
                }
            }
        }
    }

    fun buildMeasuredPlotHandoff(pointsLatLon: List<Pair<Double, Double>>): MeasuredPlotHandoff? {
        val state = _uiState.value
        if (pointsLatLon.size < 3) return null
        val analysis = DemarcationReportEngine.analyzeLatLonPolygon(
            pointsLatLon = pointsLatLon,
            feetPerInch = state.selectedMouzaScale.feetPerInch,
            dagNumber = state.plotDagNumber,
            khatianNumber = state.plotKhatianNumber,
            ownerName = state.plotOwnerName,
            sourceName = "${state.selectedLayer.titleEn} Satellite"
        )
        val armsText = analysis.edges.joinToString(", ") { "${it.displayLabel}: ${it.formattedFt}' (${String.format(Locale.US, "%.1f", it.lengthLinks)}L)" }
        val diagText = analysis.diagonals.joinToString(", ") { "${it.displayLabel}: ${it.formattedFt}'" }
        val angleText = analysis.cornerAngles.joinToString(", ") { "${it.displayLabel}: ${it.formattedDeg}" }
        val curveText = if (analysis.curveStats.isCurvedBoundary) {
            "বক্র দৈর্ঘ্য: ${String.format(Locale.US, "%.1f", analysis.curveStats.totalCurvedLengthFt)}' | জ্যা: ${String.format(Locale.US, "%.1f", analysis.curveStats.directChordFt)}' (অনুপাত ${String.format(Locale.US, "%.2f", analysis.curveStats.sinuosityRatio)})"
        } else "সরল সীমানা"

        val compass = if (analysis.edges.size >= 4) {
            "উত্তর: ${analysis.edges[0].formattedFt}' • পূর্ব: ${analysis.edges[1].formattedFt}' • দক্ষিণ: ${analysis.edges[2].formattedFt}' • পশ্চিম: ${analysis.edges[3].formattedFt}'"
        } else armsText

        val centerLat = pointsLatLon.map { it.first }.average()
        val centerLon = pointsLatLon.map { it.second }.average()
        val coordStr = String.format(Locale.US, "%.5f°N, %.5f°E", centerLat, centerLon)

        return MeasuredPlotHandoff(
            dagNumber = analysis.dagNumber,
            khatianNumber = analysis.khatianNumber,
            ownerName = analysis.ownerName,
            mouzaName = state.mouzaOverlayDocName.ifBlank { "স্যাটেলাইট প্রজেক্ট" },
            areaDecimal = analysis.areaDecimal,
            areaKatha = analysis.areaKatha,
            areaBigha = analysis.areaBigha,
            areaSqFeet = analysis.areaSqFt,
            perimeterFeet = analysis.perimeterFt,
            armsBreakdownText = armsText,
            diagonalsBreakdownText = diagText,
            cornerAnglesText = angleText,
            curvedBoundaryText = curveText,
            boundariesCompassText = compass,
            coordinatesSummary = coordStr,
            scaleLabel = "${state.selectedMouzaScale.labelBn} (${state.selectedMouzaScale.ratioLabel})",
            sourceName = "${state.selectedLayer.titleEn} Satellite",
            sketchVerticesFt = analysis.vertices.map { SketchVertexFt(it.label, it.xFt, it.yFt) }
        )
    }

    fun openKhatianDocumentUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingKhatian = true, statusMessage = "খতিয়ান আপলোড হচ্ছে...") }
            try {
                val displayName = resolveFileName(uri)
                val mime = appContext.contentResolver.getType(uri)
                val info = MouzaPdfEngine.copyDocumentToCache(
                    context = appContext,
                    uri = uri,
                    fileName = displayName,
                    mimeType = mime,
                    storageDirName = "active_work_docs",
                    cachePrefix = "active_khatian_"
                )
                val savedDir = File(appContext.filesDir, "saved_khatian_docs").apply { mkdirs() }
                val destFile = withContext(Dispatchers.IO) {
                    val ext = info.tempFile.extension.ifBlank { if (info.isPdf) "pdf" else "png" }
                    val target = File(savedDir, "khatian_map_${System.currentTimeMillis()}.$ext")
                    info.tempFile.copyTo(target, overwrite = true)
                    target
                }
                activeKhatianFile = destFile
                activeKhatianIsPdf = info.isPdf
                val fastPreview = MouzaPdfEngine.renderBaseDocument(appContext, destFile, info.isPdf, 0, ultraHd = false)
                _uiState.update {
                    it.copy(
                        isLoadingKhatian = false,
                        khatianDocName = info.fileName,
                        khatianIsPdf = info.isPdf,
                        khatianPageCount = info.pageCount,
                        khatianCurrentPage = 0,
                        khatianPreviewBitmap = fastPreview.bitmap,
                        statusMessage = "খতিয়ান আপলোড সম্পন্ন — দাগ নং যোগ করে ম্যাপে মাপুন"
                    )
                }
                val hdPreview = runCatching {
                    MouzaPdfEngine.renderBaseDocument(appContext, destFile, info.isPdf, 0, ultraHd = true)
                }.getOrNull()
                if (hdPreview != null) {
                    _uiState.update { st ->
                        if (st.khatianCurrentPage == 0 && activeKhatianFile?.absolutePath == destFile.absolutePath) {
                            st.copy(khatianPreviewBitmap = hdPreview.bitmap)
                        } else st
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingKhatian = false,
                        statusMessage = "খতিয়ান খোলা যায়নি: ${e.localizedMessage ?: "ত্রুটি"}"
                    )
                }
            }
        }
    }

    fun selectKhatianPage(pageIndex: Int) {
        val file = activeKhatianFile ?: return
        if (!activeKhatianIsPdf || pageIndex !in 0 until _uiState.value.khatianPageCount) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingKhatian = true) }
            runCatching {
                MouzaPdfEngine.renderBaseDocument(appContext, file, true, pageIndex, ultraHd = false)
            }.onSuccess { rendered ->
                _uiState.update {
                    it.copy(
                        isLoadingKhatian = false,
                        khatianCurrentPage = pageIndex,
                        khatianPreviewBitmap = rendered.bitmap
                    )
                }
                val hd = runCatching {
                    MouzaPdfEngine.renderBaseDocument(appContext, file, true, pageIndex, ultraHd = true)
                }.getOrNull()
                if (hd != null) {
                    _uiState.update { st ->
                        if (st.khatianCurrentPage == pageIndex && activeKhatianFile?.absolutePath == file.absolutePath) {
                            st.copy(khatianPreviewBitmap = hd.bitmap)
                        } else st
                    }
                }
            }.onFailure {
                _uiState.update { it.copy(isLoadingKhatian = false) }
            }
        }
    }

    fun addKhatianRecord(
        khatianNumber: String,
        dagNumbersCsv: String,
        ownerName: String,
        areaSummary: String
    ) {
        val dags = dagNumbersCsv
            .split(",", " ", "।", ";", "\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val rec = KhatianRecord(
            id = "khat_map_${System.currentTimeMillis()}",
            khatianNumber = khatianNumber.trim(),
            dagNumbers = dags,
            ownerName = ownerName.trim(),
            areaSummary = areaSummary.trim(),
            pageIndex = _uiState.value.khatianCurrentPage
        )
        _uiState.update {
            it.copy(
                khatianRecords = listOf(rec) + it.khatianRecords,
                statusMessage = "খতিয়ান নোট যুক্ত হয়েছে"
            )
        }
    }

    fun deleteKhatianRecord(id: String) {
        _uiState.update {
            it.copy(khatianRecords = it.khatianRecords.filterNot { r -> r.id == id })
        }
    }

    fun setActiveKhatianTarget(khatianNo: String, dagNo: String) {
        _uiState.update {
            it.copy(
                activeSearchTarget = khatianNo.trim() to dagNo.trim(),
                statusMessage = "লক্ষ্য সেট হয়েছে: খতিয়ান ${khatianNo.ifBlank { "-" }} • দাগ $dagNo"
            )
        }
    }

    fun clearActiveSearchTarget() {
        _uiState.update { it.copy(activeSearchTarget = null) }
    }

    private fun resolveFileName(uri: Uri): String {
        appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx) ?: "khatian.pdf"
            }
        }
        return "khatian.pdf"
    }

    fun openMouzaOverlayDocumentUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMouzaOverlay = true, statusMessage = "মৌজা নকশা ওভারলে লোড হচ্ছে...") }
            try {
                val displayName = resolveFileName(uri)
                val mime = appContext.contentResolver.getType(uri)
                val info = MouzaPdfEngine.copyDocumentToCache(
                    context = appContext,
                    uri = uri,
                    fileName = displayName,
                    mimeType = mime,
                    storageDirName = "active_work_docs",
                    cachePrefix = "active_map_mouza_"
                )
                activeMouzaOverlayFile = info.tempFile
                activeMouzaOverlayIsPdf = info.isPdf
                val rendered = MouzaPdfEngine.renderBaseDocument(
                    appContext, info.tempFile, info.isPdf, 0, ultraHd = false
                )
                val dataUrl = encodeBitmapToDataUrl(rendered.bitmap)
                rendered.bitmap.recycle()
                _uiState.update {
                    it.copy(
                        isLoadingMouzaOverlay = false,
                        mouzaOverlayDocName = info.fileName,
                        mouzaOverlayDataUrl = dataUrl,
                        mouzaOverlayIsPdf = info.isPdf,
                        mouzaOverlayPageCount = info.pageCount,
                        mouzaOverlayCurrentPage = 0,
                        mouzaOverlayLocked = false,
                        statusMessage = "নকশা ওভারলে যুক্ত হয়েছে — স্বচ্ছতা ও আকার সেট করে Google ম্যাপে মিলিয়ে নিন"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingMouzaOverlay = false,
                        statusMessage = "নকশা ওভারলে খোলা যায়নি: ${e.localizedMessage ?: "ত্রুটি"}"
                    )
                }
            }
        }
    }

    fun selectMouzaOverlayPage(pageIndex: Int) {
        val file = activeMouzaOverlayFile ?: return
        if (!activeMouzaOverlayIsPdf || pageIndex !in 0 until _uiState.value.mouzaOverlayPageCount) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMouzaOverlay = true) }
            runCatching {
                val rendered = MouzaPdfEngine.renderBaseDocument(appContext, file, true, pageIndex, ultraHd = false)
                val dataUrl = encodeBitmapToDataUrl(rendered.bitmap)
                rendered.bitmap.recycle()
                dataUrl
            }.onSuccess { dataUrl ->
                _uiState.update {
                    it.copy(
                        isLoadingMouzaOverlay = false,
                        mouzaOverlayCurrentPage = pageIndex,
                        mouzaOverlayDataUrl = dataUrl
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isLoadingMouzaOverlay = false) }
            }
        }
    }

    fun setMouzaOverlayOpacity(opacity: Float) {
        _uiState.update { it.copy(mouzaOverlayOpacity = opacity.coerceIn(0.05f, 0.95f)) }
    }

    fun setMouzaOverlayWidthMeters(widthMeters: Double) {
        _uiState.update { it.copy(mouzaOverlayWidthMeters = widthMeters.coerceIn(40.0, 4000.0)) }
    }

    fun setMouzaOverlayRotation(deg: Float) {
        val wrapped = ((deg % 360f) + 360f) % 360f
        _uiState.update { it.copy(mouzaOverlayRotationDeg = wrapped) }
    }

    fun toggleMouzaOverlayLock() {
        _uiState.update {
            val next = !it.mouzaOverlayLocked
            it.copy(
                mouzaOverlayLocked = next,
                statusMessage = if (next) "মৌজা নকশা ওভারলে লক করা হয়েছে — এখন পিন বসাতে পারবেন"
                else "মৌজা নকশা ওভারলে আনলক হয়েছে"
            )
        }
    }

    fun clearMouzaOverlay() {
        activeMouzaOverlayFile = null
        _uiState.update {
            it.copy(
                mouzaOverlayDocName = "",
                mouzaOverlayDataUrl = null,
                mouzaOverlayPageCount = 0,
                mouzaOverlayCurrentPage = 0,
                mouzaOverlayLocked = false,
                statusMessage = "মৌজা নকশা ওভারলে সরানো হয়েছে"
            )
        }
    }

    private suspend fun encodeBitmapToDataUrl(src: Bitmap): String = withContext(Dispatchers.Default) {
        val maxDim = 1280
        val scale = minOf(1f, maxDim.toFloat() / maxOf(src.width, src.height))
        val target = if (scale < 0.98f) {
            Bitmap.createScaledBitmap(
                src,
                (src.width * scale).toInt().coerceAtLeast(16),
                (src.height * scale).toInt().coerceAtLeast(16),
                true
            )
        } else src
        val baos = ByteArrayOutputStream()
        target.compress(Bitmap.CompressFormat.PNG, 90, baos)
        if (target !== src) target.recycle()
        "data:image/png;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    // ==================== N03 SATELLITE / SPATIAL PARITY ====================

    fun importSpatialDocumentUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, statusMessage = "KML / KMZ / GeoJSON / DXF লোড হচ্ছে...") }
            try {
                val fileName = resolveFileName(uri)
                val bytes = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                }
                val parsed = withContext(Dispatchers.Default) {
                    SpatialParcelEngine.parseSpatialFileBytes(fileName, bytes)
                }
                if (parsed.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            statusMessage = "ফাইলে কোনো পলিগন পাওয়া যায়নি (GeoJSON / KML / KMZ / ASCII DXF সমর্থিত)"
                        )
                    }
                    return@launch
                }
                val firstPt = parsed.first().pointsLatLon.firstOrNull()
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        importedParcels = parsed,
                        selectedImportedParcel = parsed.first(),
                        parcelSnapEnabled = true,
                        pendingFlyToLatLon = firstPt,
                        statusMessage = "${parsed.size}টি পার্সেল (${parsed.first().sourceFormat}) ম্যাপে লোড হয়েছে — ট্যাপ করে স্ন্যাপ করুন!"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        statusMessage = "ফাইল ইমপোর্ট ব্যর্থ: ${e.localizedMessage ?: "ত্রুটি"}"
                    )
                }
            }
        }
    }

    fun consumePendingFlyTo() {
        _uiState.update { it.copy(pendingFlyToLatLon = null) }
    }

    fun clearImportedParcels() {
        _uiState.update {
            it.copy(
                importedParcels = emptyList(),
                selectedImportedParcel = null,
                parcelSnapEnabled = false,
                statusMessage = "ইমপোর্ট করা পার্সেল লেয়ার সরানো হয়েছে"
            )
        }
    }

    fun toggleParcelSnapMode() {
        _uiState.update { st ->
            val next = !st.parcelSnapEnabled
            st.copy(
                parcelSnapEnabled = next,
                statusMessage = if (next && st.importedParcels.isEmpty()) {
                    "স্যাটেলাইট ছবিতে সরাসরি ভেক্টর সীমানা ডেটা নেই — ম্যানুয়াল পিন বসান বা KML/KMZ/GeoJSON/DXF ইমপোর্ট করুন"
                } else if (next) {
                    "পার্সেল স্ন্যাপ চালু: ইমপোর্ট করা দাগের ভেতরে ট্যাপ করুন"
                } else {
                    "সাধারণ পিন মোড চালু"
                }
            )
        }
    }

    fun handleMapTapInSnapMode(lat: Double, lon: Double) {
        val state = _uiState.value
        val hit = SpatialParcelEngine.findParcelAt(lat, lon, state.importedParcels)
        if (hit != null) {
            _uiState.update {
                it.copy(
                    selectedImportedParcel = hit,
                    pendingSnapParcelPoints = hit.pointsLatLon,
                    statusMessage = "স্ন্যাপ সম্পন্ন: ${hit.name} (${String.format(Locale.US, "%.2f", hit.decimal)} শতক)"
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    statusMessage = if (state.importedParcels.isEmpty()) {
                        "স্যাটেলাইট ছবিতে ভেক্টর সীমানা ডেটা নেই — ম্যানুয়াল পিন বা KML/KMZ/GeoJSON/DXF ইমপোর্ট করুন"
                    } else {
                        "ট্যাপ করা স্থানে কোনো ইমপোর্টকৃত পার্সেল নেই — ম্যানুয়াল পিন ব্যবহার করুন"
                    }
                )
            }
        }
    }

    fun loadParcelIntoMap(parcel: ImportedSpatialParcel) {
        _uiState.update {
            it.copy(
                selectedImportedParcel = parcel,
                pendingSnapParcelPoints = parcel.pointsLatLon,
                pendingFlyToLatLon = parcel.pointsLatLon.firstOrNull(),
                statusMessage = "${parcel.name} ম্যাপ পিনে বসানো হয়েছে"
            )
        }
    }

    fun consumePendingSnapParcel() {
        _uiState.update { it.copy(pendingSnapParcelPoints = null) }
    }

    fun toggleHideMeasures() {
        _uiState.update {
            val next = !it.hideMeasures
            it.copy(
                hideMeasures = next,
                statusMessage = if (next) "ম্যাপের ভেতরের মাপ লেবেল লুকানো হয়েছে" else "ম্যাপের মাপ লেবেল চালু হয়েছে"
            )
        }
    }

    fun toggleSplitMouzaSync() {
        _uiState.update { st ->
            if (st.mouzaOverlayDataUrl.isNullOrBlank()) {
                return@update st.copy(statusMessage = "স্প্লিট সিঙ্ক ব্যবহার করতে আগে 'নকশা ওভারলে' থেকে মৌজা ম্যাপ দিন")
            }
            val next = !st.splitMouzaSyncEnabled
            st.copy(
                splitMouzaSyncEnabled = next,
                statusMessage = if (next) "স্প্লিট মৌজা সিঙ্ক চালু" else "স্প্লিট মৌজা সিঙ্ক বন্ধ"
            )
        }
    }

    fun setMaxGpsAccuracyM(accMeters: Float) {
        _uiState.update { it.copy(maxGpsAccuracyM = accMeters.coerceIn(5f, 100f)) }
    }

    fun computeRoadSetbackFromPoints(pointsLatLon: List<Pair<Double, Double>>) {
        if (pointsLatLon.size < 4) {
            _uiState.update {
                it.copy(statusMessage = "সেটব্যাক মাপতে কমপক্ষে ৪টি পিন দিন (আগের পিনগুলো প্লট, শেষ ২ পিন রাস্তার রেখা)")
            }
            return
        }
        val plotPts = pointsLatLon.dropLast(2)
        val roadA = pointsLatLon[pointsLatLon.size - 2]
        val roadB = pointsLatLon[pointsLatLon.size - 1]
        val setbackFt = SpatialParcelEngine.computeRoadSetbackFt(plotPts, roadA, roadB)
        _uiState.update {
            it.copy(
                roadSetbackResultFt = setbackFt,
                statusMessage = String.format(
                    Locale.US,
                    "রাস্তা থেকে সেটব্যাক দূরত্ব: %.2f ফুট (%s)",
                    setbackFt,
                    LandCalculators.formatFeetInches(setbackFt)
                )
            )
        }
    }

    fun exportEnhancedKmz(
        pointsLatLon: List<Pair<Double, Double>>,
        metadata: KmzDemarcationMetadata,
        overlayBoundsNSEW: DoubleArray?
    ) {
        val state = _uiState.value
        if (pointsLatLon.size < 3 && (overlayBoundsNSEW == null || activeMouzaOverlayFile == null)) {
            _uiState.update { it.copy(statusMessage = "KMZ রপ্তানির আগে ম্যাপে কমপক্ষে ৩টি পিন দিন") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, statusMessage = "KMZ তৈরি হচ্ছে...") }
            try {
                val outFile = withContext(Dispatchers.IO) {
                    val ovFile = activeMouzaOverlayFile
                    val ovBmp = if (metadata.includeOverlayImage && ovFile != null && ovFile.exists()) {
                        MouzaPdfEngine.renderBaseDocument(
                            appContext, ovFile, activeMouzaOverlayIsPdf, state.mouzaOverlayCurrentPage, ultraHd = false
                        ).bitmap
                    } else null
                    val kmzBytes = SpatialParcelEngine.buildEnhancedKmzBytes(
                        pointsLatLon = pointsLatLon,
                        metadata = metadata.copy(scaleLabel = state.selectedMouzaScale.ratioLabel),
                        overlayBitmap = ovBmp,
                        overlayBoundsNSEW = overlayBoundsNSEW
                    )
                    ovBmp?.recycle()
                    SpatialParcelEngine.exportKmzToFile(appContext, kmzBytes, metadata.dagNumber)
                }
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        statusMessage = "KMZ রপ্তানি সম্পন্ন: ${outFile.absolutePath}"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        statusMessage = "KMZ রপ্তানি ব্যর্থ: ${e.localizedMessage ?: "ত্রুটি"}"
                    )
                }
            }
        }
    }

    fun exportSpatialFormat(
        pointsLatLon: List<Pair<Double, Double>>,
        format: String
    ) {
        if (pointsLatLon.size < 2) {
            _uiState.update { it.copy(statusMessage = "রপ্তানির আগে ম্যাপে অন্তত ২টি পিন দিন") }
            return
        }
        val state = _uiState.value
        val meta = KmzDemarcationMetadata(
            mouza = state.mouzaOverlayDocName.ifBlank { "SatellitePlot" },
            dagNumber = state.plotDagNumber,
            ownerName = state.plotOwnerName,
            scaleLabel = state.selectedMouzaScale.ratioLabel
        )
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, statusMessage = "${format.uppercase(Locale.US)} ফাইল তৈরি হচ্ছে...") }
            try {
                val res = withContext(Dispatchers.IO) {
                    val safeDag = state.plotDagNumber.replace(Regex("""[^A-Za-z0-9_-]"""), "_").ifBlank { "Plot" }
                    val ts = System.currentTimeMillis()
                    val (ext, mime, text) = when (format.lowercase(Locale.US)) {
                        "geojson" -> Triple("geojson", "application/geo+json", SpatialParcelEngine.buildGeoJsonString(pointsLatLon, meta))
                        "kml" -> Triple("kml", "application/vnd.google-earth.kml+xml", SpatialParcelEngine.buildKmlString(pointsLatLon, meta))
                        else -> Triple("dxf", "application/dxf", SpatialParcelEngine.buildDxfString(pointsLatLon, meta))
                    }
                    ExportStreamWriter.saveBinaryFileToDownloadsWithResult(
                        context = appContext,
                        bytes = text.toByteArray(Charsets.UTF_8),
                        fileName = "Bhumi_${safeDag}_$ts.$ext",
                        mimeType = mime
                    )
                }
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        statusMessage = "${format.uppercase(Locale.US)} সেভ হয়েছে: ${res.displayPath}"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        statusMessage = "রপ্তানি ব্যর্থ: ${e.localizedMessage ?: "ত্রুটি"}"
                    )
                }
            }
        }
    }
}
