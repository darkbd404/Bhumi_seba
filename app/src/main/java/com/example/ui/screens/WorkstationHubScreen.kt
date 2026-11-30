package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AddRoad
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsSuggest
import androidx.compose.material.icons.rounded.SquareFoot
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MasterCadRepository
import com.example.data.WorkstationRepository
import com.example.ui.components.BottomSwipeToastBanner
import com.example.ui.components.NeuFeatureCard
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.SurveyGold
import com.example.ui.theme.TealSecondary

private enum class HubCategory(val labelBn: String) {
    ALL("সকল"),
    MOUZA("মৌজা ও স্যাটেলাইট"),
    DEED("দলিল (পুরাতন কাগজ)"),
    KHATIAN("কাস্টম খতিয়ান ও পর্চা"),
    REPORTS_FILES("কাস্টম মেকার ও রিপোর্ট"),
    LAND_OFFICE("সেবা ও ভল্ট")
}

private data class WorkstationModuleItem(
    val number: Int,
    val titleBn: String,
    val subtitle: String,
    val badge: String,
    val category: HubCategory,
    val accent: Color,
    val icon: ImageVector,
    val keywords: String,
    val testTag: String,
    val onOpen: () -> Unit
)

@Composable
fun WorkstationHubScreen(
    onBack: () -> Unit,
    onOpenMouzaPdf: () -> Unit,
    onOpenPdfCad: () -> Unit,
    onOpenPantograph: () -> Unit,
    onOpenRealMap: () -> Unit,
    onOpenGpsGis: () -> Unit,
    onOpenTools: (String) -> Unit,
    onOpenPolygonDivider: () -> Unit,
    onOpenCustomKhatian: () -> Unit,
    onOpenDeedStudio: () -> Unit,
    onOpenScannerOcr: () -> Unit,
    onOpenReportStudio: () -> Unit,
    onOpenLandDatabase: () -> Unit,
    onOpenLegalLibrary: () -> Unit,
    onOpenCustomBuilder: () -> Unit,
    onOpenServices: () -> Unit,
    onOpenOldMouzaLab: () -> Unit = {},
    onOpenFieldInstruments: () -> Unit = {},
    onOpenOnlineServiceWorkbench: () -> Unit = {},
    onOpenRevenueDueDiligence: () -> Unit = {},
    onOpenDeedLabPro: () -> Unit = {},
    onOpenAreaInvestigation: () -> Unit = {},
    onOpenSpecializedTools: () -> Unit = {},
    onOpenCustomServiceEngine: () -> Unit = {},
    onOpenUniversalArchive: () -> Unit = {},
    onOpenCadEngine: (String) -> Unit = {},
    onOpenDimensionSystem: (String) -> Unit = {},
    onOpenCogoEngine: (String) -> Unit = {},
    onOpenHistoricalDeed: () -> Unit = {},
    onOpenDocumentArchiver: () -> Unit = {},
    onOpenAcLandOffice: (String) -> Unit = {},
    onOpenFieldToCad: () -> Unit = {},
    onOpenSurfaceTopo: () -> Unit = {},
    onOpenRoadAccess: () -> Unit = {},
    onOpenAutomatedSchedule: () -> Unit = {},
    onOpenSurveyQuality: () -> Unit = {},
    onOpenFileCompatibility: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repo = remember(context) { WorkstationRepository.getInstance(context) }
    val masterRepo = remember(context) { MasterCadRepository.getInstance(context) }
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(HubCategory.ALL) }
    var toast by remember { mutableStateOf<String?>(null) }

    val modules = remember {
        listOf(
            WorkstationModuleItem(1, "মৌজা নকশা, স্কেল ও ডিমার্কেশন", "PDF/ছবি/ক্যামেরা, স্কেল ক্যালিব্রেশন, দাগ-বাহু ও আলাদা ডিমার্কেশন PNG/PDF", "Demarcation", HubCategory.MOUZA, EmeraldPrimary, Icons.Rounded.PictureAsPdf, "mouza pdf map scale dag demarcation", "hub_mod_1", onOpenMouzaPdf),
            WorkstationModuleItem(2, "রিয়েল স্যাটেলাইট ও ডিমার্কেশন", "Google/Esri/OSM, মৌজা ওভারলে, বাহু মাপ, ডিমার্কেশন PNG/PDF ও KMZ", "Satellite", HubCategory.MOUZA, TealSecondary, Icons.Rounded.Public, "satellite map overlay google esri kmz", "hub_mod_4", onOpenRealMap),
            WorkstationModuleItem(3, "পলিগন জমি বিভাজন (Auto Split)", "নকশা থেকে সমান/শতাংশ/রাস্তা রেখে প্লট ভাগ ও চিত্র সেভ", "Auto Split", HubCategory.MOUZA, Color(0xFFD81B60), Icons.Rounded.ContentCut, "divider split road percentage polygon", "hub_mod_7", onOpenPolygonDivider),
            WorkstationModuleItem(4, "কাস্টম দলিল মেকার (পুরাতন কাগজ)", "ম্যানুয়াল ইনপুট/অটো-জেনারেট — পুরাতন দলিল ও ১০০৳ স্ট্যাম্প কাগজে PNG/PDF", "Old Deed", HubCategory.DEED, Color(0xFF8E24AA), Icons.Rounded.Gavel, "deed safkabala heba bayna old paper vintage", "hub_mod_10", onOpenDeedStudio),
            WorkstationModuleItem(5, "কাস্টম খতিয়ান মেকার (ভিন্টেজ)", "CS/SA/RS/BS/BRS খতিয়ান, ১৬ আনা হিস্যা ও পুরাতন কাগজে PNG/PDF", "Khatian", HubCategory.KHATIAN, Color(0xFF0F6B54), Icons.Rounded.Description, "khatian cs sa rs bs brs dag hissa vintage", "hub_mod_8", onOpenCustomKhatian),
            WorkstationModuleItem(6, "কাস্টম ডিমার্কেশন ও মোজা রিপোর্ট", "মৌজা ইনসেট, ০\"–৭\" রুলার, কম্পাস, পুরাতন কাগজ আপলোড ও A4/A3/Legal PNG/PDF", "Report", HubCategory.REPORTS_FILES, Color(0xFF1565C0), Icons.Rounded.Summarize, "report memo demarcation a4 a3 legal qr", "hub_mod_12", onOpenReportStudio),
            WorkstationModuleItem(7, "পুরাতন দলিল পুনর্গঠন ও বাংলা OCR", "ছেঁড়া/পুরাতন স্ক্যান পরিষ্কার ও প্রাচীন দলিল খসড়া", "Vintage Deed", HubCategory.DEED, Color(0xFF6D4C41), Icons.Rounded.HistoryEdu, "historical deed cleanup ocr bangla vintage paper", "hub_mod_hist_deed", onOpenHistoricalDeed),
            WorkstationModuleItem(8, "ঐতিহাসিক দলিল সংরক্ষণাগার", "১২+ পুরাতন আমলের দলিল ও পর্চা টেমপ্লেট স্ক্রলযোগ্য পুরাতন কাগজে", "Archiver", HubCategory.DEED, Color(0xFF5D4037), Icons.Rounded.Inventory2, "document archiver parchment vintage templates deed", "hub_mod_doc_archiver", onOpenDocumentArchiver),
            WorkstationModuleItem(9, "স্বয়ংক্রিয় তফসিল ও চৌহদ্দি মেকার", "চৌহদ্দি, সাবেক-হাল দাগ ও তফসিল পুরাতন কাগজে তৈরি", "Tafsil", HubCategory.REPORTS_FILES, Color(0xFF8D6E63), Icons.Rounded.Description, "automated schedule tafsil boundary vintage", "hub_mod_auto_schedule", onOpenAutomatedSchedule),
            WorkstationModuleItem(10, "কাস্টম ডকুমেন্ট ও টেমপ্লেট বিল্ডার", "নিজস্ব ফিল্ড ইনপুট দিয়ে অটো-জেনারেটেড কাস্টম নথি ও JSON রপ্তানি", "Custom Make", HubCategory.REPORTS_FILES, Color(0xFF5E35B1), Icons.Rounded.Build, "custom template form builder auto generate json", "hub_mod_17", onOpenCustomBuilder),
            WorkstationModuleItem(11, "ডকুমেন্ট স্ক্যানার ও বাংলা OCR", "বাংলা/ইংরেজি খতিয়ান ও দলিলের ছবি থেকে তথ্য এক্সট্র্যাক্ট", "Bangla OCR", HubCategory.KHATIAN, Color(0xFFE65100), Icons.Rounded.DocumentScanner, "scanner ocr bangla extract table", "hub_mod_11", onOpenScannerOcr),
            WorkstationModuleItem(12, "ব্যক্তিগত ভূমি ডাটাবেজ ও ভল্ট", "মালিক/মৌজা ফোল্ডার, AES-256 ব্যাকআপ ও প্রজেক্ট সংরক্ষণ", "Encrypted", HubCategory.LAND_OFFICE, EmeraldPrimary, Icons.Rounded.FolderShared, "database vault backup restore aes", "hub_mod_13", onOpenLandDatabase),
            WorkstationModuleItem(13, "সরকারি ভূমি পোর্টাল হাব", "DLRMS মৌজা ম্যাপ, ই-পর্চা ও সরকারি ভূমি পোর্টাল", "Portals", HubCategory.LAND_OFFICE, Color(0xFF2E7D32), Icons.Rounded.Language, "project management dlrms portal", "hub_mod_18", onOpenServices)
        )
    }

    val filtered = remember(search, selectedCategory) {
        modules.filter { mod ->
            val catOk = selectedCategory == HubCategory.ALL || mod.category == selectedCategory
            val qOk = search.isBlank() ||
                mod.titleBn.contains(search, true) ||
                mod.subtitle.contains(search, true) ||
                mod.keywords.contains(search, true) ||
                mod.number.toString() == search.trim()
            catOk && qOk
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(LocalNeuPalette.current.canvas),
        contentAlignment = Alignment.TopCenter
    ) {
        val cols = if (maxWidth >= 760.dp) 3 else 2

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1100.dp)
        ) {
            WorkstationTopBar(
                titleBn = "কাস্টম ডকুমেন্ট ও ডিমার্কেশন হাব",
                subtitleEn = "Custom Deed, Khatian, Moza Report, Old Paper & Demarcation",
                helpTitle = "কাস্টম ওয়ার্কফ্লো নির্দেশিকা",
                helpSteps = listOf(
                    "মৌজা নকশা বা স্যাটেলাইট ম্যাপ থেকে জমি মেপে ডিমার্কেশন PNG/PDF তৈরি করুন।",
                    "মেপে পাওয়া দাগ, বাহু ও ক্ষেত্রফল ১-ট্যাপে দলিল, খতিয়ান বা মোজা রিপোর্টে নিয়ে যান।",
                    "নিজস্ব পুরাতন বা ছেঁড়া কাগজের ছবি আপলোড করে আসল নথির মতো প্রিন্ট ও ডাউনলোড করুন।"
                ),
                onBack = onBack,
                backTestTag = "hub_back_button"
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("টুলস খুঁজুন (যেমন: দলিল, খতিয়ান, মৌজা, ডিমার্কেশন, রিপোর্ট)...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hub_search_input")
                    )
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(HubCategory.entries) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.labelBn, maxLines = 1) },
                                modifier = Modifier.testTag("hub_cat_${cat.name.lowercase()}")
                            )
                        }
                    }
                }

                item {
                    Surface(
                        color = EmeraldPrimary.copy(alpha = 0.09f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "নমুনা প্রকল্প ও মাস্টার CAD ডাটা লোড",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "পুবাইল মৌজার CAD নকশা, COGO পয়েন্ট, রেজিস্টার ও ঐতিহাসিক দলিল লোড করুন",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    repo.seedSampleBangladeshProject()
                                    masterRepo.seedPubailMasterSample()
                                    toast = "মাস্টার নমুনা প্রজেক্ট, CAD, COGO ও দলিল যুক্ত হয়েছে!"
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("hub_seed_sample_button")
                            ) {
                                Text("নমুনা লোড", maxLines = 1)
                            }
                        }
                    }
                }

                items(filtered.chunked(cols), key = { row -> row.joinToString("_") { it.testTag } }) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { mod ->
                            NeuFeatureCard(
                                title = "${mod.number}. ${mod.titleBn}",
                                subtitle = mod.subtitle,
                                icon = mod.icon,
                                accentColor = mod.accent,
                                badge = mod.badge,
                                testTag = mod.testTag,
                                modifier = Modifier.weight(1f),
                                onClick = mod.onOpen
                            )
                        }
                        repeat(cols - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }

        BottomSwipeToastBanner(
            message = toast,
            onDismiss = { toast = null },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
        )
    }
}
