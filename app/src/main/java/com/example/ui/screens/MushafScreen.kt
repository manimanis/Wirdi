package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.RepeatModeOption
import com.example.audio.SleepTimerOption
import com.example.audio.TilawaUiState
import com.example.data.local.AyahEntity
import com.example.data.local.DailyWirdEntity
import com.example.data.local.QuranBundledAyahs
import com.example.data.local.QuranCatalogData
import com.example.data.preferences.AyahDisplayMode
import com.example.data.preferences.MushafNightPalette
import com.example.data.preferences.QuranFontStyle
import com.example.data.preferences.WirdiThemeMode
import com.example.domain.ArabicNormalizer
import com.example.ui.components.ManuscriptDivider
import com.example.ui.components.RubElHizbEmblem
import com.example.ui.components.SurahHeaderCartouche
import com.example.ui.theme.LocalWirdiColors
import com.example.ui.theme.toFontFamily
import com.example.ui.viewmodel.WirdiUiState
import com.example.ui.viewmodel.WirdiViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MushafScreen(
    uiState: WirdiUiState,
    tilawaState: TilawaUiState,
    viewModel: WirdiViewModel,
    onPickLocalAudioFolder: () -> Unit,
    onPickSingleAudioFile: (Int) -> Unit,
    onImportMushafTextPack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extra = LocalWirdiColors.current
    val scope = rememberCoroutineScope()
    val prefs = uiState.preferences
    val currentWird = uiState.dashboard.currentWird

    var showDisplaySheet by remember { mutableStateOf(false) }
    var showTilawaBar by remember { mutableStateOf(tilawaState.isPlaying) }
    var showAudioExpanded by remember { mutableStateOf(false) }
    var selectedAyahForSheet by remember { mutableStateOf<AyahEntity?>(null) }
    var showBookmarkDialogForPage by remember { mutableStateOf<Pair<Int, Int?>?>(null) }

    LaunchedEffect(tilawaState.isPlaying, tilawaState.statusMessage) {
        if (tilawaState.isPlaying || tilawaState.statusMessage != null) {
            showTilawaBar = true
        }
    }

    val pagerState = rememberPagerState(
        initialPage = (uiState.currentMushafPage - 1).coerceIn(0, QuranCatalogData.TOTAL_PAGES - 1),
        pageCount = { QuranCatalogData.TOTAL_PAGES }
    )
    val verticalListState = rememberLazyListState(
        initialFirstVisibleItemIndex = (uiState.currentMushafPage - 1).coerceIn(0, QuranCatalogData.TOTAL_PAGES - 1)
    )

    // Keep Pager / LazyColumn synced when page is changed externally (e.g. from Index, Search, Bookmark, or Tilawa)
    LaunchedEffect(uiState.currentMushafPage, prefs.isVerticalScrollMode) {
        val targetIndex = (uiState.currentMushafPage - 1).coerceIn(0, QuranCatalogData.TOTAL_PAGES - 1)
        if (!prefs.isVerticalScrollMode && pagerState.currentPage != targetIndex) {
            if (kotlin.math.abs(pagerState.currentPage - targetIndex) == 1 && tilawaState.isPlaying) {
                pagerState.animateScrollToPage(targetIndex)
            } else {
                pagerState.scrollToPage(targetIndex)
            }
        } else if (prefs.isVerticalScrollMode && verticalListState.firstVisibleItemIndex != targetIndex) {
            verticalListState.scrollToItem(targetIndex)
        }
    }

    // Observe user page swipes in horizontal mode
    LaunchedEffect(pagerState, prefs.isVerticalScrollMode) {
        if (!prefs.isVerticalScrollMode) {
            snapshotFlow { pagerState.currentPage }
                .distinctUntilChanged()
                .collect { idx ->
                    val newPage = idx + 1
                    if (newPage != uiState.currentMushafPage) {
                        viewModel.setCurrentMushafPage(newPage)
                    }
                }
        }
    }

    // Observe user scroll in vertical mode
    LaunchedEffect(verticalListState, prefs.isVerticalScrollMode) {
        if (prefs.isVerticalScrollMode) {
            snapshotFlow { verticalListState.firstVisibleItemIndex }
                .distinctUntilChanged()
                .collect { idx ->
                    val newPage = idx + 1
                    if (newPage != uiState.currentMushafPage) {
                        viewModel.setCurrentMushafPage(newPage)
                    }
                }
        }
    }

    val activeMeta = QuranCatalogData.getPageMetadata(uiState.currentMushafPage)
    val activeQuranFont = remember(prefs.quranFontStyle) { prefs.quranFontStyle.toFontFamily() }
    val isNightReadingActive = prefs.mushafNightMode || prefs.themeMode == WirdiThemeMode.OLED_DARK
    val animatedPaperBg by animateColorAsState(
        targetValue = extra.mushafPaper,
        animationSpec = tween(durationMillis = 260),
        label = "mushaf_paper_bg_anim"
    )
    val animatedNightDimming by animateFloatAsState(
        targetValue = if (isNightReadingActive) prefs.mushafNightDimming else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "mushaf_night_dimming_anim"
    )

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(animatedPaperBg)
        ) {
        // Discreet Top Mushaf Ribbon (Surah, Page, Juz', Wird progress, Quick controls)
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 2.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Row 1: Surah & Page Info + Prominent Light / Dark Mode Segmented Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = "سورة ${activeMeta.primarySurah.nameAr} • صفحة ${
                                ArabicNormalizer.toArabicDigits(activeMeta.pageNumber)
                            }",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val wirdSubtitle = buildWirdProgressSubtitle(uiState.currentMushafPage, currentWird)
                        Text(
                            text = "الجزء ${ArabicNormalizer.toArabicDigits(activeMeta.juzNumber)} • الحزب ${
                                ArabicNormalizer.toArabicDigits(activeMeta.hizbNumber)
                            }${if (wirdSubtitle != null) " • $wirdSubtitle" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Prominent Light / Dark Mode Segmented Pill Toggle for Low-Light Eye Comfort
                    MushafLightDarkPillToggle(
                        isDarkActive = isNightReadingActive,
                        onSelectDark = { dark -> viewModel.setMushafNightMode(dark) },
                        modifier = Modifier.testTag("mushaf_night_mode_toggle")
                    )
                }

                // Row 2: Slim Quick Reading Tools Strip (Display Mode, Bookmark, Tilawa, Font & Display Settings)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MushafQuickToolChip(
                        icon = if (prefs.ayahDisplayMode == AyahDisplayMode.PARAGRAPH) {
                            Icons.Filled.FormatListBulleted
                        } else {
                            Icons.Filled.FormatAlignJustify
                        },
                        label = if (prefs.ayahDisplayMode == AyahDisplayMode.PARAGRAPH) "آية بسطر" else "فقرة",
                        isActive = prefs.ayahDisplayMode == AyahDisplayMode.VERSE_PER_LINE,
                        onClick = {
                            val nextMode = if (prefs.ayahDisplayMode == AyahDisplayMode.PARAGRAPH) {
                                AyahDisplayMode.VERSE_PER_LINE
                            } else {
                                AyahDisplayMode.PARAGRAPH
                            }
                            viewModel.setAyahDisplayMode(nextMode)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mushaf_ayah_display_mode_toggle")
                    )
                    MushafQuickToolChip(
                        icon = Icons.Filled.BookmarkAdd,
                        label = "علامة",
                        isActive = false,
                        iconTint = extra.gold,
                        onClick = { showBookmarkDialogForPage = uiState.currentMushafPage to null },
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("mushaf_add_bookmark_button")
                    )
                    MushafQuickToolChip(
                        icon = Icons.Filled.Headphones,
                        label = if (tilawaState.isPlaying) "تلاوة ●" else "تلاوة",
                        isActive = showTilawaBar || tilawaState.isPlaying,
                        onClick = { showTilawaBar = !showTilawaBar },
                        modifier = Modifier
                            .weight(0.95f)
                            .testTag("mushaf_tilawa_bar_toggle")
                    )
                    MushafQuickToolChip(
                        icon = Icons.Filled.FormatSize,
                        label = "الخط",
                        isActive = false,
                        onClick = { showDisplaySheet = true },
                        modifier = Modifier
                            .weight(0.85f)
                            .testTag("mushaf_display_settings_button")
                    )
                }

                if (currentWird != null) {
                    MushafWirdProgressBar(
                        currentPage = uiState.currentMushafPage,
                        wird = currentWird,
                        onJumpToWird = { viewModel.setCurrentMushafPage(currentWird.startPage) },
                        onMarkCompleted = { viewModel.toggleWirdCompletion(currentWird, true) }
                    )
                }
                HorizontalDivider(color = extra.parchmentBorder.copy(alpha = 0.45f))
            }
        }

        // Main Mushaf Page Canvas (Horizontal RTL Pager OR Continuous Vertical Scroll)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            val highlightActiveVerse = tilawaState.isPlaying || tilawaState.hasActivePlayback
            if (!prefs.isVerticalScrollMode) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .testTag("mushaf_horizontal_pager")
                ) { pageIdx ->
                    val pageNum = pageIdx + 1
                    MushafSinglePage(
                        pageNumber = pageNum,
                        viewModel = viewModel,
                        currentWird = currentWird,
                        fontSizeSp = prefs.mushafFontSizeSp,
                        quranFontFamily = activeQuranFont,
                        ayahDisplayMode = prefs.ayahDisplayMode,
                        activeTilawaSurahId = if (highlightActiveVerse) tilawaState.currentSurahId else null,
                        activeTilawaAyahNum = if (highlightActiveVerse) tilawaState.currentAyahNumber else null,
                        isVerticallyScrollable = true,
                        onAyahClick = { selectedAyahForSheet = it },
                        onCompleteWird = { wird -> viewModel.toggleWirdCompletion(wird, true) }
                    )
                }
            } else {
                LazyColumn(
                    state = verticalListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .testTag("mushaf_vertical_list"),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(QuranCatalogData.TOTAL_PAGES, key = { it + 1 }) { pageIdx ->
                        val pageNum = pageIdx + 1
                        MushafSinglePage(
                            pageNumber = pageNum,
                            viewModel = viewModel,
                            currentWird = currentWird,
                            fontSizeSp = prefs.mushafFontSizeSp,
                            quranFontFamily = activeQuranFont,
                            ayahDisplayMode = prefs.ayahDisplayMode,
                            activeTilawaSurahId = if (highlightActiveVerse) tilawaState.currentSurahId else null,
                            activeTilawaAyahNum = if (highlightActiveVerse) tilawaState.currentAyahNumber else null,
                            isVerticallyScrollable = false,
                            onAyahClick = { selectedAyahForSheet = it },
                            onCompleteWird = { wird -> viewModel.toggleWirdCompletion(wird, true) }
                        )
                    }
                }
            }
        }

        // Retractable & Hideable Bottom Tilawa Audio Bar (hidden by default to maximize Quran reading area)
        AnimatedVisibility(
            visible = showTilawaBar,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            TilawaBottomBar(
                tilawaState = tilawaState,
                currentPageSurahId = activeMeta.primarySurah.id,
                isExpanded = showAudioExpanded,
                onToggleExpand = { showAudioExpanded = !showAudioExpanded },
                onHideBar = {
                    showAudioExpanded = false
                    showTilawaBar = false
                },
                onPlayPause = {
                    if (!tilawaState.hasLocalAudioPack) {
                        showAudioExpanded = true
                    } else {
                        viewModel.togglePlayPauseForCurrentPage()
                    }
                },
                onPrevAyah = { viewModel.tilawaController.previousAyahOrSurah() },
                onNextAyah = { viewModel.tilawaController.nextAyahOrSurah() },
                onSeekBy = { viewModel.tilawaController.seekBy(it) },
                onSeekTo = { viewModel.tilawaController.seekTo(it) },
                onPlayTodaysWird = { viewModel.playTodaysWirdAudio() },
                onPlayFatihaQuick = { viewModel.playFatihaQuickStart() },
                onDismissStatus = { viewModel.dismissTilawaStatus() },
                onToggleCompatibilityEngine = { viewModel.toggleCompatibilityAudioEngine() },
                onSpeedSelected = { viewModel.setAudioSpeed(it) },
                onRepeatSelected = { viewModel.setAudioRepeat(it) },
                onSleepTimerSelected = { viewModel.setAudioSleepTimer(it) },
                onPickLocalAudioFolder = onPickLocalAudioFolder,
                onPickSingleAudioFile = { onPickSingleAudioFile(activeMeta.primarySurah.id) },
                onResetToDefaultReciter = { viewModel.resetToDefaultReciter() }
            )
        }
        }

        // Optical Warm Dimming Veil for Eye-Strain Protection in Pitch Darkness (passes all touches through)
        if (animatedNightDimming > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A0602).copy(alpha = animatedNightDimming))
                    .testTag("mushaf_night_dimming_overlay")
            )
        }
    }

    // Ayah Tap Action Sheet (Bookmark, Note, Listen from Ayah, Copy)
    selectedAyahForSheet?.let { ayah ->
        val surah = QuranCatalogData.getSurahById(ayah.surahId)
        ModalBottomSheet(onDismissRequest = { selectedAyahForSheet = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "سورة ${surah.nameAr} — الآية ${ArabicNormalizer.toArabicDigits(ayah.ayahNumber)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = ayah.textUthmani,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = activeQuranFont,
                        fontSize = 20.sp,
                        lineHeight = 36.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            selectedAyahForSheet = null
                            showBookmarkDialogForPage = ayah.pageNumber to ayah.id
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Bookmark, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("علامة وملاحظة")
                    }
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(
                                ClipData.newPlainText(
                                    "آية قرآنية",
                                    "${ayah.textUthmani} [${surah.nameAr}: ${ayah.ayahNumber}]"
                                )
                            )
                            viewModel.showMessage("تم نسخ الآية الكريمة")
                            selectedAyahForSheet = null
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.ContentCopy, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("نسخ الآية")
                    }
                }
                Button(
                    onClick = {
                        viewModel.playFromSurahAyah(ayah.surahId, ayah.ayahNumber)
                        selectedAyahForSheet = null
                        showTilawaBar = true
                        if (!tilawaState.hasLocalAudioPack) showAudioExpanded = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Headphones, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("الاستماع من هذه الآية")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Bookmark + Personal Note Bottom Sheet
    showBookmarkDialogForPage?.let { (pageNum, ayahId) ->
        val meta = QuranCatalogData.getPageMetadata(pageNum)
        var label by remember(pageNum) {
            mutableStateOf("سورة ${meta.primarySurah.nameAr} — صفحة ${ArabicNormalizer.toArabicDigits(pageNum)}")
        }
        var note by remember(pageNum) { mutableStateOf("") }

        ModalBottomSheet(onDismissRequest = { showBookmarkDialogForPage = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "حفظ علامة مرجعية",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("عنوان العلامة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("ملاحظة أو خاطرة تدبّر (اختياري)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showBookmarkDialogForPage = null },
                        modifier = Modifier.weight(1f)
                    ) { Text("إلغاء") }
                    Button(
                        onClick = {
                            viewModel.addBookmark(pageNum, ayahId, label, note)
                            showBookmarkDialogForPage = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_bookmark_confirm_button")
                    ) { Text("حفظ") }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Display Settings Sheet (Night Reading Mode, Fonts, Themes, Font Size, Keep Screen On, Vertical/Horizontal Mode)
    if (showDisplaySheet) {
        ModalBottomSheet(onDismissRequest = { showDisplaySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "إعدادات القراءة والمظهر",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                // Dedicated Light / Dark Mode Switcher Card for Mushaf Eye-Strain Protection
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isNightReadingActive) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    },
                    border = BorderStroke(
                        width = if (isNightReadingActive) 1.2.dp else 1.dp,
                        color = if (isNightReadingActive) extra.gold.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "وضع إضاءة المصحف (فاتح / داكن)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "بدّل بسهولة بين الوضع الفاتح النهاري والوضع الداكن المريح للعين في الإضاءة المنخفضة",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Light Mode Option
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { viewModel.setMushafNightMode(false) }
                                    .testTag("sheet_mushaf_light_mode_button"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (!isNightReadingActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                                },
                                border = BorderStroke(
                                    width = if (!isNightReadingActive) 1.5.dp else 1.dp,
                                    color = if (!isNightReadingActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LightMode,
                                        contentDescription = "الوضع الفاتح",
                                        tint = if (!isNightReadingActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "الوضع الفاتح",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (!isNightReadingActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            // Dark Mode Option
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { viewModel.setMushafNightMode(true) }
                                    .testTag("sheet_mushaf_dark_mode_button"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isNightReadingActive) {
                                    extra.goldContainer
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                                },
                                border = BorderStroke(
                                    width = if (isNightReadingActive) 1.5.dp else 1.dp,
                                    color = if (isNightReadingActive) extra.gold else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DarkMode,
                                        contentDescription = "الوضع الداكن",
                                        tint = if (isNightReadingActive) extra.gold else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "الوضع الداكن",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (isNightReadingActive) extra.gold else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = !isNightReadingActive) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    WirdiThemeMode.PAPER_DAY to "ورقي ناصع",
                                    WirdiThemeMode.WARM_SEPIA to "ورقي دافئ"
                                ).forEach { (lightTheme, label) ->
                                    FilterChip(
                                        selected = prefs.themeMode == lightTheme,
                                        onClick = { viewModel.setThemeMode(lightTheme) },
                                        label = { Text(label) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = isNightReadingActive) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                                Text(
                                    text = "درجة السواد المريحة للعين",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MushafNightPalette.entries.forEach { palette ->
                                        val selected = prefs.mushafNightPalette == palette
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { viewModel.setMushafNightPalette(palette) }
                                                .testTag("sheet_night_palette_${palette.key}"),
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.surface
                                            } else {
                                                MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
                                            },
                                            border = BorderStroke(
                                                width = if (selected) 1.5.dp else 1.dp,
                                                color = if (selected) extra.gold else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (palette == MushafNightPalette.SOFT_CHARCOAL) {
                                                                Color(0xFF1A201D)
                                                            } else {
                                                                Color(0xFF000000)
                                                            }
                                                        )
                                                        .border(1.dp, extra.gold, CircleShape)
                                                )
                                                Column {
                                                    Text(
                                                        text = palette.labelAr,
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                        ),
                                                        color = if (selected) extra.gold else MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = palette.descAr,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.BrightnessLow,
                                                contentDescription = null,
                                                tint = extra.gold,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "تعتيم ليلي إضافي لحماية العين",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                        Text(
                                            text = "${ArabicNormalizer.toArabicDigits((prefs.mushafNightDimming * 100f).roundToInt())}٪",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = extra.gold
                                        )
                                    }
                                    Slider(
                                        value = prefs.mushafNightDimming,
                                        onValueChange = { viewModel.setMushafNightDimming(it) },
                                        valueRange = 0f..0.45f,
                                        modifier = Modifier.testTag("sheet_mushaf_night_dimming_slider")
                                    )
                                }
                            }
                        }
                    }
                }

                Text("تنسيق عرض الآيات", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AyahDisplayMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.ayahDisplayMode == mode,
                            onClick = { viewModel.setAyahDisplayMode(mode) },
                            label = { Text(mode.shortLabelAr) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sheet_display_mode_${mode.key}")
                        )
                    }
                }
                Text("خط المصحف", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(QuranFontStyle.entries, key = { it.key }) { style ->
                        val selected = prefs.quranFontStyle == style
                        Surface(
                            modifier = Modifier
                                .width(156.dp)
                                .clickable { viewModel.setQuranFontStyle(style) }
                                .testTag("sheet_font_${style.key}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            },
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = style.toFontFamily(),
                                        fontSize = 17.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = style.labelAr,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                Text("السمة العامة للتطبيق", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WirdiThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(mode.labelAr) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("حجم الخط القرآني", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = ArabicNormalizer.toArabicDigits(prefs.mushafFontSizeSp.toInt()),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = prefs.mushafFontSizeSp,
                        onValueChange = { viewModel.setMushafFontSize(it) },
                        valueRange = 18f..36f,
                        steps = 8
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("إبقاء الشاشة مضاءة أثناء القراءة", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = prefs.keepScreenOn,
                        onCheckedChange = { viewModel.setKeepScreenOn(it) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("التمرير العمودي المتواصل", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = prefs.isVerticalScrollMode,
                        onCheckedChange = { viewModel.setVerticalScrollMode(it) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("إخفاء شريط التنقل السفلي", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = prefs.isBottomBarHidden,
                        onCheckedChange = { viewModel.setBottomBarHidden(it) },
                        modifier = Modifier.testTag("sheet_hide_bottom_bar_switch")
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun MushafWirdProgressBar(
    currentPage: Int,
    wird: DailyWirdEntity,
    onJumpToWird: () -> Unit,
    onMarkCompleted: () -> Unit
) {
    val extra = LocalWirdiColors.current
    val totalPages = (wird.endPage - wird.startPage + 1).coerceAtLeast(1)
    val inRange = currentPage in wird.startPage..wird.endPage
    val pastEnd = currentPage > wird.endPage
    val pagesDone = when {
        wird.isCompleted -> totalPages
        inRange -> (currentPage - wird.startPage + 1)
        pastEnd -> totalPages
        else -> 0
    }
    val remaining = (totalPages - pagesDone).coerceAtLeast(0)
    val targetProgress = (pagesDone.toFloat() / totalPages.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 280),
        label = "wird_progress_anim"
    )
    val pct = (targetProgress * 100f).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 8.dp)
            .testTag("mushaf_wird_progress_indicator"),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = when {
                    wird.isCompleted -> "✓ أتممت ورد اليوم (${ArabicNormalizer.toArabicDigits(totalPages)} صفحة)"
                    inRange -> "ورد اليوم: صفحة ${ArabicNormalizer.toArabicDigits(pagesDone)} من ${
                        ArabicNormalizer.toArabicDigits(totalPages)
                    }${if (remaining > 0) " • متبقي ${ArabicNormalizer.toArabicDigits(remaining)}" else " • وصلت لنهاية الورد"}"
                    pastEnd -> "تجاوزت ورد اليوم (ص ${ArabicNormalizer.toArabicDigits(wird.startPage)}–${
                        ArabicNormalizer.toArabicDigits(wird.endPage)
                    })"
                    else -> "خارج نطاق ورد اليوم (ص ${ArabicNormalizer.toArabicDigits(wird.startPage)}–${
                        ArabicNormalizer.toArabicDigits(wird.endPage)
                    })"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Spacer(Modifier.width(8.dp))

            when {
                !inRange && !pastEnd && !wird.isCompleted -> {
                    Surface(
                        modifier = Modifier
                            .clickable(onClick = onJumpToWird)
                            .testTag("mushaf_return_to_wird_chip"),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "عودة للورد",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                !wird.isCompleted && (currentPage >= wird.endPage) -> {
                    Surface(
                        modifier = Modifier
                            .clickable(onClick = onMarkCompleted)
                            .testTag("mushaf_topbar_complete_wird_chip"),
                        shape = RoundedCornerShape(10.dp),
                        color = extra.goldContainer
                    ) {
                        Text(
                            text = "إتمام الورد ✓",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = extra.gold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                else -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (wird.isCompleted) extra.goldContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                    ) {
                        Text(
                            text = "${ArabicNormalizer.toArabicDigits(pct)}٪",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (wird.isCompleted) extra.gold else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = if (targetProgress >= 1f) extra.gold else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MushafSinglePage(
    pageNumber: Int,
    viewModel: WirdiViewModel,
    currentWird: DailyWirdEntity?,
    fontSizeSp: Float,
    quranFontFamily: FontFamily,
    ayahDisplayMode: AyahDisplayMode,
    activeTilawaSurahId: Int?,
    activeTilawaAyahNum: Int?,
    isVerticallyScrollable: Boolean,
    onAyahClick: (AyahEntity) -> Unit,
    onCompleteWird: (DailyWirdEntity) -> Unit
) {
    val extra = LocalWirdiColors.current
    val meta = remember(pageNumber) { QuranCatalogData.getPageMetadata(pageNumber) }
    val ayahsFlow = remember(pageNumber) { viewModel.observePageAyahs(pageNumber) }
    val initialAyahs = remember(pageNumber) { viewModel.getImmediateAyahsForPage(pageNumber) }
    val ayahs by ayahsFlow.collectAsStateWithLifecycle(initialValue = initialAyahs)
    val isEndOfWirdPage = currentWird != null && currentWird.endPage == pageNumber

    val containerMod = if (isVerticallyScrollable) {
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
    }

    val animatedCardPaper by animateColorAsState(
        targetValue = extra.mushafPaper,
        animationSpec = tween(durationMillis = 260),
        label = "single_page_paper_anim"
    )
    val animatedCardBorder by animateColorAsState(
        targetValue = extra.parchmentBorder.copy(alpha = 0.75f),
        animationSpec = tween(durationMillis = 260),
        label = "single_page_border_anim"
    )

    Column(
        modifier = containerMod,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Manuscript Framed Page Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = animatedCardPaper,
            border = BorderStroke(1.2.dp, animatedCardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Top Page Metadata Row inside Manuscript Frame
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "الجزء ${ArabicNormalizer.toArabicDigits(meta.juzNumber)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = extra.gold
                    )
                    if (meta.hasSajda) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = extra.goldContainer
                        ) {
                            Text(
                                text = "۩ موضع سجدة",
                                style = MaterialTheme.typography.labelSmall,
                                color = extra.gold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "سورة ${meta.primarySurah.nameAr}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                ManuscriptDivider()

                if (ayahs.isNotEmpty()) {
                    // Group ayahs by Surah so multi-surah pages (e.g. page 604) render each Surah header cleanly
                    val grouped = remember(ayahs) { ayahs.groupBy { it.surahId } }
                    grouped.forEach { (surahId, surahAyahs) ->
                        val surah = QuranCatalogData.getSurahById(surahId)
                        val startsHere = surahAyahs.any { it.ayahNumber == 1 }
                        if (startsHere) {
                            SurahHeaderCartouche(
                                surahName = surah.nameAr,
                                revelationType = surah.revelationType,
                                ayahCount = surah.ayahCount,
                                quranFontFamily = quranFontFamily
                            )
                            // Show Bismillah before Surah (except Al-Fatiha where it is Ayah 1, and At-Tawbah 9)
                            if (surahId != 1 && surahId != 9) {
                                Text(
                                    text = QuranBundledAyahs.BISMILLAH_UTHMANI,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = quranFontFamily,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = (fontSizeSp + 1f).sp,
                                        lineHeight = (fontSizeSp * 1.85f).sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        when (ayahDisplayMode) {
                            AyahDisplayMode.PARAGRAPH -> {
                                // Continuous Madinah Mushaf paragraph with clickable verses, compact colored ayah numbers & live recitation sync
                                val inkColor = MaterialTheme.colorScheme.onSurface
                                val ayahNumberColor = extra.ayahNumberColor
                                val ayahNumberSizeSp = (fontSizeSp * 0.66f).coerceAtLeast(12f)
                                val highlightColor = extra.ayahHighlight
                                val bringIntoViewRequester = remember { BringIntoViewRequester() }
                                var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

                                val (paragraphText, ayahCharOffsets) = remember(
                                    surahAyahs,
                                    activeTilawaSurahId,
                                    activeTilawaAyahNum,
                                    inkColor,
                                    ayahNumberColor,
                                    ayahNumberSizeSp,
                                    highlightColor,
                                    quranFontFamily
                                ) {
                                    val offsets = HashMap<Int, Int>(surahAyahs.size)
                                    val annotated = buildAnnotatedString {
                                        surahAyahs.forEach { ayah ->
                                            offsets[ayah.ayahNumber] = length
                                            val isHighlighted =
                                                activeTilawaSurahId == ayah.surahId &&
                                                    activeTilawaAyahNum == ayah.ayahNumber
                                            val bg = if (isHighlighted) highlightColor else Color.Transparent
                                            val link = LinkAnnotation.Clickable(
                                                tag = "ayah_${ayah.id}",
                                                styles = TextLinkStyles(
                                                    style = SpanStyle(
                                                        color = inkColor,
                                                        background = bg,
                                                        fontFamily = quranFontFamily
                                                    )
                                                ),
                                                linkInteractionListener = { onAyahClick(ayah) }
                                            )
                                            withLink(link) {
                                                append(ayah.textUthmani)
                                                withStyle(
                                                    SpanStyle(
                                                        color = ayahNumberColor,
                                                        background = bg,
                                                        fontSize = ayahNumberSizeSp.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        fontFamily = quranFontFamily
                                                    )
                                                ) {
                                                    append(ArabicNormalizer.formatAyahEndMark(ayah.ayahNumber))
                                                }
                                            }
                                        }
                                    }
                                    annotated to offsets
                                }

                                // Gently scroll the currently recited verse into view on long pages
                                LaunchedEffect(activeTilawaSurahId, activeTilawaAyahNum, textLayoutResult) {
                                    if (activeTilawaSurahId == surahId && activeTilawaAyahNum != null) {
                                        val layout = textLayoutResult ?: return@LaunchedEffect
                                        val startOffset = ayahCharOffsets[activeTilawaAyahNum] ?: return@LaunchedEffect
                                        if (startOffset in 0 until paragraphText.length) {
                                            runCatching {
                                                val box = layout.getBoundingBox(startOffset)
                                                bringIntoViewRequester.bringIntoView(box)
                                            }
                                        }
                                    }
                                }

                                Text(
                                    text = paragraphText,
                                    onTextLayout = { textLayoutResult = it },
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = quranFontFamily,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = fontSizeSp.sp,
                                        lineHeight = (fontSizeSp * 2.05f).sp
                                    ),
                                    textAlign = TextAlign.Justify,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .bringIntoViewRequester(bringIntoViewRequester)
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                        .testTag("mushaf_paragraph_block_${pageNumber}_$surahId")
                                )
                            }

                            AyahDisplayMode.VERSE_PER_LINE -> {
                                // One Ayah per line with subtle hairline separators, golden recitation frame & auto-scroll
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("mushaf_verse_per_line_block_${pageNumber}_$surahId"),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    surahAyahs.forEachIndexed { idx, ayah ->
                                        val isHighlighted =
                                            activeTilawaSurahId == ayah.surahId &&
                                                activeTilawaAyahNum == ayah.ayahNumber
                                        val verseBringIntoView = remember(ayah.id) { BringIntoViewRequester() }
                                        LaunchedEffect(isHighlighted) {
                                            if (isHighlighted) {
                                                runCatching { verseBringIntoView.bringIntoView() }
                                            }
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .bringIntoViewRequester(verseBringIntoView)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { onAyahClick(ayah) }
                                                .testTag("ayah_${ayah.surahId}_${ayah.ayahNumber}"),
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isHighlighted) extra.ayahHighlight else Color.Transparent,
                                            border = if (isHighlighted) {
                                                BorderStroke(1.dp, extra.gold.copy(alpha = 0.65f))
                                            } else {
                                                null
                                            }
                                        ) {
                                            val ayahNumberSizeSp = (fontSizeSp * 0.66f).coerceAtLeast(12f)
                                            val verseAnnotated = remember(
                                                ayah,
                                                extra.ayahNumberColor,
                                                ayahNumberSizeSp,
                                                MaterialTheme.colorScheme.onSurface,
                                                quranFontFamily
                                            ) {
                                                buildAnnotatedString {
                                                    append(ayah.textUthmani)
                                                    withStyle(
                                                        SpanStyle(
                                                            color = extra.ayahNumberColor,
                                                            fontSize = ayahNumberSizeSp.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            fontFamily = quranFontFamily
                                                        )
                                                    ) {
                                                        append(ArabicNormalizer.formatAyahEndMark(ayah.ayahNumber))
                                                    }
                                                }
                                            }
                                            Text(
                                                text = verseAnnotated,
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    fontFamily = quranFontFamily,
                                                    fontWeight = FontWeight.Normal,
                                                    fontSize = fontSizeSp.sp,
                                                    lineHeight = (fontSizeSp * 2.0f).sp
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                textAlign = TextAlign.Start,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                            )
                                        }
                                        if (idx < surahAyahs.lastIndex) {
                                            HorizontalDivider(
                                                color = extra.parchmentBorder.copy(alpha = 0.25f),
                                                thickness = 0.6.dp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Brief loading indicator while initial 6,236-ayah offline seed completes on first launch
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "جارٍ تهيئة المصحف الشريف كاملاً (٦٠٤ صفحات) محلياً...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Page Number Medallion Footer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RubElHizbEmblem(
                        size = 36.dp,
                        color = extra.gold,
                        centerText = ArabicNormalizer.toArabicDigits(pageNumber),
                        textColor = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Exact End-of-Wird Marker Banner
        if (isEndOfWirdPage && currentWird != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("end_of_wird_marker_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                border = BorderStroke(1.dp, extra.gold)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "✦ نهاية ورد اليوم (اليوم ${ArabicNormalizer.toArabicDigits(currentWird.dayIndex)}) ✦",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "يمكنك تأكيد إتمام الورد الآن أو مواصلة القراءة بحرية إلى الصفحة التالية.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                    if (!currentWird.isCompleted) {
                        Button(
                            onClick = { onCompleteWird(currentWird) },
                            modifier = Modifier.testTag("mushaf_complete_wird_button")
                        ) {
                            Icon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("أتممت ورد اليوم")
                        }
                    } else {
                        Text(
                            text = "✓ تم تسجيل إتمام هذا الورد بحمد الله",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TilawaBottomBar(
    tilawaState: TilawaUiState,
    currentPageSurahId: Int,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onHideBar: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevAyah: () -> Unit,
    onNextAyah: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onPlayTodaysWird: () -> Unit,
    onPlayFatihaQuick: () -> Unit,
    onDismissStatus: () -> Unit,
    onToggleCompatibilityEngine: () -> Unit,
    onSpeedSelected: (Float) -> Unit,
    onRepeatSelected: (RepeatModeOption) -> Unit,
    onSleepTimerSelected: (SleepTimerOption) -> Unit,
    onPickLocalAudioFolder: () -> Unit,
    onPickSingleAudioFile: () -> Unit,
    onResetToDefaultReciter: () -> Unit
) {
    val extra = LocalWirdiColors.current
    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
    val pageSurahName = QuranCatalogData.getSurahById(currentPageSurahId).nameAr

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tilawa_bottom_bar"),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 4.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = extra.parchmentBorder.copy(alpha = 0.45f))

            // Full, readable multi-line status / missing-surah / muted-volume banner (never truncated)
            AnimatedVisibility(visible = !tilawaState.statusMessage.isNullOrBlank()) {
                val msg = tilawaState.statusMessage.orEmpty()
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("tilawa_status_banner"),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    border = BorderStroke(0.8.dp, extra.gold.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onDismissStatus,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "إغلاق التنبيه",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        if (tilawaState.isMissingSurahNotice) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onPlayFatihaQuick,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tilawa_try_fatiha_button")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("تشغيل الفاتحة", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = onPickLocalAudioFolder,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.FolderOpen, null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("استيراد السور", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // Slim Compact Audio Mini Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onPlayPause() }
                        .testTag("tilawa_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (tilawaState.isBuffering && !tilawaState.isPlaying) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (tilawaState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (tilawaState.isPlaying) "إيقاف مؤقت" else "تشغيل التلاوة",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            tilawaState.isPlaying || tilawaState.hasActivePlayback ->
                                "سورة ${tilawaState.currentSurahName} • الآية ${
                                    ArabicNormalizer.toArabicDigits(tilawaState.currentAyahNumber)
                                }"
                            tilawaState.hasLocalAudioPack ->
                                "${tilawaState.reciterName} • سورة $pageSurahName"
                            else -> "التلاوة الصوتية عبر الإنترنت"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (tilawaState.isBuffering && !tilawaState.isPlaying) {
                            "جارٍ الاتصال ببث التلاوة عبر الإنترنت..."
                        } else if (tilawaState.hasLocalAudioPack) {
                            buildString {
                                append(tilawaState.reciterName)
                                append(if (tilawaState.isUsingBundledDefault) " • بث مباشر" else " • محلي")
                                append(" • ${tilawaState.playbackSpeed}×")
                                append(" • ${tilawaState.repeatOption.labelAr}")
                                tilawaState.sleepRemainingSeconds?.let { sec ->
                                    append(" • مؤقت ${ArabicNormalizer.toArabicDigits(sec / 60)} د")
                                }
                            }
                        } else {
                            "اضغط للاستماع عبر الإنترنت أو استيراد مجلد محلي"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onPrevAyah) {
                    Icon(Icons.Filled.SkipNext, contentDescription = "الآية السابقة", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onNextAyah) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = "الآية التالية", modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = onToggleExpand,
                    modifier = Modifier.testTag("tilawa_expand_button")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                        contentDescription = if (isExpanded) "طي مشغل التلاوة" else "توسيع مشغل التلاوة",
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onHideBar,
                    modifier = Modifier.testTag("tilawa_hide_bar_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "إخفاء شريط التلاوة",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Expanded Offline Tilawa Controls
            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Progress slider + skip 10s
                    if (tilawaState.durationMs > 0L) {
                        Slider(
                            value = tilawaState.positionMs.toFloat().coerceIn(0f, tilawaState.durationMs.toFloat()),
                            onValueChange = { onSeekTo(it.toLong()) },
                            valueRange = 0f..tilawaState.durationMs.toFloat()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onSeekBy(-10_000L) }) {
                            Icon(Icons.Filled.FastRewind, contentDescription = "ترجيع ١٠ ثوانٍ")
                        }
                        OutlinedButton(
                            onClick = onPlayTodaysWird,
                            modifier = Modifier.testTag("tilawa_wird_mode_button")
                        ) {
                            Icon(Icons.Filled.Headphones, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("استماع لورد اليوم")
                        }
                        IconButton(onClick = { onSeekBy(10_000L) }) {
                            Icon(Icons.Filled.FastForward, contentDescription = "تقديم ١٠ ثوانٍ")
                        }
                    }

                    // Speed Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("السرعة:", style = MaterialTheme.typography.labelMedium)
                        speeds.forEach { sp ->
                            FilterChip(
                                selected = tilawaState.playbackSpeed == sp,
                                onClick = { onSpeedSelected(sp) },
                                label = { Text("${sp}×") }
                            )
                        }
                    }

                    // Repeat Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Repeat, null, modifier = Modifier.size(16.dp))
                        Text("التكرار:", style = MaterialTheme.typography.labelMedium)
                        RepeatModeOption.entries.forEach { opt ->
                            FilterChip(
                                selected = tilawaState.repeatOption == opt,
                                onClick = { onRepeatSelected(opt) },
                                label = { Text(opt.labelAr) }
                            )
                        }
                    }

                    // Sleep Timer Selector
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Timer, null, modifier = Modifier.size(16.dp))
                            Text("مؤقت النوم:", style = MaterialTheme.typography.labelMedium)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                SleepTimerOption.OFF,
                                SleepTimerOption.MIN_15,
                                SleepTimerOption.MIN_30,
                                SleepTimerOption.MIN_45,
                                SleepTimerOption.END_OF_WIRD
                            ).forEach { opt ->
                                FilterChip(
                                    selected = tilawaState.sleepTimerOption == opt,
                                    onClick = { onSleepTimerSelected(opt) },
                                    label = { Text(opt.labelAr, maxLines = 1) }
                                )
                            }
                        }
                    }

                    // Local Offline Audio Pack Management
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onPickLocalAudioFolder,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tilawa_import_folder_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(Icons.Filled.FolderOpen, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("استيراد مجلد قارئ", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onPickSingleAudioFile,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                "ملف لسورة $pageSurahName",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Device Compatibility Audio Engine Toggle (for Redmi / MediaTek / MIUI devices)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "محرك الصوت التوافقي (أجهزة Redmi / MIUI)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (tilawaState.isUsingCompatibilityPlayer) {
                                        "مفعّل: يستخدم مشغل النظام الأصلي MediaPlayer"
                                    } else {
                                        "جرّب تفعيله إذا لم يصدر صوت على هاتفك"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = tilawaState.isUsingCompatibilityPlayer,
                                onCheckedChange = { onToggleCompatibilityEngine() },
                                modifier = Modifier.testTag("tilawa_compatibility_engine_switch")
                            )
                        }
                    }

                    if (!tilawaState.isUsingBundledDefault && tilawaState.bundledSurahCount > 0) {
                        OutlinedButton(
                            onClick = onResetToDefaultReciter,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tilawa_reset_default_reciter_button")
                        ) {
                            Text("العودة للقارئ الافتراضي: الشيخ سعد الغامدي (عبر الإنترنت)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MushafLightDarkPillToggle(
    isDarkActive: Boolean,
    onSelectDark: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalWirdiColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isDarkActive) extra.gold.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier.padding(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Light Mode Half
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onSelectDark(false) }
                    .testTag("mushaf_light_mode_chip"),
                shape = RoundedCornerShape(18.dp),
                color = if (!isDarkActive) MaterialTheme.colorScheme.primary else Color.Transparent
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LightMode,
                        contentDescription = "الوضع الفاتح للمصحف",
                        tint = if (!isDarkActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "فاتح",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (!isDarkActive) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (!isDarkActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            // Dark Mode Half
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onSelectDark(true) }
                    .testTag("mushaf_dark_mode_chip"),
                shape = RoundedCornerShape(18.dp),
                color = if (isDarkActive) extra.goldContainer else Color.Transparent
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DarkMode,
                        contentDescription = "الوضع الداكن للمصحف",
                        tint = if (isDarkActive) extra.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "داكن",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isDarkActive) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isDarkActive) extra.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun MushafQuickToolChip(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color? = null
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        border = BorderStroke(
            width = 0.8.dp,
            color = if (isActive) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint ?: if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun buildWirdProgressSubtitle(currentPage: Int, wird: DailyWirdEntity?): String? {
    if (wird == null) return null
    val total = (wird.endPage - wird.startPage + 1).coerceAtLeast(1)
    return if (currentPage in wird.startPage..wird.endPage) {
        val currentIdx = currentPage - wird.startPage + 1
        "صفحة ${ArabicNormalizer.toArabicDigits(currentIdx)} من ${ArabicNormalizer.toArabicDigits(total)} في ورد اليوم"
    } else {
        "ورد اليوم: ${ArabicNormalizer.toArabicDigits(wird.startPage)}–${ArabicNormalizer.toArabicDigits(wird.endPage)}"
    }
}
