package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppPreferences
import com.example.data.WorkstationRepository
import com.example.engine.DocumentAndReportEngine
import com.example.engine.ExportStreamWriter
import com.example.model.CustomKhatianDocument
import com.example.model.DeedDraftDocument
import com.example.model.DeedTemplateType
import com.example.model.PaperEngineConfig
import com.example.model.PaperPreset
import com.example.model.SavedSurveyProject
import com.example.ui.components.BottomSwipeToastBanner
import com.example.ui.components.VintagePaperRenderer
import com.example.ui.components.VintageStampPaperCard
import com.example.ui.components.resolveComposeFontFamily
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.TealSecondary
import com.example.ui.theme.neuSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

@Composable
fun DeedStudioScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) { WorkstationRepository.getInstance(context) }
    val prefs = remember(context) { AppPreferences(context) }
    var doc by remember {
        mutableStateOf(
            DeedDraftDocument(
                id = UUID.randomUUID().toString(),
                templateType = DeedTemplateType.SAFKABALA_SALE,
                title = "সাফ-কবলা দলিল (খসড়া)",
                district = "গাজীপুর",
                upazila = "গাজীপুর সদর",
                mouza = "পুবাইল",
                jlNumber = "৮৫",
                khatianType = "বিএস (BS)",
                areaDecimal = "10.00",
                bangabdaDate = DocumentAndReportEngine.formatBangabdaDate()
            )
        )
    }
    var paperCfg by remember { mutableStateOf(VintagePaperRenderer.defaultConfig) }
    var pageSize by remember { mutableStateOf("A4") }
    var showAutoGenDialog by remember { mutableStateOf(false) }
    var autoGenKhatians by remember { mutableStateOf<List<CustomKhatianDocument>>(emptyList()) }
    var autoGenProjects by remember { mutableStateOf<List<SavedSurveyProject>>(emptyList()) }
    var toast by remember { mutableStateOf<String?>(null) }
    val previewText = remember(doc) { DocumentAndReportEngine.buildDeedText(doc) }

    val customPaperLauncher = rememberLauncherForActivityResult(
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
            doc = doc.copy(paperConfig = paperCfg)
            toast = "কাস্টম পুরাতন কাগজের ছবি যুক্ত হয়েছে!"
        }
    }

    LaunchedEffect(Unit) {
        repo.consumeMeasuredPlotHandoff()?.let { h ->
            val compassLines = h.boundariesCompassText.lines()
            fun findBoundary(prefix: String): String =
                compassLines.firstOrNull { it.trim().startsWith(prefix) }
                    ?.substringAfter(":")?.trim().orEmpty()
            val extra = buildString {
                if (h.armsBreakdownText.isNotBlank()) appendLine("বাহুসমূহ: ${h.armsBreakdownText}")
                if (h.diagonalsBreakdownText.isNotBlank()) appendLine("কর্ণ/ত্রিভুজ: ${h.diagonalsBreakdownText}")
                if (h.cornerAnglesText.isNotBlank()) appendLine("কোণসমূহ: ${h.cornerAnglesText}")
                if (h.curvedBoundaryText.isNotBlank()) appendLine("আঁকাবাঁকা সীমানা: ${h.curvedBoundaryText}")
                if (h.scaleLabel.isNotBlank()) appendLine("স্কেল: ${h.scaleLabel}")
            }.trim()
            doc = doc.copy(
                district = h.district.ifBlank { doc.district },
                upazila = h.upazila.ifBlank { doc.upazila },
                mouza = h.mouzaName.ifBlank { doc.mouza },
                jlNumber = h.jlNumber.ifBlank { doc.jlNumber },
                khatianNumber = h.khatianNumber.ifBlank { doc.khatianNumber },
                dagNumber = h.dagNumber.ifBlank { doc.dagNumber },
                firstPartyName = h.ownerName.ifBlank { doc.firstPartyName },
                areaDecimal = if (h.areaDecimal > 0.0) String.format(Locale.US, "%.2f", h.areaDecimal) else doc.areaDecimal,
                boundaryNorth = findBoundary("উত্তর").ifBlank { doc.boundaryNorth },
                boundarySouth = findBoundary("দক্ষিণ").ifBlank { doc.boundarySouth },
                boundaryEast = findBoundary("পূর্ব").ifBlank { doc.boundaryEast },
                boundaryWest = findBoundary("পশ্চিম").ifBlank { doc.boundaryWest },
                customFieldsText = extra.ifBlank { doc.customFieldsText },
                bangabdaDate = DocumentAndReportEngine.formatBangabdaDate(),
                termsAndConditions = DocumentAndReportEngine.defaultTermsForTemplate(doc.templateType, doc.languageBn)
            )
            toast = "${h.sourceName} থেকে দাগ #${h.dagNumber.ifBlank { "-" }} দলিলে অটো-লোড হয়েছে!"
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
                titleBn = "দলিল ও আইনি খসড়া স্টুডিও",
                subtitleEn = "12 Editable BD Deed Templates • Bangla/English • PDF & .DOCX",
                helpTitle = "দলিল খসড়া স্টুডিও গাইড",
                helpSteps = listOf(
                    "উপরের ১২টি টেমপ্লেট থেকে সাফ-কবলা, বণ্টননামা, হেবা, বায়না, হলফনামা, দখলনামা বা জরিপ চুক্তি বাছুন।",
                    "পক্ষদ্বয়ের নাম, NID, জমির তফসিল ও ৪ দিকের চৌহদ্দি পূরণ করে নিচে লাইভ প্রিভিউ দেখুন।",
                    "Microsoft Word (.docx) বা PDF ফরম্যাটে সেভ করে অভিজ্ঞ আইনজীবী বা দলিল লেখকের সাথে চূড়ান্ত করুন।"
                ),
                onBack = onNavigateBack,
                backTestTag = "deed_studio_back_button"
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    LegalPrecisionNoticeBanner(
                        text = DocumentAndReportEngine.LEGAL_DRAFT_DISCLAIMER_BN
                    )
                }

                // Auto-Generate Deed Banner
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuSurface(cornerRadius = 18.dp, elevation = 4.dp)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("অটো-জেনারেট দলিল (১০০৳ পুরাতন কাগজ)", fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                            Text("সংরক্ষিত খতিয়ান/মৌজা ম্যাপ বা প্রজেক্ট থেকে ১ ক্লিকেই সম্পূর্ণ দলিল তৈরি করুন", style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val khList = runCatching { prefs.customKhatiansFlow.first() }.getOrDefault(emptyList())
                                    val prList = runCatching { prefs.savedProjectsFlow.first() }.getOrDefault(emptyList())
                                    withContext(Dispatchers.Main) {
                                        autoGenKhatians = khList
                                        autoGenProjects = prList
                                        showAutoGenDialog = true
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            modifier = Modifier.testTag("deed_auto_generate_btn")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("অটো জেনারেট")
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuSurface(cornerRadius = 20.dp, elevation = 5.dp)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("১. দলিলের ধরন (১২টি টেমপ্লেট)", fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(if (doc.languageBn) "বাংলা" else "English", style = MaterialTheme.typography.labelMedium)
                                Spacer(Modifier.width(6.dp))
                                Switch(
                                    checked = doc.languageBn,
                                    onCheckedChange = {
                                        doc = doc.copy(
                                            languageBn = it,
                                            title = if (it) doc.templateType.titleBn else doc.templateType.titleEn
                                        )
                                    }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DeedTemplateType.entries.forEach { t ->
                                FilterChip(
                                    selected = doc.templateType == t,
                                    onClick = {
                                        doc = doc.copy(
                                            templateType = t,
                                            title = if (doc.languageBn) t.titleBn else t.titleEn
                                        )
                                    },
                                    label = { Text(if (doc.languageBn) t.titleBn else t.titleEn, maxLines = 1) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = doc.title,
                            onValueChange = { doc = doc.copy(title = it) },
                            label = { Text("দলিলের শিরোনাম") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Party 1 & Party 2
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuSurface(cornerRadius = 20.dp, elevation = 5.dp)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("২. ১ম ও ২য় পক্ষের বিবরণ", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = doc.firstPartyName,
                                onValueChange = { doc = doc.copy(firstPartyName = it) },
                                label = { Text("১ম পক্ষ (দাতা/বিক্রেতা)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = doc.firstPartyFather,
                                onValueChange = { doc = doc.copy(firstPartyFather = it) },
                                label = { Text("পিতা/স্বামী") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = doc.firstPartyNid,
                                onValueChange = { doc = doc.copy(firstPartyNid = it) },
                                label = { Text("১ম পক্ষের NID") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = doc.firstPartyAddress,
                                onValueChange = { doc = doc.copy(firstPartyAddress = it) },
                                label = { Text("ঠিকানা") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = doc.secondPartyName,
                                onValueChange = { doc = doc.copy(secondPartyName = it) },
                                label = { Text("২য় পক্ষ (গ্রহীতা/ক্রেতা)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = doc.secondPartyFather,
                                onValueChange = { doc = doc.copy(secondPartyFather = it) },
                                label = { Text("পিতা/স্বামী") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = doc.secondPartyNid,
                                onValueChange = { doc = doc.copy(secondPartyNid = it) },
                                label = { Text("২য় পক্ষের NID") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = doc.secondPartyAddress,
                                onValueChange = { doc = doc.copy(secondPartyAddress = it) },
                                label = { Text("ঠিকানা") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Schedule & Chouhoddi
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuSurface(cornerRadius = 20.dp, elevation = 5.dp)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("৩. জমির তফসিল ও ৪-দিক চৌহদ্দি", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = doc.district, onValueChange = { doc = doc.copy(district = it) }, label = { Text("জেলা") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = doc.upazila, onValueChange = { doc = doc.copy(upazila = it) }, label = { Text("উপজেলা") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = doc.mouza, onValueChange = { doc = doc.copy(mouza = it) }, label = { Text("মৌজা") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = doc.jlNumber, onValueChange = { doc = doc.copy(jlNumber = it) }, label = { Text("জে.এল.") }, singleLine = true, modifier = Modifier.weight(0.7f))
                            OutlinedTextField(value = doc.khatianNumber, onValueChange = { doc = doc.copy(khatianNumber = it) }, label = { Text("খতিয়ান") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = doc.dagNumber, onValueChange = { doc = doc.copy(dagNumber = it) }, label = { Text("দাগ নং") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = doc.areaDecimal, onValueChange = { doc = doc.copy(areaDecimal = it) }, label = { Text("পরিমাণ (শতাংশ)") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = doc.transactionValueBdt, onValueChange = { doc = doc.copy(transactionValueBdt = it) }, label = { Text("মূল্য (টাকা)") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = doc.boundaryNorth, onValueChange = { doc = doc.copy(boundaryNorth = it) }, label = { Text("উত্তরে") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = doc.boundarySouth, onValueChange = { doc = doc.copy(boundarySouth = it) }, label = { Text("দক্ষিণে") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = doc.boundaryEast, onValueChange = { doc = doc.copy(boundaryEast = it) }, label = { Text("পূর্বে") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = doc.boundaryWest, onValueChange = { doc = doc.copy(boundaryWest = it) }, label = { Text("পশ্চিমে") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(
                            value = doc.termsAndConditions,
                            onValueChange = { doc = doc.copy(termsAndConditions = it) },
                            label = { Text("কাস্টম শর্তাবলি (ফাঁকা রাখলে ডিফল্ট শর্ত যুক্ত হবে)") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (doc.templateType == DeedTemplateType.CUSTOM_BLANK || doc.customFieldsText.isNotBlank()) {
                            OutlinedTextField(
                                value = doc.customFieldsText,
                                onValueChange = { doc = doc.copy(customFieldsText = it) },
                                label = { Text("কাস্টম খালি নথির অতিরিক্ত তথ্য / কলাম (Custom Fields)") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth().testTag("deed_custom_fields_input")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = doc.witness1, onValueChange = { doc = doc.copy(witness1 = it) }, label = { Text("১ম সাক্ষী") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = doc.witness2, onValueChange = { doc = doc.copy(witness2 = it) }, label = { Text("২য় সাক্ষী") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                }

                // Live Preview & Export
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuSurface(cornerRadius = 20.dp, elevation = 5.dp)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("প্রাচীন কাগজ প্রিভিউ ও রপ্তানি", fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("পুরাতন কাগজ", style = MaterialTheme.typography.labelSmall)
                                Spacer(Modifier.width(4.dp))
                                Switch(
                                    checked = paperCfg.enabled && paperCfg.preset != PaperPreset.CLEAN_WHITE,
                                    onCheckedChange = { on ->
                                        paperCfg = if (on) {
                                            paperCfg.copy(enabled = true, preset = PaperPreset.TORN_100_STAMP)
                                        } else {
                                            paperCfg.copy(enabled = false, preset = PaperPreset.CLEAN_WHITE)
                                        }
                                        doc = doc.copy(paperConfig = paperCfg)
                                    }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PaperPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = paperCfg.preset == preset,
                                    onClick = {
                                        paperCfg = paperCfg.copy(preset = preset, enabled = preset != PaperPreset.CLEAN_WHITE)
                                        doc = doc.copy(paperConfig = paperCfg)
                                    },
                                    label = { Text(preset.labelBn, maxLines = 1) }
                                )
                            }
                        }

                        // Custom Old Paper Upload + Page Size + Fonts + Brightness + Multiply + Watermark
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    customPaperLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.weight(1f).testTag("deed_upload_custom_paper")
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (paperCfg.customPaperUri != null) "নিজস্ব কাগজ বদলান" else "পুরাতন কাগজ আপলোড", maxLines = 1)
                            }
                            if (paperCfg.customPaperUri != null) {
                                TextButton(onClick = {
                                    paperCfg = paperCfg.copy(customPaperUri = null)
                                    doc = doc.copy(paperConfig = paperCfg)
                                }) {
                                    Text("রিসেট")
                                }
                            }
                            listOf("A4", "Legal").forEach { ps ->
                                FilterChip(
                                    selected = pageSize == ps,
                                    onClick = { pageSize = ps },
                                    label = { Text(ps) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(
                                "noto_serif" to "Noto Serif (সরকারি)",
                                "noto_sans" to "Noto Sans (আধুনিক)",
                                "galada" to "হাতের লেখা (Galada)"
                            ).forEach { (id, lbl) ->
                                FilterChip(
                                    selected = paperCfg.fontStyleId == id,
                                    onClick = {
                                        paperCfg = paperCfg.copy(fontStyleId = id)
                                        doc = doc.copy(paperConfig = paperCfg)
                                    },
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
                                value = paperCfg.paperBrightness,
                                onValueChange = {
                                    paperCfg = paperCfg.copy(paperBrightness = it)
                                    doc = doc.copy(paperConfig = paperCfg)
                                },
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
                                checked = paperCfg.useMultiplyBlend,
                                onCheckedChange = {
                                    paperCfg = paperCfg.copy(useMultiplyBlend = it)
                                    doc = doc.copy(paperConfig = paperCfg)
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ওয়াটারমার্ক (ভূমি সেবা ডিজিটাল)", style = MaterialTheme.typography.bodySmall)
                            Switch(
                                checked = paperCfg.enableWatermark,
                                onCheckedChange = {
                                    paperCfg = paperCfg.copy(enableWatermark = it)
                                    doc = doc.copy(paperConfig = paperCfg)
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("পরিষ্কার সাদা কপিও সাথে সেভ করুন", style = MaterialTheme.typography.bodySmall)
                            Switch(
                                checked = paperCfg.saveCleanCopyAlongside,
                                onCheckedChange = {
                                    paperCfg = paperCfg.copy(saveCleanCopyAlongside = it)
                                    doc = doc.copy(paperConfig = paperCfg)
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.OpenWith, contentDescription = null, modifier = Modifier.size(16.dp), tint = EmeraldPrimary)
                                Text("প্রিভিউ টেনে লেখা অবস্থান ঠিক করুন", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                            }
                            if (paperCfg.textOffsetX != 0f || paperCfg.textOffsetY != 0f) {
                                IconButton(
                                    onClick = {
                                        paperCfg = paperCfg.copy(textOffsetX = 0f, textOffsetY = 0f)
                                        doc = doc.copy(paperConfig = paperCfg)
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Reset Position", modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        val selectedFontFamily = resolveComposeFontFamily(paperCfg.fontStyleId)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(Unit) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        paperCfg = paperCfg.copy(
                                            textOffsetX = (paperCfg.textOffsetX + dragAmount.x).coerceIn(-40f, 90f),
                                            textOffsetY = (paperCfg.textOffsetY + dragAmount.y).coerceIn(-40f, 120f)
                                        )
                                        doc = doc.copy(paperConfig = paperCfg)
                                    }
                                }
                        ) {
                            VintageStampPaperCard(
                                headerTitle = doc.title.ifBlank { doc.templateType.titleBn },
                                stampBadge = paperCfg.preset.badgeBn,
                                serialNumber = "নং- ${doc.id.take(8).uppercase()}",
                                disclaimerText = if (doc.languageBn) DocumentAndReportEngine.LEGAL_DRAFT_DISCLAIMER_BN else DocumentAndReportEngine.LEGAL_DRAFT_DISCLAIMER_EN,
                                paperConfig = paperCfg
                            ) {
                                Text(
                                    text = previewText,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = selectedFontFamily,
                                    color = androidx.compose.ui.graphics.Color(0xFF2B1C10)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = {
                                    repo.saveDeedDraft(doc.copy(paperConfig = paperCfg, updatedAtMillis = System.currentTimeMillis()))
                                    toast = "দলিল খসড়া ভল্টে সেভ হয়েছে!"
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                modifier = Modifier.weight(1f).testTag("save_deed_draft")
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("সেভ", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    val snapDoc = doc.copy(paperConfig = paperCfg)
                                    val snapCfg = paperCfg
                                    val snapSize = pageSize
                                    scope.launch(Dispatchers.IO) {
                                        val bmp = DocumentAndReportEngine.renderDeedDraftBitmap(
                                            snapDoc,
                                            overridePaperConfig = snapCfg,
                                            context = context,
                                            pageSize = snapSize
                                        )
                                        val res = ExportStreamWriter.savePdfBitmap(context, bmp, "Deed_${snapDoc.templateType.name}")
                                        if (snapCfg.saveCleanCopyAlongside && snapCfg.enabled) {
                                            val cleanBmp = DocumentAndReportEngine.renderDeedDraftBitmap(
                                                snapDoc,
                                                overridePaperConfig = snapCfg.copy(enabled = false, preset = PaperPreset.CLEAN_WHITE),
                                                context = context,
                                                pageSize = snapSize
                                            )
                                            ExportStreamWriter.savePdfBitmap(context, cleanBmp, "Deed_${snapDoc.templateType.name}_CLEAN")
                                        }
                                        withContext(Dispatchers.Main) {
                                            toast = "PDF সেভ: ${res.displayPath}"
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("export_deed_pdf")
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("PDF", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    val snapDoc = doc.copy(paperConfig = paperCfg)
                                    val snapCfg = paperCfg
                                    val snapSize = pageSize
                                    scope.launch(Dispatchers.IO) {
                                        val bmp = DocumentAndReportEngine.renderDeedDraftBitmap(
                                            snapDoc,
                                            overridePaperConfig = snapCfg,
                                            context = context,
                                            pageSize = snapSize
                                        )
                                        val res = ExportStreamWriter.savePngBitmap(context, bmp, "Deed_${snapDoc.templateType.name}")
                                        if (snapCfg.saveCleanCopyAlongside && snapCfg.enabled) {
                                            val cleanBmp = DocumentAndReportEngine.renderDeedDraftBitmap(
                                                snapDoc,
                                                overridePaperConfig = snapCfg.copy(enabled = false, preset = PaperPreset.CLEAN_WHITE),
                                                context = context,
                                                pageSize = snapSize
                                            )
                                            ExportStreamWriter.savePngBitmap(context, cleanBmp, "Deed_${snapDoc.templateType.name}_CLEAN")
                                        }
                                        withContext(Dispatchers.Main) {
                                            toast = "PNG সেভ: ${res.displayPath}"
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("deed_export_png")
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("PNG", maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    val titleCopy = doc.title
                                    val bodyCopy = previewText
                                    val tmplName = doc.templateType.name
                                    scope.launch(Dispatchers.IO) {
                                        val bytes = DocumentAndReportEngine.buildDocxBytes(titleCopy, bodyCopy)
                                        val res = DocumentAndReportEngine.saveBinaryDocument(
                                            context,
                                            "Deed_${tmplName}_${System.currentTimeMillis()}.docx",
                                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                            bytes
                                        )
                                        withContext(Dispatchers.Main) {
                                            toast = "Word (.docx) সেভ: ${res.displayPath}"
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = TealSecondary),
                                modifier = Modifier.weight(1f).testTag("export_deed_docx")
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("DOCX", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        if (showAutoGenDialog) {
            AlertDialog(
                onDismissRequest = { showAutoGenDialog = false },
                title = { Text("অটো-জেনারেট দলিল উৎস নির্বাচন", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("সংরক্ষিত খতিয়ান, মৌজা ম্যাপ বা প্রজেক্ট থেকে স্বয়ংক্রিয়ভাবে দলিলের তথ্য ও শর্ত তৈরি করুন:", style = MaterialTheme.typography.bodySmall)
                        autoGenKhatians.take(4).forEach { kh ->
                            Surface(
                                color = EmeraldPrimary.copy(alpha = 0.09f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        val totalDec = kh.dags.sumOf { it.thisKhatianDecimal.takeIf { d -> d > 0 } ?: it.totalDecimal }
                                        val firstOwner = kh.owners.firstOrNull()
                                        doc = doc.copy(
                                            district = kh.district.ifBlank { doc.district },
                                            upazila = kh.upazila.ifBlank { doc.upazila },
                                            mouza = kh.mouzaName.ifBlank { doc.mouza },
                                            jlNumber = kh.jlNumber.ifBlank { doc.jlNumber },
                                            khatianType = kh.khatianType,
                                            khatianNumber = kh.khatianNumber,
                                            dagNumber = kh.dags.joinToString(", ") { it.dagNumber },
                                            landClass = kh.dags.firstOrNull()?.landClass ?: doc.landClass,
                                            areaDecimal = if (totalDec > 0.0) String.format(Locale.US, "%.2f", totalDec) else doc.areaDecimal,
                                            firstPartyName = firstOwner?.name ?: doc.firstPartyName,
                                            firstPartyAddress = firstOwner?.address ?: doc.firstPartyAddress,
                                            bangabdaDate = DocumentAndReportEngine.formatBangabdaDate(),
                                            termsAndConditions = DocumentAndReportEngine.defaultTermsForTemplate(doc.templateType, doc.languageBn)
                                        )
                                        paperCfg = paperCfg.copy(enabled = true, preset = PaperPreset.TORN_100_STAMP)
                                        showAutoGenDialog = false
                                        toast = "খতিয়ান নং ${kh.khatianNumber} থেকে দলিল অটো-তৈরি হয়েছে!"
                                    }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("খতিয়ান #${kh.khatianNumber} — ${kh.mouzaName}", fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                    Text("${kh.owners.firstOrNull()?.name ?: "মালিক"} • ${kh.dags.size} দাগ", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        autoGenProjects.take(3).forEach { pr ->
                            Surface(
                                color = TealSecondary.copy(alpha = 0.09f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        val firstPlot = pr.savedPlots.firstOrNull()
                                        doc = doc.copy(
                                            title = "${doc.templateType.titleBn} — ${pr.title}",
                                            khatianNumber = firstPlot?.khatianNumber?.ifBlank { doc.khatianNumber } ?: doc.khatianNumber,
                                            dagNumber = pr.savedPlots.mapNotNull { it.dagNumber.takeIf(String::isNotBlank) }.joinToString(", ").ifBlank { doc.dagNumber },
                                            areaDecimal = if (pr.decimalArea > 0.0) String.format(Locale.US, "%.2f", pr.decimalArea) else doc.areaDecimal,
                                            firstPartyName = firstPlot?.ownerName?.ifBlank { doc.firstPartyName } ?: doc.firstPartyName,
                                            bangabdaDate = DocumentAndReportEngine.formatBangabdaDate(),
                                            termsAndConditions = DocumentAndReportEngine.defaultTermsForTemplate(doc.templateType, doc.languageBn)
                                        )
                                        paperCfg = paperCfg.copy(enabled = true, preset = PaperPreset.TORN_100_STAMP)
                                        showAutoGenDialog = false
                                        toast = "প্রজেক্ট '${pr.title}' থেকে দলিল অটো-তৈরি হয়েছে!"
                                    }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("ম্যাপ প্রজেক্ট: ${pr.title}", fontWeight = FontWeight.Bold, color = TealSecondary)
                                    Text("${String.format(Locale.US, "%.2f", pr.decimalArea)} শতক • ${pr.itemCount} দাগ", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .testTag("auto_gen_bd_sample_btn")
                                .clickable {
                                    val uni = repo.snapshot.value.unifiedProjects.firstOrNull()
                                    doc = doc.copy(
                                        firstPartyName = uni?.ownerName?.ifBlank { "মোঃ আবদুর রহিম" } ?: "মোঃ আবদুর রহিম",
                                        firstPartyFather = "মৃত হাজী আবদুল করিম",
                                        firstPartyAddress = "গ্রাম: পুবাইল, গাজীপুর",
                                        secondPartyName = "মোছাঃ সালমা বেগম",
                                        secondPartyFather = "মোঃ রফিকুল ইসলাম",
                                        secondPartyAddress = "টঙ্গী, গাজীপুর",
                                        district = uni?.district?.ifBlank { "গাজীপুর" } ?: "গাজীপুর",
                                        upazila = uni?.upazila?.ifBlank { "গাজীপুর সদর" } ?: "গাজীপুর সদর",
                                        mouza = uni?.mouza?.ifBlank { "পুবাইল" } ?: "পুবাইল",
                                        jlNumber = uni?.jlNumber?.ifBlank { "৮৫" } ?: "৮৫",
                                        khatianNumber = uni?.khatianNumbers?.ifBlank { "৪১২" } ?: "৪১২",
                                        dagNumber = uni?.dagNumbers?.ifBlank { "১০৪২, ১০৪৩" } ?: "১০৪২, ১০৪৩",
                                        areaDecimal = if ((uni?.totalDecimalArea ?: 0.0) > 0.0) String.format(Locale.US, "%.2f", uni!!.totalDecimalArea) else "12.50",
                                        transactionValueBdt = "1500000",
                                        boundaryNorth = "পাকা রাস্তা",
                                        boundarySouth = "দাগ নং ১০৪৫",
                                        boundaryEast = "দাগ নং ১০৪৪",
                                        boundaryWest = "খাল পাড়",
                                        witness1 = "মোঃ কামাল হোসেন",
                                        witness2 = "মোঃ শফিকুল ইসলাম",
                                        bangabdaDate = DocumentAndReportEngine.formatBangabdaDate(),
                                        termsAndConditions = DocumentAndReportEngine.defaultTermsForTemplate(doc.templateType, doc.languageBn)
                                    )
                                    paperCfg = paperCfg.copy(enabled = true, preset = PaperPreset.TORN_100_STAMP)
                                    showAutoGenDialog = false
                                    toast = "সম্পূর্ণ বাংলাদেশি ১০০৳ স্ট্যাম্প দলিল অটো-তৈরি হয়েছে!"
                                }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("স্ট্যান্ডার্ড বাংলাদেশি দলিল টেমপ্লেট (অটো-ফিল)", fontWeight = FontWeight.Bold)
                                Text("সম্পূর্ণ পক্ষ, চৌহদ্দি, বঙ্গাব্দ তারিখ ও কথায় টাকা অটো পূরণ", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showAutoGenDialog = false }) { Text("বন্ধ") }
                }
            )
        }

        BottomSwipeToastBanner(
            message = toast,
            onDismiss = { toast = null },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
        )
    }
}
