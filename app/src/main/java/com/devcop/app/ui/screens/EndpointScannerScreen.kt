package com.devcop.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.devcop.app.ui.theme.getStrings

@Composable
fun EndpointScannerScreen(
    endpoints: List<ScannedEndpoint>,
    isScanning: Boolean,
    language: String,
    onStartScan: () -> Unit
) {
    val strings = getStrings(language)

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onStartScan,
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

            if (isScanning) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            items(endpoints) { ep ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("endpoint_item_${ep.ipAddress}"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${ep.ipAddress}:${ep.port}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${strings.download}: ${ep.speedMbps} Mbps | Loss: ${ep.packetLoss}%",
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
                            if (ep.isOptimal) {
                                Text(
                                    text = "Optimal",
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
