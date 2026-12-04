package io.github.danielyatacoblas.volumetra.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.danielyatacoblas.volumetra.AppLocales
import io.github.danielyatacoblas.volumetra.BuildConfig
import io.github.danielyatacoblas.volumetra.R
import io.github.danielyatacoblas.volumetra.VolumetraApp
import io.github.danielyatacoblas.volumetra.demo.DemoSeeder
import io.github.danielyatacoblas.volumetra.designsystem.LocalReducedMotion
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraTheme
import io.github.danielyatacoblas.volumetra.feature.history.data.CsvExporter
import io.github.danielyatacoblas.volumetra.feature.history.data.TicketData
import io.github.danielyatacoblas.volumetra.feature.history.pdf.TicketPdf
import io.github.danielyatacoblas.volumetra.feature.history.ui.HistoryScreen
import io.github.danielyatacoblas.volumetra.feature.history.ui.TicketScreen
import io.github.danielyatacoblas.volumetra.frames.FrameSourceKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Onboarding → home → measure (per mode) → ticket · history · about · settings. */
@Composable
fun VolumetraNav(startRoute: String? = null, onCameraRouteChange: (Boolean) -> Unit = {}) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val container = (context.applicationContext as VolumetraApp).container
    val prefs = container.prefs
    val store = container.historyStore
    val records by store.records.collectAsState()
    val scope = rememberCoroutineScope()
    var lastExport by remember { mutableLongStateOf(prefs.lastExportMs) }
    val themeMode by prefs.themeMode.collectAsState()
    var language by remember { mutableStateOf(if (AppLocales.supported) AppLocales.current(context) else null) }
    val historyFile = stringResource(R.string.export_history_file)
    val backStackEntry by nav.currentBackStackEntryAsState()
    val onCamera = backStackEntry?.destination?.route?.startsWith("measure/") == true
    LaunchedEffect(onCamera) { onCameraRouteChange(onCamera) }
    LaunchedEffect(Unit) { store.load() }

    fun exportCsv(fileName: String, csv: String) {
        Exports.share(context, container.exportsDir, fileName, csv)
        lastExport = System.currentTimeMillis()
        prefs.lastExportMs = lastExport
    }

    fun markExported(cutoff: Long) {
        lastExport = cutoff
        prefs.lastExportMs = cutoff
    }

    fun openDemo(navController: NavHostController) {
        scope.launch {
            DemoSeeder.seedIfEmpty(store, container.photosDir)?.let(::markExported)
            navController.navigate("measure/${FrameSourceKind.SYNTHETIC.name}")
        }
    }

    val start = when {
        startRoute == DEMO_ROUTE -> "home"
        startRoute != null -> startRoute
        prefs.onboardingDone -> "home"
        else -> "onboarding"
    }
    // "demo" start route (screenshots, store listing): seed sample history and open the demo.
    LaunchedEffect(startRoute) { if (startRoute == DEMO_ROUTE) openDemo(nav) }
    val reducedMotion = LocalReducedMotion.current
    Box(Modifier.fillMaxSize().background(VolumetraTheme.colors.background)) {
        NavHost(
            nav,
            startDestination = start,
            enterTransition = { if (reducedMotion) EnterTransition.None else fadeIn() },
            exitTransition = { if (reducedMotion) ExitTransition.None else fadeOut() }
        ) {
            composable("onboarding") {
                OnboardingScreen(onDone = {
                    prefs.onboardingDone = true
                    nav.navigate("home") { popUpTo("onboarding") { inclusive = true } }
                })
            }
            composable("home") {
                HomeScreen(
                    onMeasure = { kind -> nav.navigate("measure/${kind.name}") },
                    onDemo = { openDemo(nav) },
                    onHistory = { nav.navigate("history") },
                    onAbout = { nav.navigate("about") },
                    onSettings = { nav.navigate("settings") }
                )
            }
            composable("measure/{kind}") { entry ->
                val kind = FrameSourceKind.valueOf(entry.arguments?.getString("kind") ?: FrameSourceKind.SYNTHETIC.name)
                MeasureRoute(kind, onSaved = { id -> nav.navigate("ticket/$id") })
            }
            composable("history") {
                Box(Modifier.safeDrawingPadding()) {
                    HistoryScreen(
                        records = records,
                        lastExportMs = lastExport,
                        onOpen = { id -> nav.navigate("ticket/$id") },
                        onExportCsv = {
                            exportCsv(historyFile, CsvExporter.export(records))
                        },
                        onLoadDemo = {
                            scope.launch { DemoSeeder.seedIfEmpty(store, container.photosDir)?.let(::markExported) }
                        }
                    )
                }
            }
            composable("ticket/{id}") { entry ->
                val id = entry.arguments?.getString("id")
                val record = records.firstOrNull { it.id == id } ?: records.firstOrNull()
                if (record != null) {
                    Box(Modifier.safeDrawingPadding()) {
                        TicketScreen(
                            ticket = TicketData.of(record),
                            exported = record.timestampMs <= lastExport,
                            onShare = {
                                exportCsv("volumetra-${record.id.take(8)}.csv", CsvExporter.export(listOf(record)))
                            },
                            onSharePdf = {
                                scope.launch {
                                    val pdf = withContext(Dispatchers.IO) {
                                        TicketPdf.write(
                                            context,
                                            TicketData.of(record),
                                            BuildConfig.VERSION_NAME,
                                            container.exportsDir
                                        )
                                    }
                                    Exports.shareFile(context, pdf, "application/pdf")
                                }
                            },
                            onNewMeasurement = { nav.popBackStack() }
                        )
                    }
                }
            }
            composable("about") { AboutScreen() }
            composable("settings") {
                SettingsScreen(
                    themeMode = themeMode,
                    onThemeModeChange = prefs::setThemeMode,
                    language = language,
                    onLanguageChange = { choice ->
                        if (AppLocales.supported) {
                            language = choice
                            AppLocales.apply(context, choice)
                        }
                    },
                    onBack = { if (!nav.popBackStack()) nav.navigate("home") }
                )
            }
        }
    }
}

private const val DEMO_ROUTE = "demo"
