package com.raindroid.app.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.raindroid.app.RainDroidApplication
import com.raindroid.app.core.design.BuiltInSkinPacks
import com.raindroid.app.core.design.RainDroidTheme
import com.raindroid.app.core.nav.StudioDestination
import com.raindroid.app.core.nav.StudioNavState
import com.raindroid.app.core.nav.VaultTab
import com.raindroid.app.data.prefs.AppPreferencesSnapshot
import com.raindroid.app.di.AppContainer
import com.raindroid.app.ui.command.CommandPaletteActivity
import com.raindroid.app.ui.settings.SettingsScreen
import com.raindroid.app.ui.studio.FoldersVaultScreen
import com.raindroid.app.ui.canvas.DashboardStudioScreen
import kotlinx.coroutines.launch

/**
 * Lean 3-destination Widget Studio shell (Widgets, Folders & Vault, Settings).
 * Uses NavigationBar on phones and NavigationRail on wide screens (>= 840dp).
 * Supports Ctrl+K to launch CommandPaletteActivity without intercepting bare text keys.
 */
class MainActivity : ComponentActivity() {

    private var navState by mutableStateOf(StudioNavState())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyLaunchIntent(intent)

        val container = (application as RainDroidApplication).container

        setContent {
            val prefs by container.preferencesRepository.preferencesFlow.collectAsState(initial = AppPreferencesSnapshot())
            val isSystemDark = isSystemInDarkTheme()
            val artworkColors = remember { container.liveMediaArtworkCache.currentColors() }
            val wallpaperTokens = remember(prefs.themePresetId, isSystemDark) {
                if (prefs.themePresetId == com.raindroid.app.core.design.ThemePresetId.WALLPAPER_CHAMELEON) {
                    com.raindroid.app.core.design.WallpaperChameleonExtractor.extractTokens(this, isSystemDark)
                } else {
                    null
                }
            }
            val tokens = remember(prefs.themePresetId, prefs.customThemeTokens, isSystemDark, artworkColors, wallpaperTokens) {
                BuiltInSkinPacks.resolveTokens(
                    presetId = prefs.themePresetId,
                    isSystemDark = isSystemDark,
                    customTokens = prefs.customThemeTokens,
                    albumAccentHex = artworkColors?.accentHex,
                    albumSurfaceHex = artworkColors?.dominantHex,
                    wallpaperTokens = wallpaperTokens,
                )
            }

            RainDroidTheme(tokens = tokens) {
                StudioShell(
                    container = container,
                    navState = navState,
                    onUpdateNav = { navState = it },
                    onOpenCommandPalette = {
                        startActivity(Intent(this, CommandPaletteActivity::class.java))
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        applyLaunchIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        val container = (application as RainDroidApplication).container
        // Single-pass PackageManager scan shared directly with uninstalled-app cleanup
        lifecycleScope.launch {
            val installed = container.appLauncherRepository.loadInstalledApps(forceRefresh = true)
            container.appLauncherRepository.cleanupUninstalledApps(installed.map { it.packageName }.toSet())
        }
    }

    private fun applyLaunchIntent(launchIntent: Intent?) {
        when (launchIntent?.getStringExtra(EXTRA_INITIAL_DESTINATION)) {
            "FOLDERS_VAULT" -> {
                navState = navState.copy(
                    destination = StudioDestination.FOLDERS_VAULT,
                    vaultTab = VaultTab.SMART_FOLDERS,
                    focusedFolderId = launchIntent.getStringExtra(EXTRA_FOCUS_FOLDER_ID),
                )
            }
            "VAULT_NOTES" -> {
                navState = navState.copy(
                    destination = StudioDestination.FOLDERS_VAULT,
                    vaultTab = VaultTab.PINNED_NOTES,
                )
            }
        }
    }

    companion object {
        const val EXTRA_INITIAL_DESTINATION = "extra_initial_destination"
        const val EXTRA_FOCUS_FOLDER_ID = "extra_focus_folder_id"

        fun createOpenFolderIntent(context: Context, folderId: String): Intent =
            Intent(context, MainActivity::class.java).apply {
                putExtra(EXTRA_INITIAL_DESTINATION, "FOLDERS_VAULT")
                putExtra(EXTRA_FOCUS_FOLDER_ID, folderId)
            }

        fun createOpenVaultNotesIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java).apply {
                putExtra(EXTRA_INITIAL_DESTINATION, "VAULT_NOTES")
            }
    }
}

@Composable
private fun StudioShell(
    container: AppContainer,
    navState: StudioNavState,
    onUpdateNav: (StudioNavState) -> Unit,
    onOpenCommandPalette: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.isCtrlPressed && ev.key == Key.K) {
                    onOpenCommandPalette()
                    true
                } else {
                    false
                }
            },
        color = MaterialTheme.colorScheme.background,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 840.dp

            BackHandler(enabled = !isWide && navState.selectedSettingsCategory != null) {
                val (next, _) = navState.navigateBackOnPhone()
                onUpdateNav(next)
            }

            if (isWide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        StudioDestination.entries.forEach { dest ->
                            NavigationRailItem(
                                selected = navState.destination == dest,
                                onClick = { onUpdateNav(navState.selectDestination(dest)) },
                                icon = {
                                    Icon(
                                        painter = painterResource(dest.iconRes),
                                        contentDescription = dest.title,
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                                label = { Text(text = dest.title) },
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        StudioDestinationContent(
                            container = container,
                            navState = navState,
                            isWide = true,
                            onUpdateNav = onUpdateNav,
                            onOpenCommandPalette = onOpenCommandPalette,
                        )
                    }
                }
            } else {
                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            StudioDestination.entries.forEach { dest ->
                                NavigationBarItem(
                                    selected = navState.destination == dest,
                                    onClick = { onUpdateNav(navState.selectDestination(dest)) },
                                    icon = {
                                        Icon(
                                            painter = painterResource(dest.iconRes),
                                            contentDescription = dest.title,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    },
                                    label = { Text(text = dest.title) },
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        StudioDestinationContent(
                            container = container,
                            navState = navState,
                            isWide = false,
                            onUpdateNav = onUpdateNav,
                            onOpenCommandPalette = onOpenCommandPalette,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioDestinationContent(
    container: AppContainer,
    navState: StudioNavState,
    isWide: Boolean,
    onUpdateNav: (StudioNavState) -> Unit,
    onOpenCommandPalette: () -> Unit,
) {
    when (navState.destination) {
        StudioDestination.WIDGETS -> DashboardStudioScreen(
            container = container,
            isWideScreen = isWide,
            onOpenCommandPalette = onOpenCommandPalette,
        )
        StudioDestination.FOLDERS_VAULT -> FoldersVaultScreen(
            container = container,
            activeTab = navState.vaultTab,
            onSelectTab = { onUpdateNav(navState.copy(vaultTab = it)) },
            isWideScreen = isWide,
        )
        StudioDestination.SETTINGS -> SettingsScreen(
            container = container,
            isWideScreen = isWide,
            selectedCategory = navState.selectedSettingsCategory,
            onSelectCategory = { cat -> onUpdateNav(navState.copy(selectedSettingsCategory = cat)) },
        )
    }
}
