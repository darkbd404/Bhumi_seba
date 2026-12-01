package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.WorkstationRepository
import com.example.engine.DemarcationReportEngine
import com.example.engine.DocumentAndReportEngine
import com.example.engine.ExportStreamWriter
import com.example.model.PaperPreset
import com.example.model.SketchVertexFt
import com.example.model.SurveyReportConfig
import com.example.model.SurveyReportType
import com.example.model.SurveyorProfile
import com.example.ui.components.BottomSwipeToastBanner
import com.example.ui.components.PaperBackgroundAndUrlControl
import com.example.ui.components.VintagePaperRenderer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.TealSecondary
import com.example.ui.theme.neuSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale
import java.util.UUID

@Composable
fun ReportStudioScreen(
    surveyorProfile: SurveyorProfile = SurveyorProfile(),
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) { WorkstationRepository.getInstance(context) }

    var cfg by remember {
        mutableStateOf(
            SurveyReportConfig(
                id = UUID.randomUUID().toString(),
                reportType = SurveyReportType.MEASUREMENT_REPORT,
                title = "ডিজিটাল ভূমি পরিমাপ প্রতিবেদন",
                district = "গাজীপুর",
                upazila = "গাজীপুর সদর",
                mouza = "পুবাইল",
                jlNumber = "৮৫",
                khatianDagSummary = "বিএস খতিয়ান ৪১২ • দাগ ১০৪২",
                areaSummaryText = "২০.৫০ শতাংশ (১২.৪২ কাঠা)",
                sideLengthsText = "উ: ১০২' • দ: ১০০' • পূ: ৮৮' • প: ৯০'",
                coordinatesText = "UTM 46N: 242712E, 2648310N",
                remarks = "সরেজমিন ফিতা ও ১৬\"=১ মাইল নকশার সাথে মিলিয়ে পরিমাপ সম্পন্ন।"
            )
        )
    }
    var paperCfg by remember { mutableStateOf(VintagePaperRenderer.defaultConfig) }
    var cropInsetBmp by remember { mutableStateOf<Bitmap?>(null) }
    var handoffSketchVertices by remember { mutableStateOf<List<SketchVertexFt>>(emptyList()) }
    var handoffDagLabel by remember { mutableStateOf("") }
    var handoffAreaDecimal by remember { mutableStateOf(0.0) }
    var cropUrlInput by remember { mutableStateOf("") }
    var isLoadingCropUrl by remember { mutableStateOf(false) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }

    val customPaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            paperCfg = paperCfg.copy(
                enabled = true,
                preset = if (paperCfg.preset == PaperPreset.CLEAN_WHITE) PaperPreset.TORN_BLANK_PARCHMENT else paperCfg.preset,
                customPaperUri = uri.toString()
            )
            toast = "কাস্টম পুরাতন কাগজ যুক্ত হয়েছে!"
        }
    }

    val cropInsetPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = VintagePaperRenderer.decodeCustomBitmap(context, uri.toString(), maxSample = 2)
                withContext(Dispatchers.Main) {
                    cropInsetBmp = bmp
                    if (bmp != null) toast = "ক্রপ করা ম্যাপ/নকশা স্কেচ ইনসেটে যুক্ত হয়েছে!"
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        repo.consumeMeasuredPlotHandoff()?.let { h ->
            val areaText = String.format(
                Locale.US,
                "%.2f শতাংশ (%.2f কাঠা / %.0f বর্গফুট)",
                h.areaDecimal, h.areaKatha, h.areaSqFeet
            )
            val khDag = listOfNotNull(
                h.khatianNumber.takeIf { it.isNotBlank() }?.let { "খতিয়ান $it" },
                h.dagNumber.takeIf { it.isNotBlank() }?.let { "দাগ $it" }
            ).joinToString(" • ")
            val remarksCombined = listOfNotNull(
                h.diagonalsBreakdownText.takeIf { it.isNotBlank() }?.let { "কর্ণ/ত্রিভুজ: $it" },
                h.cornerAnglesText.takeIf { it.isNotBlank() }?.let { "কোণ: $it" },
                h.curvedBoundaryText.takeIf { it.isNotBlank() }?.let { "আঁকাবাঁকা সীমানা: $it" },
                h.boundariesCompassText.takeIf { it.isNotBlank() }?.replace("\n", " | ")
            ).joinToString("\n")
            val loadedCfg = cfg.copy(
                reportType = SurveyReportType.DEMARCATION_REPORT,
                title = "মৌজা ডিমার্কেশন ও পরিমাপ রিপোর্ট (${h.sourceName})",
                ownerName = h.ownerName.ifBlank { cfg.ownerName },
                district = h.district.ifBlank { cfg.district },
                upazila = h.upazila.ifBlank { cfg.upazila },
                mouza = h.mouzaName.ifBlank { cfg.mouza },
                jlNumber = h.jlNumber.ifBlank { cfg.jlNumber },
                khatianDagSummary = khDag.ifBlank { cfg.khatianDagSummary },
                scaleLabel = h.scaleLabel.ifBlank { cfg.scaleLabel },
                areaSummaryText = areaText,
                sideLengthsText = h.armsBreakdownText.ifBlank { cfg.sideLengthsText },
                coordinatesText = h.coordinatesSummary.ifBlank { cfg.coordinatesText },
                remarks = remarksCombined.ifBlank { cfg.remarks }
            )
            cfg = loadedCfg
            handoffSketchVertices = h.sketchVerticesFt
            handoffDagLabel = h.dagNumber
            handoffAreaDecimal = h.areaDecimal
            val resolvedInset = withContext(Dispatchers.IO) {
                val cropFromFile = h.sketchCropPath?.takeIf { it.isNotBlank() }?.let { path ->
                    runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
                }
                cropFromFile ?: if (h.sketchVerticesFt.size >= 3) {
                    DemarcationReportEngine.buildMiniFieldSketchBitmap(
                        verticesFt = h.sketchVerticesFt,
                        dagLabel = h.dagNumber,
                        areaDecimal = h.areaDecimal,
                        sizePx = 520
                    )
                } else null
            }
            if (resolvedInset != null) {
                cropInsetBmp = resolvedInset
            }
            toast = "${h.sourceName} থেকে ডিমার্কেশন তথ্য ও নকশা স্কেচ রিপোর্টে লোড হয়েছে!"
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LocalNeuPalette.current.canvas),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp)
        ) {
            WorkstationTopBar(
                titleBn = "পেশাদার সার্ভে রিপোর্ট স্টুডিও",
                subtitleEn = "8 Report Types • A4 / A3 Portrait & Landscape • QR & North Arrow",
                helpTitle = "রিপোর্ট স্টুডিও ব্যবহার গাইড",
                helpSteps = listOf(
                    "৮টি প্রতিবেদনের ধরন (জরিপ মেমো, সীমানা চিহ্নিতকরণ, প্যান্টোগ্রাফ, বিভাজন, ফারায়েজ ইত্যাদি) থেকে নির্বাচন করুন।",
                    "কাগজের মাপ (A4 বা A3), Portrait/Landscape এবং উত্তর তীর ও ভেরিফিকেশন QR চালু করুন।",
                    "'রিপোর্ট প্রিভিউ' দেখে সরাসরি PNG বা PDF হিসেবে সেভ করুন।"
                ),
                onBack = onNavigateBack,
                backTestTag = "report_studio_back_button"
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuSurface(cornerRadius = 20.dp, elevation = 5.dp)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("১. প্রতিবেদনের ধরন, টেমপ্লেট ও পেজ সেটআপ", fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "ডিমার্কেশন রিপোর্ট" to SurveyReportType.DEMARCATION_REPORT,
                                "বহুভুজ নকশা" to SurveyReportType.MEASUREMENT_REPORT,
                                "খতিয়ান" to SurveyReportType.KHATIAN_REPORT,
                                "দলিল" to SurveyReportType.DIVISION_REPORT,
                                "Custom" to SurveyReportType.SURVEY_MEMO
                            ).forEach { (chipLbl, rt) ->
                                FilterChip(
                                    selected = cfg.reportType == rt,
                                    onClick = { cfg = cfg.copy(reportType = rt, title = chipLbl) },
                                    label = { Text(chipLbl, maxLines = 1) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SurveyReportType.entries.forEach { rt ->
                                FilterChip(
                                    selected = cfg.reportType == rt,
                                    onClick = { cfg = cfg.copy(reportType = rt, title = rt.titleBn) },
                                    label = { Text(rt.titleBn, maxLines = 1) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("A4", "A3", "Legal").forEach { ps ->
                                FilterChip(
                                    selected = cfg.pageSize == ps,
                                    onClick = { cfg = cfg.copy(pageSize = ps) },
                                    label = { Text(ps) }
                                )
                            }
                            listOf("Portrait", "Landscape").forEach { ori ->
                                FilterChip(
                                    selected = cfg.orientation == ori,
                                    onClick = { cfg = cfg.copy(orientation = ori) },
                                    label = { Text(ori) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("উত্তর দিক (North Arrow)")
                            Switch(checked = cfg.includeNorthArrow, onCheckedChange = { cfg = cfg.copy(includeNorthArrow = it) })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ভেরিফিকেশন QR ও স্বাক্ষর ব্লক")
                            Switch(
                                checked = cfg.includeQrCode && cfg.includeSignatureBlock,
                                onCheckedChange = { cfg = cfg.copy(includeQrCode = it, includeSignatureBlock = it) }
                            )
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuSurface(cornerRadius = 20.dp, elevation = 5.dp)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("২. মৌজা, পরিমাপ ও মন্তব্য", fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = cfg.title, onValueChange = { cfg = cfg.copy(title = it) }, label = { Text("প্রতিবেদনের শিরোনাম") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = cfg.ownerName, onValueChange = { cfg = cfg.copy(ownerName = it) }, label = { Text("মালিক / প্রজেক্ট") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = cfg.scaleLabel, onValueChange = { cfg = cfg.copy(scaleLabel = it) }, label = { Text("স্কেল") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = cfg.district, onValueChange = { cfg = cfg.copy(district = it) }, label = { Text("জেলা") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = cfg.upazila, onValueChange = { cfg = cfg.copy(upazila = it) }, label = { Text("উপজেলা") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = cfg.mouza, onValueChange = { cfg = cfg.copy(mouza = it) }, label = { Text("মৌজা") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = cfg.jlNumber, onValueChange = { cfg = cfg.copy(jlNumber = it) }, label = { Text("জে.এল.") }, singleLine = true, modifier = Modifier.weight(0.6f))
                            OutlinedTextField(value = cfg.khatianDagSummary, onValueChange = { cfg = cfg.copy(khatianDagSummary = it) }, label = { Text("খতিয়ান ও দাগ") }, singleLine = true, modifier = Modifier.weight(1.4f))
                        }
                        OutlinedTextField(value = cfg.areaSummaryText, onValueChange = { cfg = cfg.copy(areaSummaryText = it) }, label = { Text("জমির পরিমাণ ও ফলাফল") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = cfg.sideLengthsText, onValueChange = { cfg = cfg.copy(sideLengthsText = it) }, label = { Text("বাহুগুলোর দৈর্ঘ্য") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = cfg.coordinatesText, onValueChange = { cfg = cfg.copy(coordinatesText = it) }, label = { Text("স্থানাঙ্ক (Coordinates)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = cfg.remarks, onValueChange = { cfg = cfg.copy(remarks = it) }, label = { Text("সার্ভেয়ার মন্তব্য") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    }
                }

                // Vintage Paper, Fonts & Cropped Map Inset Customization Card
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuSurface(cornerRadius = 20.dp, elevation = 5.dp)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("৩. প্রাচীন কাগজ, ছবির লিংক, ফন্ট ও ম্যাপ স্কেচ ইনসেট", fontWeight = FontWeight.Bold)
                        PaperBackgroundAndUrlControl(
                            paperConfig = paperCfg,
                            onUpdateConfig = { updated -> paperCfg = updated },
                            onPickGalleryImage = {
                                customPaperPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onFeedback = { msg -> toast = msg }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { cropInsetPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (cropInsetBmp != null) "স্কেচ বদলান" else "ক্রপ স্কেচ আপলোড", maxLines = 1)
                            }
                            if (cropInsetBmp != null) {
                                TextButton(onClick = { cropInsetBmp = null; cropUrlInput = "" }) {
                                    Text("স্কেচ সরান")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = cropUrlInput,
                                onValueChange = { cropUrlInput = it },
                                label = { Text("স্কেচ / নকশা ছবির লিংক (ঐচ্ছিক)") },
                                placeholder = { Text("https://example.com/moza_sketch.png") },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val raw = cropUrlInput.trim()
                                    if (raw.isBlank()) {
                                        toast = "আগে স্কেচ ছবির লিংক দিন"
                                        return@Button
                                    }
                                    isLoadingCropUrl = true
                                    scope.launch {
                                        val loaded = VintagePaperRenderer.preloadUrlBitmap(context, raw, maxSample = 1)
                                        isLoadingCropUrl = false
                                        if (loaded != null) {
                                            cropUrlInput = loaded.first
                                            cropInsetBmp = loaded.second
                                            toast = "✓ স্কেচ লিংক থেকে ইনসেট লোড হয়েছে"
                                        } else {
                                            toast = "স্কেচ লিংক লোড করা যায়নি"
                                        }
                                    }
                                },
                                enabled = !isLoadingCropUrl,
                                colors = ButtonDefaults.buttonColors(containerColor = TealSecondary),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = Modifier.height(52.dp)
                            ) {
                                if (isLoadingCropUrl) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                                } else {
                                    Text("স্কেচ লোড", maxLines = 1)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    previewBmp = DocumentAndReportEngine.renderSurveyReportBitmap(
                                        config = cfg,
                                        profile = surveyorProfile,
                                        overridePaperConfig = paperCfg,
                                        cropInsetBitmap = cropInsetBmp,
                                        context = context,
                                        fallbackSketchVerticesFt = handoffSketchVertices,
                                        fallbackDagLabel = handoffDagLabel,
                                        fallbackAreaDecimal = handoffAreaDecimal
                                    )
                                    toast = "${cfg.pageSize} (${cfg.orientation}) রিপোর্ট প্রিভিউ প্রস্তুত!"
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = TealSecondary),
                                modifier = Modifier.weight(1f).testTag("render_report_preview")
                            ) {
                                Text("প্রিভিউ তৈরি")
                            }
                            Button(
                                onClick = {
                                    repo.saveReportConfig(cfg.copy(createdAtMillis = System.currentTimeMillis()))
                                    toast = "রিপোর্ট ডাটাবেজে সেভ হয়েছে!"
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                modifier = Modifier.weight(0.8f)
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("সেভ")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val cfgCopy = cfg
                                    val pCopy = paperCfg
                                    val insetCopy = cropInsetBmp
                                    val vertsCopy = handoffSketchVertices
                                    val dagCopy = handoffDagLabel
                                    val areaCopy = handoffAreaDecimal
                                    scope.launch(Dispatchers.IO) {
                                        val bmp = DocumentAndReportEngine.renderSurveyReportBitmap(
                                            config = cfgCopy,
                                            profile = surveyorProfile,
                                            overridePaperConfig = pCopy,
                                            cropInsetBitmap = insetCopy,
                                            context = context,
                                            fallbackSketchVerticesFt = vertsCopy,
                                            fallbackDagLabel = dagCopy,
                                            fallbackAreaDecimal = areaCopy
                                        )
                                        val res = ExportStreamWriter.savePngBitmap(context, bmp, "Report_${cfgCopy.pageSize}_${System.currentTimeMillis()}")
                                        withContext(Dispatchers.Main) { toast = "রিপোর্ট PNG সেভ: ${res.displayPath}" }
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("export_report_png")
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("PNG", maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    val cfgCopy = cfg
                                    val pCopy = paperCfg
                                    val insetCopy = cropInsetBmp
                                    val vertsCopy = handoffSketchVertices
                                    val dagCopy = handoffDagLabel
                                    val areaCopy = handoffAreaDecimal
                                    scope.launch(Dispatchers.IO) {
                                        val bmp = DocumentAndReportEngine.renderSurveyReportBitmap(
                                            config = cfgCopy,
                                            profile = surveyorProfile,
                                            overridePaperConfig = pCopy,
                                            cropInsetBitmap = insetCopy,
                                            context = context,
                                            fallbackSketchVerticesFt = vertsCopy,
                                            fallbackDagLabel = dagCopy,
                                            fallbackAreaDecimal = areaCopy
                                        )
                                        val res = ExportStreamWriter.savePdfBitmap(context, bmp, "Report_${cfgCopy.pageSize}_${System.currentTimeMillis()}")
                                        withContext(Dispatchers.Main) { toast = "রিপোর্ট PDF সেভ: ${res.displayPath}" }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                modifier = Modifier.weight(1f).testTag("export_report_pdf")
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("PDF", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    val cfgCopy = cfg
                                    scope.launch(Dispatchers.IO) {
                                        val jsonBytes = Json { prettyPrint = true; encodeDefaults = true }
                                            .encodeToString(cfgCopy).toByteArray(Charsets.UTF_8)
                                        val res = ExportStreamWriter.saveBinaryFileToDownloadsWithResult(
                                            context = context,
                                            bytes = jsonBytes,
                                            fileName = "Report_${cfgCopy.pageSize}_${System.currentTimeMillis()}.json",
                                            mimeType = "application/json"
                                        )
                                        withContext(Dispatchers.Main) { toast = "JSON সেভ: ${res.displayPath}" }
                                    }
                                },
                                modifier = Modifier.weight(0.9f).testTag("export_report_json")
                            ) {
                                Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("JSON", maxLines = 1)
                            }
                        }
                    }
                }

                if (previewBmp != null) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.OpenWith, contentDescription = null, modifier = Modifier.size(16.dp), tint = EmeraldPrimary)
                                    Text("প্রিভিউ টেনে লেআউট অফসেট ঠিক করুন", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                                }
                                if (paperCfg.textOffsetX != 0f || paperCfg.textOffsetY != 0f) {
                                    TextButton(onClick = {
                                        paperCfg = paperCfg.copy(textOffsetX = 0f, textOffsetY = 0f)
                                        previewBmp = DocumentAndReportEngine.renderSurveyReportBitmap(
                                            config = cfg,
                                            profile = surveyorProfile,
                                            overridePaperConfig = paperCfg,
                                            cropInsetBitmap = cropInsetBmp,
                                            context = context,
                                            fallbackSketchVerticesFt = handoffSketchVertices,
                                            fallbackDagLabel = handoffDagLabel,
                                            fallbackAreaDecimal = handoffAreaDecimal
                                        )
                                    }) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("রিসেট")
                                    }
                                }
                            }
                            Image(
                                bitmap = previewBmp!!.asImageBitmap(),
                                contentDescription = "Generated Survey Report Preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(440.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White)
                                    .pointerInput(cfg, cropInsetBmp) {
                                        detectDragGestures(
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                paperCfg = paperCfg.copy(
                                                    textOffsetX = (paperCfg.textOffsetX + dragAmount.x * 0.4f).coerceIn(-15f, 60f),
                                                    textOffsetY = (paperCfg.textOffsetY + dragAmount.y * 0.4f).coerceIn(-15f, 80f)
                                                )
                                            },
                                            onDragEnd = {
                                                previewBmp = DocumentAndReportEngine.renderSurveyReportBitmap(
                                                    config = cfg,
                                                    profile = surveyorProfile,
                                                    overridePaperConfig = paperCfg,
                                                    cropInsetBitmap = cropInsetBmp,
                                                    context = context,
                                                    fallbackSketchVerticesFt = handoffSketchVertices,
                                                    fallbackDagLabel = handoffDagLabel,
                                                    fallbackAreaDecimal = handoffAreaDecimal
                                                )
                                            }
                                        )
                                    }
                            )
                        }
                    }
                }
            }
        }

        BottomSwipeToastBanner(
            message = toast,
            onDismiss = { toast = null },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
        )
    }
}
