package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.WirdiThemeMode
import com.example.domain.HijriDateFormatter
import com.example.ui.components.KhatmaDuaDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.IndexSearchScreen
import com.example.ui.screens.MushafScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.theme.WirdiTheme
import com.example.ui.viewmodel.WirdiViewModel

enum class WirdiTab(
    val labelAr: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD("الورد", Icons.Filled.Home, Icons.Outlined.Home, "nav_dashboard"),
    MUSHAF("المصحف", Icons.Filled.MenuBook, Icons.Outlined.MenuBook, "nav_mushaf"),
    PLANNER("الخطة", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_planner"),
    INDEX("الفهرس", Icons.Filled.Search, Icons.Outlined.Search, "nav_index"),
    STATS("الإنجاز", Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_stats"),
    SETTINGS("الإعدادات", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
}

@Composable
fun WirdiApp(
    viewModel: WirdiViewModel,
    openTodaysWirdSignal: Int = 0,
    onKeepScreenOnChanged: (Boolean) -> Unit,
    onDarkSystemBarsChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tilawaState by viewModel.tilawaState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(WirdiTab.DASHBOARD) }
    var previousTabBeforeSettings by remember { mutableStateOf(WirdiTab.DASHBOARD) }
    var showStandaloneDuaDialog by remember { mutableStateOf(false) }
    var pendingSingleAudioSurahId by remember { mutableIntStateOf(1) }

    val snackbarHostState = remember { SnackbarHostState() }

    val isMushafNightActive = currentTab == WirdiTab.MUSHAF &&
        (uiState.preferences.mushafNightMode || uiState.preferences.themeMode == WirdiThemeMode.OLED_DARK)
    val mushafNightOverride = if (isMushafNightActive) uiState.preferences.mushafNightPalette else null
    val isDarkSurfaceActive = isMushafNightActive || uiState.preferences.themeMode == WirdiThemeMode.OLED_DARK

    // Keep screen on dynamically while in Mushaf if enabled in preferences
    LaunchedEffect(uiState.preferences.keepScreenOn, currentTab) {
        onKeepScreenOnChanged(uiState.preferences.keepScreenOn && currentTab == WirdiTab.MUSHAF)
    }

    // Adapt status & navigation bar icons smoothly for Night Reading Mode and OLED Dark theme
    LaunchedEffect(isDarkSurfaceActive) {
        onDarkSystemBarsChanged(isDarkSurfaceActive)
    }

    // Surface snackbar feedback cleanly
    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // Open Mushaf directly to today's Wird when user taps the daily reminder notification
    LaunchedEffect(openTodaysWirdSignal, uiState.isInitialized) {
        if (openTodaysWirdSignal > 0 && uiState.isInitialized) {
            uiState.dashboard.currentWird?.let { wird ->
                viewModel.setCurrentMushafPage(wird.startPage)
            }
            currentTab = WirdiTab.MUSHAF
        }
    }

    // Zero-permission SAF Launchers (Google Play Policy compliant)
    val audioFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.importLocalAudioPack(treeUri)
        }
    }

    val singleAudioFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = DocumentFile.fromSingleUri(context, uri)?.name ?: "تلاوة محلية"
            viewModel.importSingleSurahAudio(pendingSingleAudioSurahId, uri, displayName)
        }
    }

    val mushafTextPackPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importMushafTextPack(uri)
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackup(uri)
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBackup(uri)
        }
    }

    // Force strict Arabic Right-to-Left layout direction across the entire app
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        WirdiTheme(
            themeMode = uiState.preferences.themeMode,
            mushafNightOverride = mushafNightOverride
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp
                val compactTabs = remember {
                    listOf(WirdiTab.DASHBOARD, WirdiTab.MUSHAF, WirdiTab.PLANNER, WirdiTab.INDEX, WirdiTab.STATS)
                }
                val isBottomBarHidden = uiState.preferences.isBottomBarHidden
                val showCompactBottomBar = !useNavigationRail && currentTab != WirdiTab.SETTINGS && !isBottomBarHidden

                if (!useNavigationRail && isBottomBarHidden && currentTab != WirdiTab.SETTINGS) {
                    BackHandler {
                        viewModel.setBottomBarHidden(false)
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        AnimatedVisibility(
                            visible = showCompactBottomBar,
                            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                        ) {
                            WirdiCompactBottomBar(
                                tabs = compactTabs,
                                currentTab = currentTab,
                                onSelectTab = { currentTab = it },
                                onHideBar = { viewModel.setBottomBarHidden(true) }
                            )
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavigationRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                WirdiTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.labelAr
                                            )
                                        },
                                        label = { Text(tab.labelAr, maxLines = 1) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }

                        when (currentTab) {
                            WirdiTab.DASHBOARD -> DashboardScreen(
                                uiState = uiState,
                                onOpenMushafPage = { page ->
                                    viewModel.setCurrentMushafPage(page)
                                    currentTab = WirdiTab.MUSHAF
                                },
                                onPlayTodaysWird = {
                                    uiState.dashboard.currentWird?.let { wird ->
                                        viewModel.setCurrentMushafPage(wird.startPage)
                                    }
                                    viewModel.playTodaysWirdAudio()
                                    currentTab = WirdiTab.MUSHAF
                                },
                                onToggleWirdDone = { wird, done -> viewModel.toggleWirdCompletion(wird, done) },
                                onQuickCreateKhatma = { days ->
                                    viewModel.createKhatmaPlan(
                                        title = "",
                                        totalDays = days,
                                        startDateEpochDay = HijriDateFormatter.todayEpochDay(),
                                        startPage = 1,
                                        splitMode = uiState.preferences.defaultSplitMode
                                    )
                                },
                                onOpenPlanner = { currentTab = WirdiTab.PLANNER },
                                onOpenSettings = {
                                    previousTabBeforeSettings = currentTab
                                    currentTab = WirdiTab.SETTINGS
                                },
                                onCatchUpMissed = { viewModel.handleMissedCatchUp() },
                                onRedistributeMissed = { viewModel.handleMissedRedistribute() },
                                onMarkAllPreviousDone = { viewModel.markAllPreviousWirdsCompleted() },
                                onSetPrimaryReminder = { enabled, hour, minute ->
                                    viewModel.setPrimaryReminder(enabled, hour, minute)
                                },
                                onSetSecondaryReminder = { enabled, hour, minute ->
                                    viewModel.setSecondaryReminder(enabled, hour, minute)
                                },
                                onSendTestReminder = { viewModel.sendTestReminderNotification() },
                                onShowMessage = { viewModel.showMessage(it) },
                                modifier = Modifier.weight(1f)
                            )

                            WirdiTab.MUSHAF -> MushafScreen(
                                uiState = uiState,
                                tilawaState = tilawaState,
                                viewModel = viewModel,
                                onPickLocalAudioFolder = { audioFolderPicker.launch(null) },
                                onPickSingleAudioFile = { surahId ->
                                    pendingSingleAudioSurahId = surahId
                                    singleAudioFilePicker.launch(arrayOf("audio/*"))
                                },
                                onImportMushafTextPack = {
                                    mushafTextPackPicker.launch(arrayOf("application/json", "*/*"))
                                },
                                modifier = Modifier.weight(1f)
                            )

                            WirdiTab.PLANNER -> PlannerScreen(
                                uiState = uiState,
                                onCreatePlan = { title, days, startEpoch, startPage, mode ->
                                    viewModel.createKhatmaPlan(title, days, startEpoch, startPage, mode)
                                },
                                onRecalibrateActivePlan = { days, startEpoch, mode ->
                                    viewModel.recalibrateActivePlan(days, mode, startEpoch)
                                },
                                onOpenWirdInMushaf = { startPage ->
                                    viewModel.setCurrentMushafPage(startPage)
                                    currentTab = WirdiTab.MUSHAF
                                },
                                onToggleWirdCompleted = { wird, done -> viewModel.toggleWirdCompletion(wird, done) },
                                onMarkAllPreviousDone = { viewModel.markAllPreviousWirdsCompleted() },
                                modifier = Modifier.weight(1f)
                            )

                            WirdiTab.INDEX -> IndexSearchScreen(
                                uiState = uiState,
                                searchQuery = searchQuery,
                                searchResults = searchResults,
                                onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                                onJumpToPage = { page ->
                                    viewModel.setCurrentMushafPage(page)
                                    currentTab = WirdiTab.MUSHAF
                                },
                                onDeleteBookmark = { viewModel.deleteBookmark(it) },
                                modifier = Modifier.weight(1f)
                            )

                            WirdiTab.STATS -> StatsScreen(
                                uiState = uiState,
                                onShowKhatmaDua = { showStandaloneDuaDialog = true },
                                modifier = Modifier.weight(1f)
                            )

                            WirdiTab.SETTINGS -> SettingsScreen(
                                uiState = uiState,
                                tilawaState = tilawaState,
                                viewModel = viewModel,
                                showBackArrow = !useNavigationRail,
                                onNavigateBack = { currentTab = previousTabBeforeSettings },
                                onPickLocalAudioFolder = { audioFolderPicker.launch(null) },
                                onImportMushafTextPack = {
                                    mushafTextPackPicker.launch(arrayOf("application/json", "*/*"))
                                },
                                onExportBackup = { exportBackupLauncher.launch("wirdi_backup.json") },
                                onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Discreet floating restore pill whenever the bottom bar is hidden
                AnimatedVisibility(
                    visible = !useNavigationRail && currentTab != WirdiTab.SETTINGS && isBottomBarHidden,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Surface(
                        onClick = { viewModel.setBottomBarHidden(false) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        tonalElevation = 4.dp,
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bottom_bar_show_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowUp,
                                contentDescription = "إظهار شريط التنقل السفلي",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "القائمة",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Khatma Completion Celebration & Douaa Dialog
                if (uiState.showKhatmaCompletionDua) {
                    KhatmaDuaDialog(
                        isCelebration = true,
                        onDismiss = { viewModel.dismissKhatmaCompletionDua() },
                        onStartNewKhatma = { currentTab = WirdiTab.PLANNER }
                    )
                } else if (showStandaloneDuaDialog) {
                    KhatmaDuaDialog(
                        isCelebration = false,
                        onDismiss = { showStandaloneDuaDialog = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun WirdiCompactBottomBar(
    tabs: List<WirdiTab>,
    currentTab: WirdiTab,
    onSelectTab: (WirdiTab) -> Unit,
    onHideBar: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                thickness = 0.6.dp
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = currentTab == tab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectTab(tab) }
                            .testTag(tab.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                )
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.labelAr,
                                tint = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = tab.labelAr,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1
                        )
                    }
                }

                // Compact 1-tap Hide Bottom Bar button (48dp touch target)
                IconButton(
                    onClick = onHideBar,
                    modifier = Modifier.testTag("bottom_bar_hide_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "إخفاء الشريط السفلي",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
