package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.neuClickable

@Composable
fun ToolsScreen(
    initialTabKey: String = "custom",
    onNavigateBack: () -> Unit,
    onOpenDeedStudio: () -> Unit = {},
    onOpenCustomKhatian: () -> Unit = {},
    onOpenReportStudio: () -> Unit = {},
    onOpenAutoSchedule: () -> Unit = {},
    onOpenCustomBuilder: () -> Unit = {},
    onOpenWorkstationHub: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LocalNeuPalette.current.canvas),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("tools_back_button")
                        .neuClickable(cornerRadius = 14.dp, elevation = 4.dp, onClick = onNavigateBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text(
                        text = "কাস্টম ডকুমেন্ট মেকার স্টুডিও",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "ম্যানুয়াল ইনপুট দিন — পুরাতন/ভিন্টেজ কাগজে অটো-জেনারেট ও PNG/PDF সেভ করুন",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    val cards = listOf(
                        Triple(
                            "কাস্টম দলিল মেকার (পুরাতন ১০০৳ স্ট্যাম্প ও কাগজ)",
                            "সাফ-কবলা, হেবা, বায়না, বণ্টননামা — নিজস্ব পুরাতন কাগজ আপলোড ও PNG/PDF",
                            onOpenDeedStudio
                        ),
                        Triple(
                            "কাস্টম খতিয়ান মেকার (CS/SA/RS/BS/BRS)",
                            "দাগ, মালিক, ১৬ আনা হিস্যা ম্যানুয়ালি লিখে প্রাচীন খতিয়ান কাগজে সেভ",
                            onOpenCustomKhatian
                        ),
                        Triple(
                            "কাস্টম ডিমার্কেশন ও মোজা রিপোর্ট স্টুডিও",
                            "মৌজা ইনসেট, ০\"–৭\" রুলার, কম্পাস, A4/A3/Legal এবং পুরাতন কাগজে PNG/PDF",
                            onOpenReportStudio
                        ),
                        Triple(
                            "স্বয়ংক্রিয় তফসিল ও চৌহদ্দি মেকার",
                            "উত্তর-দক্ষিণ-পূর্ব-পশ্চিম চৌহদ্দি ও দাগ দিয়ে পুরাতন কাগজে তফসিল",
                            onOpenAutoSchedule
                        ),
                        Triple(
                            "কাস্টম টেমপ্লেট ও ফর্ম বিল্ডার",
                            "যেকোনো নিজস্ব ফর্ম তৈরি করে অটো-জেনারেটেড নথি ও JSON সংরক্ষণ",
                            onOpenCustomBuilder
                        ),
                        Triple(
                            "সকল কাস্টম ও ডিমার্কেশন হাব খুলুন",
                            "মৌজা নকশা, স্যাটেলাইট ও সব কাস্টম মেকার এক পর্দায়",
                            onOpenWorkstationHub
                        )
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        cards.forEachIndexed { idx, (title, sub, action) ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_hub_card_$idx")
                                    .neuClickable(cornerRadius = 18.dp, elevation = 5.dp, onClick = action)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldPrimary
                                )
                                Text(
                                    sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
