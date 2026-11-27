package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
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

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useNavigationRail && currentTab != WirdiTab.SETTINGS) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 4.dp
                            ) {
                                compactTabs.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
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
                                onPlayTodaysWird = { viewModel.playTodaysWirdAudio() },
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
