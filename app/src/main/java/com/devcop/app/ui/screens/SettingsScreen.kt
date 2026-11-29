package com.devcop.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devcop.app.data.VpnSettings
import com.devcop.app.ui.theme.getStrings

@Composable
fun SettingsScreen(
    settings: VpnSettings,
    onUpdateSettings: (VpnSettings) -> Unit
) {
    val strings = getStrings(settings.language)
    var themeMode by remember(settings.themeMode) { mutableStateOf(settings.themeMode) }
    var accentColor by remember(settings.accentColor) { mutableStateOf(settings.accentColor) }
    var language by remember(settings.language) { mutableStateOf(settings.language) }

    val colorOptions = listOf(
        "Indigo" to Color(0xFF6366F1),
        "Emerald" to Color(0xFF10B981),
        "Crimson" to Color(0xFFEF4444),
        "Amber" to Color(0xFFF59E0B),
        "Blue" to Color(0xFF3B82F6)
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Theme Mode Section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(text = strings.themeMode, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("System Default", "Dark", "Light").forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = {
                                    themeMode = mode
                                    onUpdateSettings(settings.copy(themeMode = mode))
                                },
                                label = { Text(mode) },
                                modifier = Modifier.testTag("chip_theme_$mode")
                            )
                        }
                    }
                }
            }
        }

        // App Color Section (Showing color swatches instead of names)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(text = strings.appColor, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        colorOptions.forEach { (name, color) ->
                            val isSelected = accentColor == name
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .clickable {
                                        accentColor = name
                                        onUpdateSettings(settings.copy(accentColor = name))
                                    }
                                    .then(
                                        if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else Modifier
                                    )
                                    .testTag("color_swatch_$name"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Language Section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(text = strings.language, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("English", "Persian").forEach { lang ->
                            FilterChip(
                                selected = language == lang,
                                onClick = {
                                    language = lang
                                    onUpdateSettings(settings.copy(language = lang))
                                },
                                label = { Text(if (lang == "Persian") "فارسی" else "English") },
                                modifier = Modifier.testTag("chip_lang_$lang")
                            )
                        }
                    }
                }
            }
        }
    }
}
