package com.devcop.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devcop.app.data.ScannedEndpoint
import com.devcop.app.masque.IpScan
import com.devcop.app.masque.MasqueEndpointScanner
import com.devcop.app.masque.ScanMode
import com.devcop.app.ui.theme.getStrings

@Composable
fun EndpointScannerScreen(
    endpoints: List<ScannedEndpoint>,
    selectedEndpoint: String,
    isScanning: Boolean,
    scanProgress: MasqueEndpointScanner.ScanProgress?,
    scanMode: String,
    scanIpVersion: String,
    errorMessage: String?,
    language: String,
    onStartScan: () -> Unit,
    onSelectEndpoint: (ScannedEndpoint) -> Unit,
    onScanModeChange: (String) -> Unit,
    onScanIpVersionChange: (String) -> Unit
) {
    val strings = getStrings(language)
    val activeScanMode = ScanMode.parse(scanMode)
    val activeIpScan = IpScan.parse(scanIpVersion)

    val modeOptions = listOf(
        ScanMode.BALANCED to "Balanced",
        ScanMode.TURBO to "Turbo",
        ScanMode.VERIFIED to "Verified",
        ScanMode.THOROUGH to "Thorough",
        ScanMode.IRONCLAD to "Ironclad"
    )
    val ipOptions = listOf(
        IpScan.V4 to "IPv4",
        IpScan.V6 to "IPv6",
        IpScan.BOTH to "Dual"
    )

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { if (!isScanning) onStartScan() },
                modifier = Modifier.testTag("fab_start_scan")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = strings.scanEndpoints)
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.NetworkCheck, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.endpoints,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        modeOptions.forEach { (mode, label) ->
                            FilterChip(
                                selected = activeScanMode == mode,
                                enabled = !isScanning,
                                onClick = { onScanModeChange(mode.type) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("scanner_chip_mode_${mode.type}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ipOptions.forEach { (ipOpt, label) ->
                            FilterChip(
                                selected = activeIpScan == ipOpt,
                                enabled = !isScanning,
                                onClick = { onScanIpVersionChange(ipOpt.type) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("scanner_chip_ip_${ipOpt.type}")
                            )
                        }
                    }
                }
            }

            if (isScanning) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val progress = scanProgress
                        if (progress != null && progress.total > 0) {
                            LinearProgressIndicator(
                                progress = { (progress.probed.toFloat() / progress.total.toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("scan_progress_bar")
                            )
                            val summary = String.format(
                                strings.scanProgressFormat,
                                progress.probed,
                                progress.total,
                                progress.found
                            ) + (progress.bestPingMs?.let { " • ${it}ms" } ?: "")
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("scan_progress_text")
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("scan_progress_bar")
                            )
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Text(
                            text = errorMessage,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (endpoints.isEmpty() && !isScanning) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Text(
                            text = strings.noEndpointsHint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            items(endpoints) { ep ->
                val epString = ep.formattedEndpoint()
                val isSelected = selectedEndpoint == epString
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectEndpoint(ep) }
                        .testTag("endpoint_item_${ep.ipAddress}_${ep.port}"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = epString,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${ep.protocol} • Loss: ${ep.packetLoss}% • Est: ${ep.speedMbps} Mbps",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Badge(
                                containerColor = if (ep.isOptimal) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(text = "${ep.pingMs} ms")
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            if (isSelected) {
                                Text(
                                    text = strings.selected,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            } else if (ep.isOptimal) {
                                Text(
                                    text = strings.optimal,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
