package com.example.game.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.core.GraphicsQuality
import com.example.game.core.PlayerSkin
import com.example.game.ui.AppScreen
import com.example.game.ui.GameUiState
import com.example.game.ui.GameViewModel
import com.example.ui.theme.ArmoredSurface
import com.example.ui.theme.CommandAmber
import com.example.ui.theme.CommandDeck
import com.example.ui.theme.CommandVoid
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RadarCyan
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusHealthy
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    uiState: GameUiState,
    viewModel: GameViewModel
) {
    val backTarget = if (uiState.previousScreen == AppScreen.BATTLEFIELD) AppScreen.BATTLEFIELD else AppScreen.MAIN_MENU
    BackHandler { viewModel.navigateTo(backTarget) }
    val s = uiState.settings

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CommandVoid)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { viewModel.navigateTo(backTarget) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Text("COMMAND SETTINGS", style = MaterialTheme.typography.headlineMedium, color = CommandAmber)
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // LEFT: Graphics, Performance & Audio
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGroupCard("PERFORMANCE & GRAPHICS") {
                    Text("Graphics Quality", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GraphicsQuality.entries.forEach { q ->
                            FilterChip(
                                selected = s.graphicsQuality == q,
                                onClick = { viewModel.updateSettings { it.copy(graphicsQuality = q) } },
                                label = { Text(q.displayName, fontSize = 11.sp) }
                            )
                        }
                    }
                    Text("Target Frame Rate", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30, 60).forEach { fps ->
                            FilterChip(
                                selected = s.targetFps == fps,
                                onClick = { viewModel.updateSettings { it.copy(targetFps = fps) } },
                                label = { Text("$fps FPS") }
                            )
                        }
                    }
                    SliderSetting("Resolution Scaling", s.resolutionScale, 0.6f..1.0f, "${(s.resolutionScale * 100).toInt()}%") { v ->
                        viewModel.updateSettings { it.copy(resolutionScale = v) }
                    }
                }

                SettingsGroupCard("AUDIO MIXER") {
                    SliderSetting("Master Volume", s.masterVolume, 0f..1f, "${(s.masterVolume * 100).toInt()}%") { v ->
                        viewModel.updateSettings { it.copy(masterVolume = v) }
                    }
                    SliderSetting("Battlefield SFX", s.sfxVolume, 0f..1f, "${(s.sfxVolume * 100).toInt()}%") { v ->
                        viewModel.updateSettings { it.copy(sfxVolume = v) }
                    }
                    SliderSetting("Interface Audio", s.uiVolume, 0f..1f, "${(s.uiVolume * 100).toInt()}%") { v ->
                        viewModel.updateSettings { it.copy(uiVolume = v) }
                    }
                    SliderSetting("Ambient Music", s.musicVolume, 0f..1f, "${(s.musicVolume * 100).toInt()}%") { v ->
                        viewModel.updateSettings { it.copy(musicVolume = v) }
                    }
                }
            }

            // RIGHT: Touch Controls, Ergonomics, Skin
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGroupCard("TOUCH CONTROLS & ERGONOMICS") {
                    ToggleSetting("Left-Handed Controls", "Moves control groups & command dock for left-thumb play", s.leftHandedMode) { v ->
                        viewModel.updateSettings { it.copy(leftHandedMode = v) }
                    }
                    ToggleSetting("Minimap on Right Side", "Position tactical minimap on bottom-right corner", s.minimapOnRight) { v ->
                        viewModel.updateSettings { it.copy(minimapOnRight = v) }
                    }
                    ToggleSetting("Haptic Feedback", "Subtle vibration on orders, selection, and launches", s.hapticFeedback) { v ->
                        viewModel.updateSettings { it.copy(hapticFeedback = v) }
                    }
                    SliderSetting("Camera Pan Sensitivity", s.cameraSensitivity, 0.5f..2.0f, "%.1fx".format(s.cameraSensitivity)) { v ->
                        viewModel.updateSettings { it.copy(cameraSensitivity = v) }
                    }
                    SliderSetting("Pinch Zoom Sensitivity", s.zoomSensitivity, 0.5f..2.0f, "%.1fx".format(s.zoomSensitivity)) { v ->
                        viewModel.updateSettings { it.copy(zoomSensitivity = v) }
                    }
                    SliderSetting("HUD Scale", s.uiScale, 0.85f..1.25f, "${(s.uiScale * 100).toInt()}%") { v ->
                        viewModel.updateSettings { it.copy(uiScale = v) }
                    }
                }

                SettingsGroupCard("FACTION COLOR SKIN") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlayerSkin.entries.forEach { skin ->
                            val selected = s.playerSkin == skin
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (selected) Color(skin.colorHex).copy(alpha = 0.22f) else CommandDeck)
                                    .border(1.2.dp, if (selected) Color(skin.colorHex) else TacticalBorder, RoundedCornerShape(6.dp))
                                    .clickable { viewModel.updateSettings { it.copy(playerSkin = skin) } }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(Modifier.size(12.dp).clip(CircleShape).background(Color(skin.colorHex)))
                                Text(skin.displayName.split(" ").first(), fontSize = 11.sp, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SaveLoadScreen(
    uiState: GameUiState,
    viewModel: GameViewModel
) {
    BackHandler { viewModel.navigateTo(AppScreen.MAIN_MENU) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CommandVoid)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { viewModel.navigateTo(AppScreen.MAIN_MENU) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Text("SAVED MATCHES", style = MaterialTheme.typography.headlineMedium, color = RadarCyan)
        }
        Spacer(Modifier.height(12.dp))

        if (uiState.saveSlots.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "No saved matches found yet. Start a Skirmish or Challenge and save from the Pause menu.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary
                )
            }
        } else {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                uiState.saveSlots.forEach { slot ->
                    Surface(
                        color = ArmoredSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.2.dp,
                            if (slot.isCorrupted) StatusCritical else TacticalBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (slot.isCorrupted) {
                                        Icon(Icons.Default.Warning, contentDescription = "Corrupted", tint = StatusCritical, modifier = Modifier.size(18.dp))
                                    }
                                    Text(slot.label, style = MaterialTheme.typography.titleMedium, color = if (slot.isCorrupted) StatusCritical else TextPrimary)
                                }
                                val mins = (slot.matchTimeSeconds / 60).toInt()
                                val secs = (slot.matchTimeSeconds % 60).toInt()
                                Text(
                                    "Theatre: ${slot.mapLayout} • Match Time: %02d:%02d • Schema v%d".format(mins, secs, slot.schemaVersion),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = !slot.isCorrupted,
                                    onClick = { viewModel.loadFromSlot(slot.slotId) },
                                    modifier = Modifier.testTag("load_slot_${slot.slotId}")
                                ) { Text("LOAD") }
                                IconButton(onClick = { viewModel.deleteSaveSlot(slot.slotId) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete save", tint = StatusCritical)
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
fun MatchSummaryScreen(
    uiState: GameUiState,
    viewModel: GameViewModel
) {
    BackHandler { viewModel.navigateTo(AppScreen.MAIN_MENU) }
    val world = viewModel.engine?.world
    val isVictory = uiState.matchSummaryWinnerId == 0
    val accent = if (isVictory) StatusHealthy else StatusCritical

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CommandVoid)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Banner
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = accent, modifier = Modifier.size(44.dp))
                Column {
                    Text(
                        text = if (isVictory) "VICTORY ACHIEVED" else "COMMAND DEFEATED",
                        style = MaterialTheme.typography.headlineLarge,
                        color = accent
                    )
                    Text(uiState.matchSummaryReason, style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
                }
            }
            if (uiState.matchSummaryRating.isNotEmpty()) {
                Surface(
                    color = CommandAmber.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.2.dp, CommandAmber)
                ) {
                    Text(
                        uiState.matchSummaryRating,
                        style = MaterialTheme.typography.titleMedium,
                        color = CommandAmber,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Match Statistics Table
        if (world != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 12.dp),
                color = ArmoredSurface,
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TacticalBorder)
            ) {
                Column(
                    modifier = Modifier
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val mins = (world.matchTimeSeconds / 60).toInt()
                    val secs = (world.matchTimeSeconds % 60).toInt()
                    Text(
                        "AFTER-ACTION TELEMETRY • DURATION %02d:%02d • SEED #%d".format(mins, secs, world.config.mapSeed),
                        style = MaterialTheme.typography.labelLarge,
                        color = RadarCyan
                    )

                    // Table Header
                    Row(modifier = Modifier.fillMaxWidth()) {
                        StatCell("COMMANDER", 1.6f, TextSecondary, bold = true)
                        StatCell("CREDITS", 1f, TextSecondary, bold = true)
                        StatCell("PRODUCED", 1f, TextSecondary, bold = true)
                        StatCell("DESTROYED", 1f, TextSecondary, bold = true)
                        StatCell("LOST", 0.8f, TextSecondary, bold = true)
                        StatCell("DAMAGE", 1f, TextSecondary, bold = true)
                        StatCell("PEAK PWR", 1f, TextSecondary, bold = true)
                    }

                    world.factions.forEach { f ->
                        val st = f.stats
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(CommandDeck)
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatCell(f.name, 1.6f, Color(f.colorArgb), bold = true)
                            StatCell(st.creditsEarned.toString(), 1f, CommandAmber)
                            StatCell(st.unitsProduced.toString(), 1f, TextPrimary)
                            StatCell(st.enemyUnitsDestroyed.toString(), 1f, StatusHealthy)
                            StatCell(st.unitsLost.toString(), 0.8f, StatusCritical)
                            StatCell(st.damageDealt.toInt().toString(), 1f, RadarCyan)
                            StatCell(st.peakPowerGenerated.toString(), 1f, TextPrimary)
                        }
                    }
                }
            }
        }

        // Footer Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
        ) {
            OutlinedButton(
                onClick = { viewModel.navigateTo(AppScreen.MAIN_MENU) },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("summary_main_menu_btn")
            ) { Text("MAIN MENU") }
            Button(
                onClick = { viewModel.rematch() },
                colors = ButtonDefaults.buttonColors(containerColor = CommandAmber, contentColor = CommandVoid),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("summary_rematch_btn")
            ) { Text("REMATCH", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.StatCell(
    text: String,
    weight: Float,
    color: Color,
    bold: Boolean = false
) {
    Text(
        text = text,
        fontFamily = if (bold) MaterialTheme.typography.labelMedium.fontFamily else MonoFontFamily,
        fontSize = 12.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        color = color,
        modifier = Modifier.weight(weight)
    )
}

@Composable
private fun SettingsGroupCard(title: String, content: @Composable () -> Unit) {
    Surface(
        color = ArmoredSurface,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, TacticalBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = RadarCyan)
            content()
        }
    }
}

@Composable
private fun SliderSetting(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(valueLabel, fontFamily = MonoFontFamily, fontSize = 12.sp, color = CommandAmber)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}

@Composable
private fun ToggleSetting(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
