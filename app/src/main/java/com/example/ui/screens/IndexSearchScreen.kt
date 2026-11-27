package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AyahEntity
import com.example.data.local.QuranCatalogData
import com.example.domain.ArabicNormalizer
import com.example.ui.components.RubElHizbEmblem
import com.example.ui.theme.LocalWirdiColors
import com.example.ui.theme.toFontFamily
import com.example.ui.viewmodel.WirdiUiState

@Composable
fun IndexSearchScreen(
    uiState: WirdiUiState,
    searchQuery: String,
    searchResults: List<AyahEntity>,
    onSearchQueryChange: (String) -> Unit,
    onJumpToPage: (Int) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalWirdiColors.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var directPageInput by remember { mutableStateOf("") }
    val tabs = listOf("السور (١١٤)", "الأجزاء والأحزاب", "انتقال لصفحة", "العلامات (${ArabicNormalizer.toArabicDigits(uiState.bookmarks.size)})")

    val normalizedFilter = remember(searchQuery) { ArabicNormalizer.normalize(searchQuery) }
    val filteredSurahs = remember(uiState.surahs, normalizedFilter) {
        val base = if (uiState.surahs.isNotEmpty()) {
            uiState.surahs
        } else {
            QuranCatalogData.surahs.map {
                com.example.data.local.SurahEntity(it.id, it.nameAr, it.revelationType, it.ayahCount, it.startPage)
            }
        }
        if (normalizedFilter.isBlank()) base else {
            base.filter { s ->
                ArabicNormalizer.normalize(s.nameAr).contains(normalizedFilter) ||
                    s.id.toString() == searchQuery.trim()
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            // Instant Local Arabic Search Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "الفهرس والبحث المحلي",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("ابحث في الآيات أو السور بدون تشكيل...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "بحث") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Filled.Clear, contentDescription = "مسح البحث")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("index_search_input")
                )
            }

            if (searchQuery.trim().length >= 2) {
                // Show Instant Local FTS Search Results + Matching Surahs
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("search_results_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filteredSurahs.isNotEmpty()) {
                        item {
                            Text(
                                text = "السور المطابقة (${ArabicNormalizer.toArabicDigits(filteredSurahs.size)})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(filteredSurahs.take(6), key = { "surah_match_${it.id}" }) { surah ->
                            SurahRowCard(
                                id = surah.id,
                                nameAr = surah.nameAr,
                                revelationType = surah.revelationType,
                                ayahCount = surah.ayahCount,
                                startPage = surah.startPage,
                                onClick = { onJumpToPage(surah.startPage) }
                            )
                        }
                    }

                    item {
                        Text(
                            text = "نتائج البحث في الآيات (${ArabicNormalizer.toArabicDigits(searchResults.size)})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (searchResults.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "لم يتم العثور على آيات مطابقة لـ «$searchQuery». جرّب كلمة أخرى أو جزءاً من الآية بدون تشكيل.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(searchResults, key = { "ayah_res_${it.id}" }) { ayah ->
                            val surah = QuranCatalogData.getSurahById(ayah.surahId)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onJumpToPage(ayah.pageNumber) }
                                    .testTag("search_result_${ayah.id}"),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "سورة ${surah.nameAr} • آية ${ArabicNormalizer.toArabicDigits(ayah.ayahNumber)}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "صفحة ${ArabicNormalizer.toArabicDigits(ayah.pageNumber)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extra.gold
                                        )
                                    }
                                    Text(
                                        text = ayah.textUthmani,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontFamily = uiState.preferences.quranFontStyle.toFontFamily(),
                                            fontSize = 19.sp,
                                            lineHeight = 32.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Standard Segmented Tabs (Surahs, Ajzaa/Ahzab, Direct Page, Bookmarks)
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    edgePadding = 16.dp,
                    containerColor = MaterialTheme.colorScheme.background
                ) {
                    tabs.forEachIndexed { idx, title ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(title, maxLines = 1) },
                            modifier = Modifier.testTag("index_tab_$idx")
                        )
                    }
                }

                when (selectedTab) {
                    0 -> {
                        // All 114 Surahs
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredSurahs, key = { it.id }) { surah ->
                                SurahRowCard(
                                    id = surah.id,
                                    nameAr = surah.nameAr,
                                    revelationType = surah.revelationType,
                                    ayahCount = surah.ayahCount,
                                    startPage = surah.startPage,
                                    onClick = { onJumpToPage(surah.startPage) }
                                )
                            }
                        }
                    }
                    1 -> {
                        // All 30 Ajzaa with their 2 Ahzab each
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(QuranCatalogData.ajzaa, key = { it.juzNumber }) { juz ->
                                val hizbs = QuranCatalogData.ahzab.filter { it.juzNumber == juz.juzNumber }
                                val startSurah = QuranCatalogData.getSurahById(juz.startSurahId)
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onJumpToPage(juz.startPage) }
                                        .testTag("juz_card_${juz.juzNumber}"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                RubElHizbEmblem(
                                                    size = 38.dp,
                                                    color = extra.gold,
                                                    centerText = ArabicNormalizer.toArabicDigits(juz.juzNumber),
                                                    textColor = MaterialTheme.colorScheme.primary
                                                )
                                                Column {
                                                    Text(juz.nameAr, style = MaterialTheme.typography.titleMedium)
                                                    Text(
                                                        text = "يبدأ من سورة ${startSurah.nameAr} • صفحة ${
                                                            ArabicNormalizer.toArabicDigits(juz.startPage)
                                                        }",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            hizbs.forEach { h ->
                                                Surface(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clickable { onJumpToPage(h.startPage) },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                                ) {
                                                    Text(
                                                        text = "الحزب ${ArabicNormalizer.toArabicDigits(h.hizbNumber)} • ص ${
                                                            ArabicNormalizer.toArabicDigits(h.startPage)
                                                        }",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        // Direct Page Jump (1..604) + Sajda Quick Links
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "الانتقال المباشر إلى صفحة (١ – ٦٠٤)",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = directPageInput,
                                                onValueChange = { raw -> directPageInput = raw.filter { it.isDigit() }.take(3) },
                                                label = { Text("رقم الصفحة") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("direct_page_input")
                                            )
                                            Button(
                                                onClick = {
                                                    val p = directPageInput.toIntOrNull()?.coerceIn(1, 604)
                                                    if (p != null) onJumpToPage(p)
                                                },
                                                enabled = (directPageInput.toIntOrNull() ?: 0) in 1..604,
                                                modifier = Modifier.testTag("direct_page_go_button")
                                            ) {
                                                Text("انتقال")
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                Text(
                                    text = "مواضع سجدات التلاوة (١٥ موضعاً)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            items(QuranCatalogData.sajdas, key = { "${it.surahId}_${it.ayahNumber}" }) { sajda ->
                                val surah = QuranCatalogData.getSurahById(sajda.surahId)
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onJumpToPage(sajda.pageNumber) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "۩ سورة ${surah.nameAr} — الآية ${ArabicNormalizer.toArabicDigits(sajda.ayahNumber)}",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "صفحة ${ArabicNormalizer.toArabicDigits(sajda.pageNumber)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = extra.gold
                                        )
                                    }
                                }
                            }
                        }
                    }
                    3 -> {
                        // Saved Bookmarks & Personal Reflection Notes
                        if (uiState.bookmarks.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Bookmark,
                                        contentDescription = null,
                                        tint = extra.gold,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Text(
                                        text = "لا توجد علامات مرجعية محفوظة بعد",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "اضغط على أي آية أو زر العلامة في شاشة المصحف لحفظ موضعك وإضافة خواطر تدبّر.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(uiState.bookmarks, key = { it.id }) { bm ->
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onJumpToPage(bm.pageNumber) }
                                            .testTag("bookmark_item_${bm.id}"),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(
                                                Icons.Filled.Bookmark,
                                                contentDescription = null,
                                                tint = extra.gold
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = bm.label,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "صفحة ${ArabicNormalizer.toArabicDigits(bm.pageNumber)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                if (bm.note.isNotBlank()) {
                                                    Spacer(Modifier.height(4.dp))
                                                    Text(
                                                        text = bm.note,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                                Icon(
                                                    Icons.Filled.DeleteOutline,
                                                    contentDescription = "حذف العلامة",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SurahRowCard(
    id: Int,
    nameAr: String,
    revelationType: String,
    ayahCount: Int,
    startPage: Int,
    onClick: () -> Unit
) {
    val extra = LocalWirdiColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("surah_row_$id"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RubElHizbEmblem(
                size = 38.dp,
                color = extra.gold,
                centerText = ArabicNormalizer.toArabicDigits(id),
                textColor = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "سورة $nameAr",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$revelationType • ${ArabicNormalizer.toArabicDigits(ayahCount)} آية",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            ) {
                Text(
                    text = "ص ${ArabicNormalizer.toArabicDigits(startPage)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}
