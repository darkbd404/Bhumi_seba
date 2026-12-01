package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import com.example.model.DeedDraftDocument
import com.example.model.DeedTemplateType
import com.example.model.OcrExtractedField
import com.example.model.PaperEngineConfig
import com.example.model.PaperPreset
import com.example.model.SketchVertexFt
import com.example.model.SurveyReportConfig
import com.example.model.SurveyorProfile
import com.example.ui.components.VintagePaperRenderer
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class ExportedFileResult(
    val uri: Uri?,
    val displayPath: String
)

object DocumentAndReportEngine {

    const val LEGAL_DRAFT_DISCLAIMER_BN =
        VintagePaperRenderer.N04_NON_OFFICIAL_DISCLAIMER_BN
    const val LEGAL_DRAFT_DISCLAIMER_EN =
        "PERSONAL COPY: Not an official govt register/record; only registered deeds/official Porcha are legally valid."

    fun formatBangabdaDate(millis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val gYear = cal.get(Calendar.YEAR)
        val gMonth = cal.get(Calendar.MONTH) + 1 // 1..12
        val gDay = cal.get(Calendar.DAY_OF_MONTH)
        val doy = cal.get(Calendar.DAY_OF_YEAR)
        val isLeap = (gYear % 4 == 0 && gYear % 100 != 0) || (gYear % 400 == 0)
        // April 14 is 1st Boishakh in Bangladesh revised calendar
        val boishakhStartDoy = if (isLeap) 105 else 104
        val banglaYear = if (doy >= boishakhStartDoy) gYear - 593 else gYear - 594
        val monthLengths = intArrayOf(31, 31, 31, 31, 31, 31, 30, 30, 30, 30, if (isLeap) 30 else 29, 30)
        val monthNames = listOf(
            "বৈশাখ", "জ্যৈষ্ঠ", "আষাঢ়", "শ্রাবণ", "ভাদ্র", "আশ্বিন",
            "কার্তিক", "অগ্রহায়ণ", "পৌষ", "মাঘ", "ফাল্গুন", "চৈত্র"
        )
        var delta = doy - boishakhStartDoy
        if (delta < 0) {
            val prevYearDays = if (((gYear - 1) % 4 == 0 && (gYear - 1) % 100 != 0) || ((gYear - 1) % 400 == 0)) 366 else 365
            delta += prevYearDays
        }
        var mIdx = 0
        var rem = delta
        while (mIdx < 11 && rem >= monthLengths[mIdx]) {
            rem -= monthLengths[mIdx]
            mIdx++
        }
        val bDay = rem + 1
        return "${toBanglaDigits(bDay)} ${monthNames[mIdx]}, ${toBanglaDigits(banglaYear)} বঙ্গাব্দ (খ্রি: $gDay/$gMonth/$gYear)"
    }

    fun toBanglaDigits(number: Number): String {
        val en = number.toString()
        val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        return buildString(en.length) {
            for (ch in en) {
                if (ch in '0'..'9') append(bnDigits[ch - '0']) else append(ch)
            }
        }
    }

    fun takaToBanglaWords(amountStr: String): String {
        val cleaned = bengaliDigitsToEnglish(amountStr).replace(",", "").trim()
        val amount = cleaned.toDoubleOrNull()?.toLong() ?: return ""
        if (amount <= 0L) return ""
        val units = arrayOf(
            "", "এক", "দুই", "তিন", "চার", "পাঁচ", "ছয়", "সাত", "আট", "নয়",
            "দশ", "এগারো", "বারো", "তেরো", "চৌদ্দ", "পনেরো", "ষোলো", "সতেরো", "আঠারো", "উনিশ",
            "বিশ", "একুশ", "বাইশ", "তেইশ", "চব্বিশ", "পঁচিশ", "ছাব্বিশ", "সাতাশ", "আটাশ", "ঊনত্রিশ",
            "ত্রিশ", "একত্রিশ", "বত্রিশ", "তেত্রিশ", "চৌত্রিশ", "পঁয়ত্রিশ", "ছত্রিশ", "সাঁইত্রিশ", "আটত্রিশ", "ঊনচল্লিশ",
            "চল্লিশ", "একচল্লিশ", "বিয়াল্লিশ", "তেতাল্লিশ", "চুয়াল্লিশ", "পঁয়তাল্লিশ", "ছেচল্লিশ", "সাতচল্লিশ", "আটচল্লিশ", "ঊনপঞ্চাশ",
            "পঞ্চাশ", "একান্ন", "বাহান্ন", "তিপ্পান্ন", "চুয়ান্ন", "পঞ্চান্ন", "ছাপ্পান্ন", "সাতান্ন", "আটান্ন", "ঊনষাট",
            "ষাট", "একষট্টি", "বাষট্টি", "তেষট্টি", "চৌষট্টি", "পঁয়ষট্টি", "ছেষট্টি", "সাতষট্টি", "আটষট্টি", "ঊনসত্তর",
            "সত্তর", "একাত্তর", "বাহাত্তর", "তিয়াত্তর", "চুয়াত্তর", "পঁচাত্তর", "ছিয়াত্তর", "সাতাত্তর", "আটাত্তর", "ঊনআশি",
            "আশি", "একাশি", "বিরাশি", "তিরাশি", "চুরাশি", "পঁচাশি", "ছিয়াশি", "সাতাশি", "আটাশি", "ঊননব্বই",
            "নব্বই", "একানব্বই", "বিরানব্বই", "তিরানব্বই", "চুরানব্বই", "পঁচানব্বই", "ছিয়ানব্বই", "সাতানব্বই", "আটানব্বই", "নিরানব্বই"
        )
        fun twoDigit(n: Long): String = if (n in 1..99) units[n.toInt()] else ""
        val sb = StringBuilder()
        var rem = amount
        val crore = rem / 10_000_000L
        if (crore > 0) {
            sb.append(if (crore < 100) twoDigit(crore) else takaToBanglaWords(crore.toString()).removeSuffix(" টাকা মাত্র"))
            sb.append(" কোটি ")
            rem %= 10_000_000L
        }
        val lakh = rem / 100_000L
        if (lakh > 0) {
            sb.append(twoDigit(lakh)).append(" লক্ষ ")
            rem %= 100_000L
        }
        val thousand = rem / 1_000L
        if (thousand > 0) {
            sb.append(twoDigit(thousand)).append(" হাজার ")
            rem %= 1_000L
        }
        val hundred = rem / 100L
        if (hundred > 0) {
            sb.append(twoDigit(hundred)).append(" শত ")
            rem %= 100L
        }
        if (rem > 0) {
            sb.append(twoDigit(rem)).append(" ")
        }
        return sb.toString().trim().replace(Regex("\\s+"), " ") + " টাকা মাত্র"
    }

    fun buildDeedText(doc: DeedDraftDocument, profile: SurveyorProfile = SurveyorProfile()): String {
        val bn = doc.languageBn
        val title = doc.title.ifBlank { if (bn) doc.templateType.titleBn else doc.templateType.titleEn }
        val date = doc.deedDate.ifBlank { SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date()) }
        val bDate = doc.bangabdaDate.ifBlank { formatBangabdaDate() }
        val takaWords = takaToBanglaWords(doc.transactionValueBdt)
        val disclaimer = if (bn) LEGAL_DRAFT_DISCLAIMER_BN else LEGAL_DRAFT_DISCLAIMER_EN

        return if (bn) {
            val valueLine = buildString {
                append(doc.transactionValueBdt.ifBlank { "প্রযোজ্য নয় / বর্ণিত" })
                append(" টাকা")
                if (takaWords.isNotBlank()) append(" (কথায়: $takaWords)")
            }
            val customExtraBlock = buildString {
                if (doc.customFieldsText.isNotBlank()) append("অতিরিক্ত কাস্টম তথ্য:\n${doc.customFieldsText}\n")
                if (doc.customNotes.isNotBlank()) append("অতিরিক্ত নোট:\n${doc.customNotes}\n")
            }
            """
============================================================
$title
============================================================
[$disclaimer]

তারিখ: $date  |  বাংলা তারিখ: $bDate

১. প্রথম পক্ষ (দাতা / বিক্রেতা / মালিক):
   নাম: ${doc.firstPartyName.ifBlank { "......................." }}
   পিতা/স্বামী: ${doc.firstPartyFather.ifBlank { "......................." }}
   এনআইডি (NID): ${doc.firstPartyNid.ifBlank { "......................." }}
   ঠিকানা: ${doc.firstPartyAddress.ifBlank { "......................." }}

২. দ্বিতীয় পক্ষ (গ্রহীতা / ক্রেতা / অংশীদার):
   নাম: ${doc.secondPartyName.ifBlank { "......................." }}
   পিতা/স্বামী: ${doc.secondPartyFather.ifBlank { "......................." }}
   এনআইডি (NID): ${doc.secondPartyNid.ifBlank { "......................." }}
   ঠিকানা: ${doc.secondPartyAddress.ifBlank { "......................." }}

৩. জমির তফসিল বিবরণী:
   জেলা: ${doc.district.ifBlank { "..........." }} | উপজেলা/থানা: ${doc.upazila.ifBlank { "..........." }}
   মৌজা: ${doc.mouza.ifBlank { "..........." }} | জে.এল. নং: ${doc.jlNumber.ifBlank { "..........." }}
   জরিপের ধরন: ${doc.khatianType} | খতিয়ান নং: ${doc.khatianNumber.ifBlank { "..........." }}
   দাগ নং: ${doc.dagNumber.ifBlank { "..........." }} | জমির শ্রেণি: ${doc.landClass}
   জমির পরিমাণ: ${doc.areaDecimal.ifBlank { "..........." }} শতাংশ
   পণ / মূল্য: $valueLine

৪. চৌহদ্দি (চারিদিকের সীমানা):
   উত্তরে: ${doc.boundaryNorth.ifBlank { "......................." }}
   দক্ষিণে: ${doc.boundarySouth.ifBlank { "......................." }}
   পূর্বে: ${doc.boundaryEast.ifBlank { "......................." }}
   পশ্চিমে: ${doc.boundaryWest.ifBlank { "......................." }}

৫. শর্তাবলি ও বক্তব্য:
${doc.termsAndConditions.ifBlank { defaultTermsForTemplate(doc.templateType, true) }}

$customExtraBlock
৬. সাক্ষীগণের স্বাক্ষর:
   ১ম সাক্ষী: ${doc.witness1.ifBlank { "_____________________" }}
   ২য় সাক্ষী: ${doc.witness2.ifBlank { "_____________________" }}

৭. স্বাক্ষর ও টিপসই:
   প্রথম পক্ষের স্বাক্ষর ও টিপসই: ____________________
   দ্বিতীয় পক্ষের স্বাক্ষর ও টিপসই: ____________________

প্রস্তুতকারক / সার্ভেয়ার সহায়তা: ${profile.name} (${profile.phone})
[$disclaimer]
            """.trimIndent()
        } else {
            """
============================================================
$title
============================================================
[$disclaimer]

Date: $date

1. First Party (Transferor / Executant):
   Name: ${doc.firstPartyName.ifBlank { "......................." }}
   Father/Spouse: ${doc.firstPartyFather.ifBlank { "......................." }}
   NID No: ${doc.firstPartyNid.ifBlank { "......................." }}
   Address: ${doc.firstPartyAddress.ifBlank { "......................." }}

2. Second Party (Transferee / Recipient):
   Name: ${doc.secondPartyName.ifBlank { "......................." }}
   Father/Spouse: ${doc.secondPartyFather.ifBlank { "......................." }}
   NID No: ${doc.secondPartyNid.ifBlank { "......................." }}
   Address: ${doc.secondPartyAddress.ifBlank { "......................." }}

3. Property Schedule:
   District: ${doc.district.ifBlank { "..........." }} | Upazila: ${doc.upazila.ifBlank { "..........." }}
   Mouza: ${doc.mouza.ifBlank { "..........." }} | JL No: ${doc.jlNumber.ifBlank { "..........." }}
   Record Type: ${doc.khatianType} | Khatian No: ${doc.khatianNumber.ifBlank { "..........." }}
   Dag No: ${doc.dagNumber.ifBlank { "..........." }} | Class: ${doc.landClass}
   Area: ${doc.areaDecimal.ifBlank { "..........." }} Decimal
   Consideration Value: ${doc.transactionValueBdt.ifBlank { "N/A" }} BDT

4. Four-Side Boundaries (Chouhoddi):
   North: ${doc.boundaryNorth.ifBlank { "......................." }}
   South: ${doc.boundarySouth.ifBlank { "......................." }}
   East:  ${doc.boundaryEast.ifBlank { "......................." }}
   West:  ${doc.boundaryWest.ifBlank { "......................." }}

5. Terms & Covenants:
${doc.termsAndConditions.ifBlank { defaultTermsForTemplate(doc.templateType, false) }}

6. Witnesses:
   Witness 1: ${doc.witness1.ifBlank { "_____________________" }}
   Witness 2: ${doc.witness2.ifBlank { "_____________________" }}

7. Signatures & Thumbprints:
   First Party Signature / LTI:  ____________________
   Second Party Signature / LTI: ____________________

Prepared via Digital Survey Workstation • ${profile.name} (${profile.phone})
[$disclaimer]
            """.trimIndent()
        }
    }

    fun defaultTermsForTemplate(type: DeedTemplateType, bn: Boolean): String {
        return when (type) {
            DeedTemplateType.SAFKABALA_SALE -> if (bn) {
                "প্রথম পক্ষ অদ্য নিম্ন তফসিল বর্ণিত ভূমি ন্যায্য মূল্যে দ্বিতীয় পক্ষের নিকট নিষ্কণ্টকভাবে বিক্রয় ও দখল হস্তান্তর করিলেন।"
            } else {
                "The First Party hereby conveys absolute title, ownership, and peaceful possession of the scheduled land to the Second Party for full consideration."
            }
            DeedTemplateType.BONTANNAMA_PARTITION -> if (bn) {
                "সহ-শরিকগণ আপস সম্মতিতে নির্ধারিত হিস্যা ও চৌহদ্দি অনুযায়ী নিম্ন বর্ণিত ভূমি পৃথকভাবে বণ্টন ও দখল গ্রহণ করিলেন।"
            } else {
                "Co-sharers mutually partition and take exclusive possession of their respective demarcated portions as specified in the schedule."
            }
            DeedTemplateType.HEBA_GIFT -> if (bn) {
                "প্রথম পক্ষ স্বেচ্ছায়, সুস্থ মস্তিষ্কে ও স্নেহের বশবর্তী হইয়া কোনো বিনিময় ছাড়াই দ্বিতীয় পক্ষকে নিম্ন বর্ণিত ভূমি দান/হেবা করিলেন।"
            } else {
                "Out of natural love and affection without monetary consideration, the Donor voluntarily gifts and delivers possession of the scheduled property."
            }
            DeedTemplateType.BAYNA_AGREEMENT -> if (bn) {
                "নির্ধারিত সময়ের মধ্যে অবশিষ্ট মূল্য পরিশোধ সাপেক্ষে সাফ-কবলা দলিল রেজিস্ট্রি করিয়া দিবার শর্তে এই বায়না চুক্তি সম্পাদিত হইল।"
            } else {
                "Subject to payment of the balance consideration within the stipulated period, the Vendor agrees to execute a registered Sale Deed."
            }
            else -> if (bn) {
                "উভয় পক্ষ সজ্ঞানে ও সাক্ষীগণের উপস্থিতিতে নিম্নবর্ণিত শর্তসমূহ মানিয়া চলিতে অঙ্গীকারবদ্ধ হইলেন।"
            } else {
                "Both parties agree in sound mind and in presence of witnesses to abide by the covenants stated herein."
            }
        }
    }

    /** Builds genuine OpenXML .docx binary archive in pure Kotlin */
    fun buildDocxBytes(title: String, plainBody: String): ByteArray {
        fun escXml(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

        val paragraphsXml = plainBody.lines().joinToString("\n") { line ->
            val bold = line.startsWith("===") || line.startsWith("১.") || line.startsWith("২.") ||
                line.startsWith("৩.") || line.startsWith("৪.") || line.startsWith("৫.") ||
                line.startsWith("৬.") || line.startsWith("৭.") || line.startsWith("1.") ||
                line.startsWith("2.") || line.startsWith("3.") || line.startsWith("4.")
            val rPr = if (bold) "<w:rPr><w:b/><w:sz w:val=\"24\"/></w:rPr>" else "<w:rPr><w:sz w:val=\"22\"/></w:rPr>"
            "<w:p><w:r>$rPr<w:t xml:space=\"preserve\">${escXml(line)}</w:t></w:r></w:p>"
        }

        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
            </Types>
        """.trimIndent()

        val rels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
            </Relationships>
        """.trimIndent()

        val documentXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:r><w:rPr><w:b/><w:sz w:val="30"/></w:rPr><w:t>${escXml(title)}</w:t></w:r></w:p>
                $paragraphsXml
                <w:sectPr><w:pgSz w:w="11906" w:h="16838"/></w:sectPr>
              </w:body>
            </w:document>
        """.trimIndent()

        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(contentTypes.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(rels.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(documentXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return out.toByteArray()
    }

    fun saveBinaryDocument(
        context: Context?,
        fileNameWithExt: String,
        mimeType: String,
        bytes: ByteArray,
        desktopFallbackDir: File? = null
    ): ExportedFileResult {
        val res = ExportStreamWriter.saveBinaryFileToDownloadsWithResult(
            context = context,
            bytes = bytes,
            fileName = fileNameWithExt,
            mimeType = mimeType,
            subFolder = "BhumiSebaDigital",
            desktopFallbackDir = desktopFallbackDir
        )
        return ExportedFileResult(res.uri, res.displayPath)
    }

    fun renderDeedDraftBitmap(
        doc: DeedDraftDocument,
        profile: SurveyorProfile = SurveyorProfile(),
        overridePaperConfig: PaperEngineConfig? = null,
        context: Context? = null,
        pageSize: String = "A4"
    ): Bitmap {
        val text = buildDeedText(doc, profile)
        val effConfig = overridePaperConfig ?: doc.paperConfig ?: VintagePaperRenderer.defaultConfig
        return renderVintageLegalBitmap(
            title = doc.title.ifBlank { if (doc.languageBn) doc.templateType.titleBn else doc.templateType.titleEn },
            stampValueLabel = if (doc.languageBn) effConfig.preset.badgeBn else "BDT 100 Non-Judicial Draft",
            serialTag = "নং- ${doc.id.take(8).uppercase()}",
            bodyText = text,
            disclaimer = if (doc.languageBn) LEGAL_DRAFT_DISCLAIMER_BN else LEGAL_DRAFT_DISCLAIMER_EN,
            paperConfig = effConfig,
            context = context,
            pageSize = pageSize
        )
    }

    /** Renders any Deed, Historical Reproduction, Agreement, Contract, or Land Schedule on Authentic Vintage Torn/Aged Paper */
    fun renderVintageLegalBitmap(
        title: String,
        stampValueLabel: String = "১০০ টাকা (প্রাচীন ছেঁড়া কাগজ শৈলী)",
        serialTag: String = "BD-DEED-DRAFT",
        bodyText: String,
        disclaimer: String = LEGAL_DRAFT_DISCLAIMER_BN,
        paperConfig: PaperEngineConfig = VintagePaperRenderer.defaultConfig,
        context: Context? = null,
        pageSize: String = "A4"
    ): Bitmap {
        val w = 1654
        val minH = if (pageSize.equals("Legal", ignoreCase = true)) 2722 else 2339
        val offsetX = (paperConfig.textOffsetX * 3f).coerceIn(-40f, 180f)
        val offsetY = (paperConfig.textOffsetY * 3f).coerceIn(-60f, 260f)
        val startX = (68f + offsetX).coerceIn(48f, 260f)
        val maxTextWidth = (w - startX - 68f).toInt().coerceAtLeast(600)

        val headingColor = VintagePaperRenderer.inkColorFor(paperConfig, heading = true)
        val bodyColor = VintagePaperRenderer.inkColorFor(paperConfig, heading = false)
        val normalTf = VintagePaperRenderer.resolveBanglaTypeface(context, paperConfig.fontStyleId, bold = false)
        val boldTf = VintagePaperRenderer.resolveBanglaTypeface(context, paperConfig.fontStyleId, bold = true)
        val baseInkPaint = VintagePaperRenderer.createInkPaint(
            context = context,
            config = paperConfig,
            heading = false,
            textSize = 24f,
            bold = false
        )

        val paragraphs = bodyText.lines()
        val layouts = paragraphs.map { para ->
            val isHeading = para.startsWith("===") || para.matches(Regex("^[১২৩৪৫৬৭৮৯1-9]\\.\\s.*"))
            val tp = TextPaint(baseInkPaint).apply {
                typeface = if (isHeading) boldTf else normalTf
                isFakeBoldText = isHeading
                color = if (isHeading) headingColor else bodyColor
            }
            val safeText = para.ifEmpty { " " }
            StaticLayout.Builder.obtain(safeText, 0, safeText.length, tp, maxTextWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(6f, 1.0f)
                .setIncludePad(false)
                .build()
        }

        val totalBodyHeight = layouts.sumOf { it.height + 6 }
        val estHeaderReserve = if (paperConfig.customPaperUri.isNullOrBlank()) 440 else 160
        val h = maxOf(minH, estHeaderReserve + totalBodyHeight + 130)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val baseStartY = VintagePaperRenderer.drawAgedStampPaperBackground(
            canvas = canvas,
            w = w,
            h = h,
            headerLabelBn = title.take(66),
            stampValueLabel = stampValueLabel,
            serialTag = serialTag,
            showStampCrest = true,
            config = paperConfig,
            context = context,
            showLegalDisclaimer = true
        ) + 26f

        var y = (baseStartY + offsetY).coerceIn(96f, h - 200f)

        val noticePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = VintagePaperRenderer.INK_RED_SEAL
            textSize = 21f
            typeface = boldTf
            isFakeBoldText = true
        }
        val noticeLayout = StaticLayout.Builder.obtain(disclaimer, 0, disclaimer.length, noticePaint, maxTextWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(startX, y)
        noticeLayout.draw(canvas)
        canvas.restore()
        y += noticeLayout.height + 22f

        layouts.forEach { layout ->
            if (y + layout.height < h - 68f) {
                canvas.save()
                canvas.translate(startX, y)
                layout.draw(canvas)
                canvas.restore()
            }
            y += layout.height + 6f
        }
        return bmp
    }

    /** Renders A4 / A3 / Legal Survey Report with 0-7" Ruler Border, Cropped Map Inset, North Arrow, Scale, Coordinates, QR Verification Block, and Signatures */
    fun renderSurveyReportBitmap(
        config: SurveyReportConfig,
        profile: SurveyorProfile = SurveyorProfile(),
        overridePaperConfig: PaperEngineConfig = VintagePaperRenderer.defaultConfig,
        cropInsetBitmap: Bitmap? = null,
        context: Context? = null,
        fallbackSketchVerticesFt: List<SketchVertexFt> = emptyList(),
        fallbackDagLabel: String = "",
        fallbackAreaDecimal: Double = 0.0
    ): Bitmap {
        val (shortSide, longSide) = when {
            config.pageSize.equals("A3", ignoreCase = true) -> 1754 to 2480
            config.pageSize.equals("Legal", ignoreCase = true) -> 1240 to 2040
            else -> 1240 to 1754
        }
        val isLand = config.orientation.equals("Landscape", ignoreCase = true)
        val w = if (isLand) longSide else shortSide
        val h = if (isLand) shortSide else longSide

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paperCfg = overridePaperConfig
        if (paperCfg.enabled && paperCfg.preset != PaperPreset.CLEAN_WHITE) {
            VintagePaperRenderer.drawAgedStampPaperBackground(
                canvas = canvas,
                w = w,
                h = h,
                showStampCrest = false,
                config = paperCfg,
                context = context,
                showLegalDisclaimer = false
            )
        } else {
            canvas.drawColor(Color.WHITE)
        }

        val borderPaint = Paint().apply {
            color = Color.parseColor("#0F6B54")
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        canvas.drawRect(28f, 28f, w - 28f, h - 28f, borderPaint)
        VintagePaperRenderer.drawRulerBorder(canvas, w, h, inset = 28f)

        // Header banner
        val headerBg = Paint().apply { color = Color.parseColor("#0F6B54") }
        canvas.drawRect(28f, 28f, w - 28f, 152f, headerBg)

        val headerTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            typeface = VintagePaperRenderer.resolveBanglaTypeface(context, paperCfg.fontStyleId, bold = true)
            isFakeBoldText = true
        }
        val headerSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D8F3DC")
            textSize = 21f
            typeface = VintagePaperRenderer.resolveBanglaTypeface(context, paperCfg.fontStyleId, bold = false)
        }
        canvas.drawText(config.title.ifBlank { config.reportType.titleBn }, 56f, 84f, headerTitle)
        canvas.drawText(
            "${config.reportType.titleBn} • ${config.pageSize} ${config.orientation} • স্কেল: ${config.scaleLabel}",
            56f,
            124f,
            headerSub
        )

        // North arrow on top right
        if (config.includeNorthArrow) {
            val nx = w - 110f
            val ny = 92f
            val nPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                strokeWidth = 4f
                textSize = 22f
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }
            val arrowPath = Path().apply {
                moveTo(nx, ny - 36f)
                lineTo(nx - 14f, ny + 12f)
                lineTo(nx, ny + 2f)
                lineTo(nx + 14f, ny + 12f)
                close()
            }
            canvas.drawPath(arrowPath, nPaint)
            canvas.drawText("N", nx, ny + 34f, nPaint)
        }

        val offX = (paperCfg.textOffsetX * 2f).coerceIn(-30f, 140f)
        val offY = (paperCfg.textOffsetY * 2f).coerceIn(-30f, 180f)
        var curY = (204f + offY).coerceIn(176f, h * 0.45f)
        val contentLeft = (56f + offX).coerceIn(44f, 180f)

        // Cropped Plot / Map Inset Thumbnail Box (falls back to vector field sketch when vertices exist)
        var generatedSketchBmp: Bitmap? = null
        val effectiveInsetBmp = when {
            cropInsetBitmap != null && !cropInsetBitmap.isRecycled -> cropInsetBitmap
            fallbackSketchVerticesFt.size >= 3 -> {
                generatedSketchBmp = DemarcationReportEngine.buildMiniFieldSketchBitmap(
                    verticesFt = fallbackSketchVerticesFt,
                    dagLabel = fallbackDagLabel,
                    areaDecimal = fallbackAreaDecimal,
                    sizePx = 520
                )
                generatedSketchBmp
            }
            else -> null
        }

        val insetRightReserve = if (effectiveInsetBmp != null && !effectiveInsetBmp.isRecycled) 300f else 0f
        if (effectiveInsetBmp != null && !effectiveInsetBmp.isRecycled) {
            val boxW = 264f
            val boxH = 264f
            val boxLeft = w - boxW - 56f
            val boxTop = curY - 12f
            val insetRect = android.graphics.RectF(boxLeft, boxTop, boxLeft + boxW, boxTop + boxH)
            val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawRoundRect(insetRect, 12f, 12f, cardBg)
            canvas.drawRoundRect(insetRect, 12f, 12f, borderPaint)
            val pad = 10f
            val innerRect = android.graphics.RectF(
                insetRect.left + pad,
                insetRect.top + pad,
                insetRect.right - pad,
                insetRect.bottom - 34f
            )
            canvas.drawBitmap(effectiveInsetBmp, null, innerRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            val capP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F6B54")
                textSize = 15f
                typeface = VintagePaperRenderer.resolveBanglaTypeface(context, paperCfg.fontStyleId, bold = true)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("জমির ডিমার্কেশন স্কেচ", insetRect.centerX(), insetRect.bottom - 10f, capP)
        }
        generatedSketchBmp?.recycle()

        val sectionTitle = VintagePaperRenderer.createInkPaint(
            context = context,
            config = paperCfg,
            heading = true,
            textSize = 25f,
            bold = true
        )
        val bodyPaint = VintagePaperRenderer.createInkPaint(
            context = context,
            config = paperCfg,
            heading = false,
            textSize = 21f,
            bold = false
        )
        val hasCustomPaper = !paperCfg.customPaperUri.isNullOrBlank()
        val rowBg = Paint().apply {
            color = when {
                hasCustomPaper -> Color.argb(95, 255, 252, 244)
                paperCfg.enabled && paperCfg.preset != PaperPreset.CLEAN_WHITE -> Color.argb(46, 23, 78, 61)
                else -> Color.parseColor("#F1F8F5")
            }
        }

        fun drawKeyValueBox(heading: String, rows: List<Pair<String, String>>, reserveRight: Float = 0f) {
            val rowRight = (w - 56f - reserveRight).coerceAtLeast(contentLeft + 360f)
            canvas.drawText(heading, contentLeft, curY, sectionTitle)
            curY += 16f
            val valX = contentLeft + (rowRight - contentLeft) * 0.34f
            val valMaxW = (rowRight - valX - 14f).toInt().coerceAtLeast(200)
            val valTp = TextPaint(bodyPaint)

            rows.forEachIndexed { idx, (k, v) ->
                val safeV = v.ifBlank { "-" }
                val layout = StaticLayout.Builder.obtain(safeV, 0, safeV.length, valTp, valMaxW)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(4f, 1.0f)
                    .setIncludePad(false)
                    .build()
                val rowH = maxOf(42f, layout.height + 16f)
                if (idx % 2 == 0) {
                    canvas.drawRect(contentLeft, curY, rowRight, curY + rowH, rowBg)
                }
                canvas.drawText(k, contentLeft + 14f, curY + 28f, bodyPaint)
                canvas.save()
                canvas.translate(valX, curY + 8f)
                layout.draw(canvas)
                canvas.restore()
                curY += rowH + 2f
            }
            curY += 20f
        }

        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(config.createdAtMillis))
        drawKeyValueBox(
            "১. মৌজা ও জরিপ পরিচয়",
            listOf(
                "মালিক / প্রজেক্ট:" to config.ownerName.ifBlank { "অনির্ধারিত" },
                "জেলা / উপজেলা:" to "${config.district.ifBlank { "-" }} / ${config.upazila.ifBlank { "-" }}",
                "মৌজা / জে.এল.:" to "${config.mouza.ifBlank { "-" }} (JL: ${config.jlNumber.ifBlank { "-" }})",
                "খতিয়ান ও দাগ:" to config.khatianDagSummary.ifBlank { "-" },
                "তারিখ ও স্কেল:" to "$dateStr • ${config.scaleLabel}"
            ),
            reserveRight = insetRightReserve
        )

        drawKeyValueBox(
            "২. পরিমাপ ও ক্ষেত্রফলের সারসংক্ষেপ",
            listOf(
                "জমির পরিমাণ:" to config.areaSummaryText.ifBlank { "-" },
                "বাহুগুলোর দৈর্ঘ্য:" to config.sideLengthsText.ifBlank { "-" },
                "স্থানাঙ্ক (Coordinates):" to config.coordinatesText.ifBlank { "স্থানীয় জরিপ" }
            )
        )

        if (config.remarks.isNotBlank()) {
            canvas.drawText("৩. সার্ভেয়ার মন্তব্য ও নোট", contentLeft, curY, sectionTitle)
            curY += 18f
            val remarkW = (w - contentLeft - 64f).toInt().coerceAtLeast(320)
            val remarkTp = TextPaint(bodyPaint)
            config.remarks.lines().take(12).forEach { ln ->
                if (curY < h - 220f) {
                    val safeLn = ln.ifEmpty { " " }
                    val rLayout = StaticLayout.Builder.obtain(safeLn, 0, safeLn.length, remarkTp, remarkW)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setLineSpacing(4f, 1.0f)
                        .setIncludePad(false)
                        .build()
                    canvas.save()
                    canvas.translate(contentLeft + 8f, curY)
                    rLayout.draw(canvas)
                    canvas.restore()
                    curY += rLayout.height + 6f
                }
            }
            curY += 16f
        }

        // Deterministic verification QR matrix block
        if (config.includeQrCode) {
            val qrSize = 144
            val qrLeft = w - qrSize - 64f
            val qrTop = (h - 270f).coerceAtLeast(curY + 12f)
            val hash = sha256Hex("${config.id}|${config.mouza}|${config.areaSummaryText}")
            val cell = qrSize / 12f
            val qrPaint = Paint().apply { color = Color.BLACK }
            for (r in 0 until 12) {
                for (c in 0 until 12) {
                    val isFinder = (r < 3 && c < 3) || (r < 3 && c >= 9) || (r >= 9 && c < 3)
                    val bitIdx = (r * 12 + c) % hash.length
                    val dark = isFinder || (hash[bitIdx].code % 2 == 0)
                    if (dark) {
                        canvas.drawRect(
                            qrLeft + c * cell,
                            qrTop + r * cell,
                            qrLeft + (c + 1) * cell,
                            qrTop + (r + 1) * cell,
                            qrPaint
                        )
                    }
                }
            }
            val qrCap = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; textSize = 16f }
            canvas.drawText("ID: ${hash.take(10).uppercase()}", qrLeft, qrTop + qrSize + 20f, qrCap)
        }

        if (config.includeSignatureBlock) {
            val sigY = h - 120f
            val lineP = Paint().apply { color = Color.BLACK; strokeWidth = 2f }
            canvas.drawLine(contentLeft, sigY, contentLeft + 320f, sigY, lineP)
            canvas.drawText("সার্ভেয়ার: ${profile.name} (${profile.phone})", contentLeft, sigY + 28f, bodyPaint)

            canvas.drawLine(contentLeft + 390f, sigY, contentLeft + 690f, sigY, lineP)
            canvas.drawText("মালিক / পক্ষের স্বাক্ষর", contentLeft + 390f, sigY + 28f, bodyPaint)
        }

        val footP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.RED
            textSize = 18f
            typeface = VintagePaperRenderer.resolveBanglaTypeface(context, paperCfg.fontStyleId, bold = true)
        }
        canvas.drawText(
            "অস্বীকৃতি: এটি ব্যক্তিগত ফিল্ড/ডিজিটাল সার্ভে প্রতিবেদন; সরকারি সার্টিফায়েড পর্চা বা নকশা হিসেবে প্রযোজ্য নয়। | Page 1 of 1",
            56f,
            h - 46f,
            footP
        )
        return bmp
    }

    // -------------------- Offline Bangla & English OCR Field Extractor --------------------

    fun bengaliDigitsToEnglish(input: String): String {
        val bn = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        val out = StringBuilder(input.length)
        for (ch in input) {
            val idx = bn.indexOf(ch)
            out.append(if (idx >= 0) ('0' + idx) else ch)
        }
        return out.toString()
    }

    fun extractKhatianFieldsFromText(rawText: String): List<OcrExtractedField> {
        val normalized = bengaliDigitsToEnglish(rawText)
        val out = mutableListOf<OcrExtractedField>()

        fun extract(regex: Regex, key: String, label: String, conf: Float) {
            val m = regex.find(normalized)
            val value = m?.groupValues?.getOrNull(1)?.trim().orEmpty()
            if (value.isNotBlank()) {
                out.add(OcrExtractedField(key, label, value, conf))
            }
        }

        extract(Regex("""(?:খতিয়ান|Khatian)\s*(?:নং|No\.?|নাম্বার)?\s*[:\-]?\s*([0-9০-৯/, -]+)""", RegexOption.IGNORE_CASE), "khatian", "খতিয়ান নং", 0.91f)
        extract(Regex("""(?:দাগ|Dag)\s*(?:নং|No\.?|নাম্বার)?\s*[:\-]?\s*([0-9০-৯/, -]+)""", RegexOption.IGNORE_CASE), "dag", "দাগ নং", 0.89f)
        extract(Regex("""(?:মৌজা|Mouza)\s*[:\-]?\s*([^\n,;|]+)""", RegexOption.IGNORE_CASE), "mouza", "মৌজা", 0.86f)
        extract(Regex("""(?:জে\.?এল\.?|JL)\s*(?:নং|No\.?)?\s*[:\-]?\s*([0-9০-৯]+)""", RegexOption.IGNORE_CASE), "jl", "জে.এল. নং", 0.88f)
        extract(Regex("""(?:মালিক|দখলদার|Owner|প্রজা)\s*(?:নাম|Name)?\s*[:\-]?\s*([^\n;|]+)""", RegexOption.IGNORE_CASE), "owner", "মালিকের নাম", 0.82f)
        extract(Regex("""(?:জমি|পরিমাণ|Area|শতাংশ|একর)\s*[:\-]?\s*([0-9]+(?:\.[0-9]+)?\s*(?:শতাংশ|একর|decimal|acre|শতক)?)""", RegexOption.IGNORE_CASE), "area", "জমির পরিমাণ", 0.84f)

        return out
    }

    fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    // -------------------- AES-256-GCM Encrypted Vault Backup --------------------

    fun encryptVaultJson(plainJson: String, passphrase: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val key = deriveAesKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val cipherBytes = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
        return "BHUMI_VAULT_V1|" +
            Base64.encodeToString(salt, Base64.NO_WRAP) + "|" +
            Base64.encodeToString(iv, Base64.NO_WRAP) + "|" +
            Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
    }

    fun decryptVaultJson(encryptedPayload: String, passphrase: String): String? {
        return runCatching {
            val parts = encryptedPayload.trim().split("|")
            if (parts.size != 4 || parts[0] != "BHUMI_VAULT_V1") return null
            val salt = Base64.decode(parts[1], Base64.NO_WRAP)
            val iv = Base64.decode(parts[2], Base64.NO_WRAP)
            val cipherBytes = Base64.decode(parts[3], Base64.NO_WRAP)
            val key = deriveAesKey(passphrase, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 24000, 256)
        val tmp = factory.generateSecret(spec)
        return SecretKeySpec(tmp.encoded, "AES")
    }
}
