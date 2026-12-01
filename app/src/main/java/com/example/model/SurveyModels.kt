package com.example.model

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

// Type-safe Navigation Compose Routes
@Serializable
data object HomeRoute

@Serializable
data class MouzaPdfRoute(val savedProjectId: String? = null)

@Serializable
data class RealMapRoute(val savedProjectId: String? = null)

@Serializable
data object ServicesRoute

@Serializable
data class ToolsRoute(val initialTab: String = "unit")

@Serializable
data object AiAssistantRoute

@Serializable
data class WebBrowserRoute(
    val url: String,
    val title: String
)

@Serializable
data object AboutRoute

@Serializable
data class CustomKhatianRoute(val savedKhatianId: String? = null)

enum class MouzaScale(
    val labelBn: String,
    val labelEn: String,
    val ratioLabel: String,
    val feetPerInch: Double
) {
    SCALE_16("১৬\" = ১ মাইল (স্ট্যান্ডার্ড)", "16\" = 1 Mile (CS/SA/RS/BS)", "1:3,960", 330.0),
    SCALE_32("৩২\" = ১ মাইল (ঘনবসতি)", "32\" = 1 Mile (Urban/Dense)", "1:1,980", 165.0),
    SCALE_64("৬৪\" = ১ মাইল (সিটি/বড়)", "64\" = 1 Mile (City/Large)", "1:990", 82.5),
    SCALE_80("৮০\" = ১ মাইল (১ চেইন/৬৬')", "80\" = 1 Mile (1\" = 66 ft)", "1:792", 66.0),
    SCALE_1_32FT("১\" = ৩২ ফুট (জমি নকশা)", "1\" = 32 ft", "1:384", 32.0),
    SCALE_1_20FT("১\" = ২০ ফুট (আবাসিক নকশা)", "1\" = 20 ft", "1:240", 20.0),
    SCALE_1_16FT("১\" = ১৬ ফুট (সূক্ষ্ম নকশা)", "1\" = 16 ft", "1:192", 16.0)
}

enum class MouzaSelectionTool(val labelBn: String) {
    POLYGON_DRAW("পলিগন"),
    AUTO_TAP("অটো ফিল"),
    EDIT_CORNERS("পয়েন্ট এডিট"),
    TAPE_MEASURE("ফিতা মাপ"),
    PAN_ONLY("প্যান/মুভ")
}

enum class MouzaFilterPreset(val labelBn: String) {
    NORMAL("স্বাভাবিক"),
    DOC_SCAN("ডকুমেন্ট স্ক্যান"),
    HIGH_CONTRAST("হাই-কন্ট্রাস্ট"),
    BW("সাদা-কালো"),
    BRIGHT("উজ্জ্বলতা বৃদ্ধি"),
    INVERT("ডার্ক মোড")
}

data class MouzaPlot(
    val id: Int,
    val plotIndex: Int,
    val dagNumber: String = "",
    val khatianNumber: String = "",
    val pixelCount: Int,
    val maskIndices: IntArray, // Indices in detection grid (when raster fallback used)
    val gridWidth: Int,
    val gridHeight: Int,
    val minX: Int,
    val minY: Int,
    val maxX: Int,
    val maxY: Int,
    val color: Color,
    val manualPolygonNormalized: List<Pair<Float, Float>>? = null, // Used when drawn manually
    val polygonNormalized: List<Pair<Float, Float>>? = null, // Editable vector boundary from auto-fill or manual edit
    val centroidNormalized: Pair<Float, Float>? = null,
    val exactAreaSqFeet: Double? = null, // Vector polygon computed SqFt (when available)
    val isLocked: Boolean = false, // Prevents accidental editing, resizing, or movement when finalized
    val ownerName: String = "",
    val remarks: String = "",
    val isRoad: Boolean = false,
    val hideMeasures: Boolean = false,
    val isHighlighted: Boolean = false,
    val holePolygonsNormalized: List<List<Pair<Float, Float>>> = emptyList()
) {
    fun effectivePolygon(): List<Pair<Float, Float>>? = polygonNormalized ?: manualPolygonNormalized

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MouzaPlot) return false
        return id == other.id &&
            plotIndex == other.plotIndex &&
            dagNumber == other.dagNumber &&
            khatianNumber == other.khatianNumber &&
            pixelCount == other.pixelCount &&
            exactAreaSqFeet == other.exactAreaSqFeet &&
            isLocked == other.isLocked &&
            ownerName == other.ownerName &&
            remarks == other.remarks &&
            isRoad == other.isRoad &&
            hideMeasures == other.hideMeasures &&
            isHighlighted == other.isHighlighted &&
            holePolygonsNormalized == other.holePolygonsNormalized &&
            polygonNormalized == other.polygonNormalized &&
            manualPolygonNormalized == other.manualPolygonNormalized
    }

    override fun hashCode(): Int = id
}

enum class MapLayerOption(
    val id: String,
    val titleBn: String,
    val titleEn: String,
    val tileUrl: String,
    val attribution: String,
    val maxNativeZoom: Int = 18,
    val maxZoom: Int = 22,
    val supportsLabelOverlay: Boolean = false
) {
    GOOGLE_HYBRID(
        id = "google_hybrid",
        titleBn = "Google হাইব্রিড Ultra-HD (স্যাটেলাইট + নাম)",
        titleEn = "Google Hybrid HD",
        tileUrl = "https://mt{s}.google.com/vt/lyrs=y&hl=bn&scale=2&x={x}&y={y}&z={z}",
        attribution = "Map data © Google HD",
        maxNativeZoom = 21,
        maxZoom = 23,
        supportsLabelOverlay = false
    ),
    GOOGLE_SATELLITE(
        id = "google_satellite",
        titleBn = "Google স্যাটেলাইট Ultra-HD (পরিষ্কার জমি)",
        titleEn = "Google Sat HD",
        tileUrl = "https://mt{s}.google.com/vt/lyrs=s&scale=2&x={x}&y={y}&z={z}",
        attribution = "Imagery © Google HD",
        maxNativeZoom = 21,
        maxZoom = 23,
        supportsLabelOverlay = true
    ),
    GOOGLE_STREETS(
        id = "google_streets",
        titleBn = "Google রাস্তা ও এলাকা HD",
        titleEn = "Google Streets HD",
        tileUrl = "https://mt{s}.google.com/vt/lyrs=m&hl=bn&scale=2&x={x}&y={y}&z={z}",
        attribution = "Map data © Google HD",
        maxNativeZoom = 21,
        maxZoom = 23,
        supportsLabelOverlay = false
    ),
    ESRI_SATELLITE(
        id = "esri_satellite",
        titleBn = "Esri স্যাটেলাইট (+ রাস্তা/এলাকা)",
        titleEn = "Esri Satellite",
        tileUrl = "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}",
        attribution = "Tiles © Esri — World Imagery",
        maxNativeZoom = 19,
        maxZoom = 23,
        supportsLabelOverlay = true
    ),
    OPEN_STREET_MAP(
        id = "osm",
        titleBn = "OpenStreetMap (রাস্তা ও এলাকা)",
        titleEn = "OpenStreetMap",
        tileUrl = "https://tile.openstreetmap.org/{z}/{x}/{y}.png",
        attribution = "© OpenStreetMap contributors",
        maxNativeZoom = 19,
        maxZoom = 23,
        supportsLabelOverlay = false
    ),
    ESRI_STREET(
        id = "esri_street",
        titleBn = "Esri স্ট্রিট ম্যাপ",
        titleEn = "Esri Street",
        tileUrl = "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/{z}/{y}/{x}",
        attribution = "Tiles © Esri — World Street Map",
        maxNativeZoom = 19,
        maxZoom = 23,
        supportsLabelOverlay = false
    ),
    ESRI_TOPO(
        id = "esri_topo",
        titleBn = "Esri টপোগ্রাফিক",
        titleEn = "Esri Topo",
        tileUrl = "https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/{z}/{y}/{x}",
        attribution = "Tiles © Esri — World Topo Map",
        maxNativeZoom = 18,
        maxZoom = 22,
        supportsLabelOverlay = false
    ),
    OPEN_TOPO_MAP(
        id = "open_topo",
        titleBn = "OpenTopoMap",
        titleEn = "OpenTopoMap",
        tileUrl = "https://tile.opentopomap.org/{z}/{x}/{y}.png",
        attribution = "© OpenTopoMap (CC-BY-SA)",
        maxNativeZoom = 17,
        maxZoom = 22,
        supportsLabelOverlay = false
    )
}

enum class MapMeasureCategory(
    val id: String,
    val titleBn: String,
    val subtitleBn: String
) {
    AREA("area", "জমি এরিয়া", "বহুভুজ পিন করে জমির শতাংশ/কাঠা মাপুন"),
    DISTANCE("distance", "ফিতা / স্কেল", "দুই বা ততোধিক বিন্দুর দূরত্ব মাপুন"),
    GPS_WALK("gps_walk", "জিপিএস হেঁটে মাপ", "জমির আইল ধরে হেঁটে সরাসরি পিন যোগ করুন"),
    CIRCLE("circle", "বৃত্তাকার রেডিয়াস", "কেন্দ্র থেকে চারপাশের ব্যাসার্ধ ও এরিয়া"),
    SPLIT("split", "জমি বণ্টন গাইড", "জমিটি সমান ভাগে ভাগ করার স্কেল হিসাব")
}

enum class LandServiceCategory(val titleBn: String) {
    OWN_PORTALS("তথ্যসহায়ক পোর্টাল (বেসরকারি)"),
    GOVT_LAND("সরকারি ভূমি ও খতিয়ান সেবা"),
    TAX_DEED("কর, নামজারি ও দলিল সেবা"),
    SURVEY_HELP("নকশা, আইন ও সহায়তা")
}

data class LandServicePortal(
    val id: String,
    val titleBn: String,
    val subtitleBn: String,
    val url: String,
    val category: LandServiceCategory,
    val badgeText: String,
    val isFeatured: Boolean = false
)

@Serializable
data class SavedMeasurementRecord(
    val id: String,
    val title: String,
    val source: String, // "Mouza PDF" or "Real Map"
    val decimalArea: Double,
    val kathaArea: Double,
    val sqFeetArea: Double,
    val timestampMillis: Long
)

@Serializable
enum class SavedProjectType {
    MOUZA_PDF,
    REAL_MAP
}

@Serializable
data class SerializablePoint(val x: Float, val y: Float)

@Serializable
data class SerializableLatLon(val lat: Double, val lon: Double)

@Serializable
data class SerializedMouzaPlot(
    val id: Int,
    val plotIndex: Int,
    val dagNumber: String = "",
    val khatianNumber: String = "",
    val colorArgb: Long,
    val polygonNormalized: List<SerializablePoint> = emptyList(),
    val exactAreaSqFeet: Double? = null,
    val isLocked: Boolean = false,
    val ownerName: String = "",
    val remarks: String = "",
    val isRoad: Boolean = false,
    val hideMeasures: Boolean = false,
    val holePolygonsNormalized: List<List<SerializablePoint>> = emptyList()
)

@Serializable
data class KhatianRecord(
    val id: String,
    val khatianNumber: String,
    val dagNumbers: List<String> = emptyList(),
    val ownerName: String = "",
    val areaSummary: String = "",
    val pageIndex: Int = 0
)

const val PC_SERVER_DEFAULT_PORT = 8765
const val DEFAULT_REMOTE_WEBSITE_URL = "https://www.salam.whf.bz/"
const val DEFAULT_CLOUD_RELAY_URL = "https://ntfy.sh"

@Serializable
enum class PcSyncMode {
    LOCAL_WIFI,
    REMOTE_ACCESS
}

@Serializable
enum class DetectedNetworkType {
    LOCAL_WIFI,
    CELLULAR_REMOTE,
    OFFLINE
}

@Serializable
data class PcSyncSettings(
    val mode: PcSyncMode = PcSyncMode.LOCAL_WIFI,
    val customRemoteUrl: String = "",
    val cloudRelayUrl: String = DEFAULT_CLOUD_RELAY_URL,
    val relayRoomCode: String = "",
    val useCloudRelay: Boolean = true,
    val autoStartPublicTunnel: Boolean = true,
    val autoSwitchToRemoteOnCellular: Boolean = true
)

@Serializable
data class SurveyorProfile(
    val name: String = "Abdus Salam",
    val phone: String = "01620230864",
    val email: String = "salam230864@gmail.com",
    val designation: String = "ডিজিটাল সার্ভেয়ার • ভূমি সেবা ডিজিটাল",
    val photoUri: String? = null
)

@Serializable
data class SavedSurveyProject(
    val id: String,
    val title: String,
    val type: SavedProjectType,
    val timestampMillis: Long,
    val decimalArea: Double = 0.0,
    val kathaArea: Double = 0.0,
    val sqFeetArea: Double = 0.0,
    val perimeterFeet: Double = 0.0,
    val itemCount: Int = 0,
    // Mouza PDF/Image state
    val docFilePath: String? = null,
    val docFileName: String = "",
    val isPdf: Boolean = true,
    val pageIndex: Int = 0,
    val pdfPageWidthPts: Int = 1000,
    val pdfPageHeightPts: Int = 1000,
    val mouzaScaleName: String = MouzaScale.SCALE_16.name,
    val calibrationMultiplier: Double = 1.0,
    val calibrationScaleX: Double = 1.0,
    val calibrationScaleY: Double = 1.0,
    val gapSealLevel: Int = 1,
    val filterPresetName: String = MouzaFilterPreset.NORMAL.name,
    val brightness: Float = 1f,
    val contrast: Float = 1f,
    val khatianTitle: String = "",
    val savedPlots: List<SerializedMouzaPlot> = emptyList(),
    val manualPolygonDraft: List<SerializablePoint> = emptyList(),
    val completedTapes: List<List<SerializablePoint>> = emptyList(),
    val tapeDraft: List<SerializablePoint> = emptyList(),
    // Separate Khatian Document + Dag-Khatian index
    val khatianFilePath: String? = null,
    val khatianFileName: String = "",
    val khatianIsPdf: Boolean = true,
    val khatianRecords: List<KhatianRecord> = emptyList(),
    // Real Map state
    val mapLayerId: String = MapLayerOption.GOOGLE_HYBRID.id,
    val showLabelsOverlay: Boolean = true,
    val mapCategoryId: String = MapMeasureCategory.AREA.id,
    val mapCenterLat: Double = 23.8103,
    val mapCenterLon: Double = 90.4125,
    val mapZoom: Double = 16.0,
    val mapPoints: List<SerializableLatLon> = emptyList(),
    val mapPlotLocked: Boolean = false,
    val splitSharesCount: Int = 2
)

@Serializable
data class KhatianOwnerEntry(
    val id: String,
    val name: String,
    val fatherOrHusband: String = "",
    val address: String = "",
    val shareText: String = "১.০০০",
    val shareRatio: Double = 1.0,
    val revenue: String = ""
)

@Serializable
data class KhatianDagEntry(
    val id: String,
    val dagNumber: String,
    val landClass: String = "নাল",
    val totalDecimal: Double = 0.0,
    val thisKhatianShare: Double = 1.0,
    val thisKhatianDecimal: Double = 0.0,
    val remarks: String = "",
    val revenue: String = ""
)

@Serializable
data class KhatianCustomField(
    val id: String,
    val label: String,
    val value: String
)

@Serializable
data class ChainOfTitleEntry(
    val id: String,
    val stage: String,
    val khatianNo: String = "",
    val dagNo: String = "",
    val deedOrCaseNo: String = "",
    val yearStr: String = "",
    val partiesSummary: String = "",
    val areaDecimal: Double = 0.0,
    val note: String = ""
)

@Serializable
data class CustomKhatianDocument(
    val id: String,
    val khatianType: String = "আরএস (RS) খতিয়ান",
    val division: String = "",
    val district: String = "",
    val upazila: String = "",
    val unionName: String = "",
    val mouzaName: String = "",
    val jlNumber: String = "",
    val khatianNumber: String = "",
    val resaNumber: String = "",
    val tauziNumber: String = "",
    val owners: List<KhatianOwnerEntry> = emptyList(),
    val dags: List<KhatianDagEntry> = emptyList(),
    val totalKhajna: String = "",
    val possessionNote: String = "",
    val notes: String = "",
    val customFields: List<KhatianCustomField> = emptyList(),
    val chainOfTitle: List<ChainOfTitleEntry> = emptyList(),
    val referenceDocPath: String? = null,
    val referenceDocName: String = "",
    val referenceIsPdf: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class SketchVertexFt(
    val label: String = "",
    val xFt: Double = 0.0,
    val yFt: Double = 0.0
)

@Serializable
data class MeasuredPlotHandoff(
    val dagNumber: String = "",
    val khatianNumber: String = "",
    val ownerName: String = "",
    val district: String = "",
    val upazila: String = "",
    val mouzaName: String = "",
    val jlNumber: String = "",
    val areaDecimal: Double = 0.0,
    val areaKatha: Double = 0.0,
    val areaBigha: Double = 0.0,
    val areaSqFeet: Double = 0.0,
    val perimeterFeet: Double = 0.0,
    val armsBreakdownText: String = "",
    val diagonalsBreakdownText: String = "",
    val cornerAnglesText: String = "",
    val curvedBoundaryText: String = "",
    val boundariesCompassText: String = "",
    val coordinatesSummary: String = "",
    val scaleLabel: String = "",
    val sourceName: String = "Mouza PDF",
    val timestampMillis: Long = System.currentTimeMillis(),
    val sketchVerticesFt: List<SketchVertexFt> = emptyList(),
    val sketchCropPath: String? = null
)

