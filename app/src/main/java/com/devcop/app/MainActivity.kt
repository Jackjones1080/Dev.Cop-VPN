package com.devcop.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import com.devcop.app.ui.components.VpnScreen
import com.devcop.app.ui.screens.*
import com.devcop.app.ui.theme.DevCopTheme
import com.devcop.app.ui.theme.getStrings
import com.devcop.app.ui.viewmodel.VpnViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: VpnViewModel = viewModel()
            val settings by viewModel.settings.collectAsState()

            val layoutDirection = if (settings.language == "Persian") LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                DevCopTheme(
                    themeMode = settings.themeMode,
                    accentColor = settings.accentColor
                ) {
                    PattNgApp(viewModel = viewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PattNgApp(viewModel: VpnViewModel = viewModel()) {
    val pagerState = rememberPagerState(pageCount = { 5 })
    val coroutineScope = rememberCoroutineScope()

    val isConnected by viewModel.isConnected.collectAsState()
    val connectionTime by viewModel.connectionTime.collectAsState()
    val trafficStats by viewModel.trafficStats.collectAsState()
    val currentPing by viewModel.currentPing.collectAsState()
    val currentKey by viewModel.currentKey.collectAsState()
    val scannedEndpoints by viewModel.scannedEndpoints.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val settings by viewModel.settings.collectAsState()

    val strings = getStrings(settings.language)

    val items = listOf(
        Pair(VpnScreen.Home, strings.home),
        Pair(VpnScreen.Generator, strings.keyGen),
        Pair(VpnScreen.Scanner, strings.endpoints),
        Pair(VpnScreen.Settings, strings.settings),
        Pair(VpnScreen.About, strings.about)
    )

    Scaffold(
        bottomBar = {
            NavigationBar(
                modifier = Modifier.fillMaxWidth()
            ) {
                items.forEachIndexed { index, (screen, title) ->
                    val selected = pagerState.currentPage == index
                    NavigationBarItem(
                        icon = { Icon(screen.icon, contentDescription = title) },
                        label = { Text(title, maxLines = 1) },
                        selected = selected,
                        onClick = {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(index)
                            }
                        },
                        modifier = Modifier.testTag("nav_${screen.route}")
                    )
                }
            }
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { page ->
            when (page) {
                0 -> MainVpnScreen(
                    isConnected = isConnected,
                    connectionTime = connectionTime,
                    trafficStats = trafficStats,
                    currentPing = currentPing,
                    protocolVersion = settings.protocolVersion,
                    language = settings.language,
                    onToggleConnection = { viewModel.toggleConnection() },
                    onProtocolChange = { newProto ->
                        viewModel.updateSettings(settings.copy(protocolVersion = newProto))
                    }
                )
                1 -> KeyGeneratorScreen(
                    currentKey = currentKey,
                    language = settings.language,
                    onGenerateKey = { viewModel.generateNewKey() }
                )
                2 -> EndpointScannerScreen(
                    endpoints = scannedEndpoints,
                    isScanning = isScanning,
                    language = settings.language,
                    onStartScan = { viewModel.startScanning() }
                )
                3 -> SettingsScreen(
                    settings = settings,
                    onUpdateSettings = { newSettings -> viewModel.updateSettings(newSettings) }
                )
                4 -> AboutScreen(language = settings.language)
            }
        }
    }
}
