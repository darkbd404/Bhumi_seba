package com.example.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.model.AboutRoute
import com.example.model.AutomatedScheduleRoute
import com.example.model.CustomBuilderRoute
import com.example.model.CustomKhatianRoute
import com.example.model.DeedStudioRoute
import com.example.model.DocumentArchiverRoute
import com.example.model.HistoricalDeedRoute
import com.example.model.LandDatabaseRoute
import com.example.model.MouzaPdfRoute
import com.example.model.PolygonDividerRoute
import com.example.model.RealMapRoute
import com.example.model.ReportStudioRoute
import com.example.model.ScannerOcrRoute
import com.example.model.ServicesRoute
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.TealSecondary

enum class HomeModuleCategory(val labelBn: String) {
    ALL("সকল টুলস"),
    MOUZA_MAP("মৌজা ও স্যাটেলাইট"),
    DEED("দলিল (পুরাতন কাগজ)"),
    KHATIAN("কাস্টম খতিয়ান ও পর্চা"),
    CUSTOM_REPORTS("কাস্টম মেকার ও রিপোর্ট"),
    SERVICES_VAULT("সেবা ও ভল্ট")
}

data class HomeModuleSpec(
    val id: String,
    val number: Int,
    val titleBn: String,
    val subtitleBn: String,
    val badge: String,
    val category: HomeModuleCategory,
    val accent: Color,
    val icon: ImageVector,
    val keywords: String,
    val testTag: String,
    val route: Any
)

object HomeModuleCatalog {
    val allModules: List<HomeModuleSpec> = listOf(
        HomeModuleSpec(
            "mod_mouza_pdf", 1, "মৌজা নকশা, স্কেল ও ডিমার্কেশন",
            "PDF/ছবি/ক্যামেরা, স্কেল ক্যালিব্রেশন, দাগ-বাহু-কর্ণ মাপ ও আলাদা ডিমার্কেশন PNG/PDF",
            "Demarcation", HomeModuleCategory.MOUZA_MAP, EmeraldPrimary, Icons.Rounded.PictureAsPdf,
            "mouza pdf camera map scale dag demarcation arm diagonal png", "card_mouza_pdf", MouzaPdfRoute()
        ),
        HomeModuleSpec(
            "mod_real_map", 2, "রিয়েল স্যাটেলাইট ম্যাপ ও ডিমার্কেশন",
            "স্যাটেলাইট ম্যাপ, মৌজা ওভারলে, বাহু মাপ, ডিমার্কেশন PNG/PDF ও KMZ/GeoJSON",
            "Satellite", HomeModuleCategory.MOUZA_MAP, TealSecondary, Icons.Rounded.Public,
            "satellite map overlay google esri kmz kml geojson demarcation", "card_real_map", RealMapRoute()
        ),
        HomeModuleSpec(
            "mod_polygon_divider", 3, "পলিগন জমি বিভাজন (Auto Split)",
            "নকশা থেকে সমান/শতাংশ/রাস্তা রেখে প্লট ভাগ ও চিত্র সেভ",
            "Auto Split", HomeModuleCategory.MOUZA_MAP, Color(0xFFD81B60), Icons.Rounded.ContentCut,
            "divider split road percentage polygon", "card_polygon_divider", PolygonDividerRoute
        ),
        HomeModuleSpec(
            "mod_deed_studio", 4, "কাস্টম দলিল মেকার (পুরাতন কাগজ)",
            "ম্যানুয়াল ইনপুট/অটো-জেনারেট — পুরাতন দলিল ও ১০০৳ স্ট্যাম্প কাগজে PNG/PDF",
            "Old Deed", HomeModuleCategory.DEED, Color(0xFF8E24AA), Icons.Rounded.Gavel,
            "deed safkabala heba bayna old paper vintage custom pdf png", "card_deed_studio", DeedStudioRoute
        ),
        HomeModuleSpec(
            "mod_custom_khatian", 5, "কাস্টম খতিয়ান মেকার (ভিন্টেজ)",
            "CS/SA/RS/BS/BRS ম্যানুয়াল খতিয়ান ও ১৬ আনা হিস্যা পুরাতন কাগজে PNG/PDF",
            "Khatian", HomeModuleCategory.KHATIAN, Color(0xFF00796B), Icons.Rounded.Description,
            "custom khatian cs sa rs bs brs hissa vintage old paper", "card_custom_khatian", CustomKhatianRoute()
        ),
        HomeModuleSpec(
            "mod_report_studio", 6, "কাস্টম ডিমার্কেশন ও মোজা রিপোর্ট",
            "মৌজা ইনসেট, ০\"–৭\" রুলার, কম্পাস, পুরাতন কাগজ আপলোড ও A4/A3/Legal PNG/PDF",
            "Report", HomeModuleCategory.CUSTOM_REPORTS, Color(0xFF1565C0), Icons.Rounded.Summarize,
            "report demarcation moza legal a4 a3 qr compass ruler old paper", "card_report_studio", ReportStudioRoute
        ),
        HomeModuleSpec(
            "mod_hist_deed", 7, "পুরাতন দলিল পুনর্গঠন ও স্ক্যান",
            "ছেঁড়া/পুরাতন দলিল পরিষ্কার, বাংলা OCR ও পুরাতন কাগজে খসড়া",
            "Archive", HomeModuleCategory.DEED, Color(0xFF6D4C41), Icons.Rounded.HistoryEdu,
            "historical deed cleanup ocr bangla vintage paper", "card_hist_deed", HistoricalDeedRoute
        ),
        HomeModuleSpec(
            "mod_doc_archiver", 8, "ঐতিহাসিক দলিল সংরক্ষণাগার",
            "১২+ পুরাতন আমলের দলিল ও পর্চা টেমপ্লেট স্ক্রলযোগ্য ভিন্টেজ কাগজে",
            "Archiver", HomeModuleCategory.DEED, Color(0xFF5D4037), Icons.Rounded.Inventory2,
            "document archiver parchment vintage templates deed", "card_doc_archiver", DocumentArchiverRoute
        ),
        HomeModuleSpec(
            "mod_auto_schedule", 9, "স্বয়ংক্রিয় তফসিল ও চৌহদ্দি মেকার",
            "সাবেক-হাল দাগ, চৌহদ্দি ও বাহু ইনপুট থেকে পুরাতন কাগজে তফসিল তৈরি",
            "Tafsil", HomeModuleCategory.CUSTOM_REPORTS, Color(0xFF8D6E63), Icons.Rounded.Description,
            "automated schedule tafsil boundary vintage", "card_auto_schedule", AutomatedScheduleRoute
        ),
        HomeModuleSpec(
            "mod_custom_builder", 10, "কাস্টম ডকুমেন্ট ও টেমপ্লেট বিল্ডার",
            "নিজস্ব ফিল্ড ইনপুট দিয়ে অটো-জেনারেটেড কাস্টম নথি, পর্চা ও JSON রপ্তানি",
            "Custom Make", HomeModuleCategory.CUSTOM_REPORTS, Color(0xFF5E35B1), Icons.Rounded.Build,
            "custom template form builder auto generate json png pdf", "card_custom_builder", CustomBuilderRoute
        ),
        HomeModuleSpec(
            "mod_scanner_ocr", 11, "খতিয়ান ও দলিল স্ক্যানার (OCR)",
            "বাংলা/ইংরেজি খতিয়ান ও দলিলের ছবি থেকে তথ্য এক্সট্র্যাক্ট",
            "OCR", HomeModuleCategory.KHATIAN, Color(0xFFE65100), Icons.Rounded.DocumentScanner,
            "scanner ocr bangla extract khatian deed", "card_scanner_ocr", ScannerOcrRoute
        ),
        HomeModuleSpec(
            "mod_services", 12, "সরকারি ভূমি পোর্টাল হাব",
            "DLRMS মৌজা ম্যাপ, ই-পর্চা, নামজারি ও সরকারি ভূমি পোর্টাল",
            "Portals", HomeModuleCategory.SERVICES_VAULT, Color(0xFF1A73E8), Icons.Rounded.Language,
            "services portals dlrms eporcha mutation khajna", "card_services", ServicesRoute
        ),
        HomeModuleSpec(
            "mod_land_db", 13, "ব্যক্তিগত নথি ও ম্যাপ ভল্ট",
            "মালিক/মৌজা ফোল্ডার, AES-256 ব্যাকআপ ও প্রজেক্ট সংরক্ষণ",
            "Vault", HomeModuleCategory.SERVICES_VAULT, EmeraldPrimary, Icons.Rounded.FolderShared,
            "database vault backup restore aes", "card_land_db", LandDatabaseRoute
        ),
        HomeModuleSpec(
            "mod_about", 14, "পরিচিতি, প্রোফাইল ও PC লিংক",
            "সার্ভেয়ার নাম/সিল, সাপোর্ট ও সংরক্ষণাগার",
            "Profile", HomeModuleCategory.SERVICES_VAULT, Color(0xFF00897B), Icons.Rounded.Person,
            "about profile contact surveyor seal", "card_about", AboutRoute
        )
    )
}
