package com.example.game.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.core.AiDifficulty
import com.example.game.core.MapLayout
import com.example.game.core.VictoryCondition
import com.example.game.missions.ChallengeCatalog
import com.example.game.persistence.SaveManager
import com.example.game.ui.AppScreen
import com.example.game.ui.GameUiState
import com.example.game.ui.GameViewModel
import com.example.ui.theme.ArmoredSurface
import com.example.ui.theme.CommandAmber
import com.example.ui.theme.CommandDeck
import com.example.ui.theme.CommandVoid
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RadarCyan
import com.example.ui.theme.StatusHealthy
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.random.Random

@Composable
fun SplashScreen(onSkip: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF162436), CommandVoid),
                    radius = 900f
                )
            )
            .clickable(onClick = onSkip),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            drawCircle(color = RadarCyan.copy(alpha = 0.08f), radius = 260f, center = c, style = Stroke(2f))
            drawCircle(color = CommandAmber.copy(alpha = 0.12f), radius = 170f, center = c, style = Stroke(2f))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Shield, contentDescription = null, tint = CommandAmber, modifier = Modifier.size(64.dp))
            Spacer(Modifier.height(12.dp))
            Text("PRIVATE COMMAND", style = MaterialTheme.typography.displayLarge, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                "PROJECT BASTION • ALPHA v0.001 • OFFLINE TACTICAL RTS",
                style = MaterialTheme.typography.labelMedium,
                color = RadarCyan
            )
        }
    }
}

@Composable
fun MainMenuScreen(
    uiState: GameUiState,
    viewModel: GameViewModel
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(listOf(Color(0xFF0C141F), CommandVoid, Color(0xFF0F1A24)))
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        // Subtle tactical radar background lines
        Canvas(modifier = Modifier.fillMaxSize()) {
            val origin = Offset(size.width * 0.25f, size.height * 0.52f)
            for (r in listOf(140f, 240f, 340f)) {
                drawCircle(color = RadarCyan.copy(alpha = 0.06f), radius = r, center = origin, style = Stroke(1.5f))
            }
            drawLine(RadarCyan.copy(alpha = 0.06f), Offset(0f, origin.y), Offset(size.width, origin.y), 1f)
            drawLine(RadarCyan.copy(alpha = 0.06f), Offset(origin.x, 0f), Offset(origin.x, size.height), 1f)
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // LEFT COMMAND BRIEFING PANEL
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(CommandAmber.copy(alpha = 0.16f))
                                .border(1.dp, CommandAmber, RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("ALPHA v0.001", fontFamily = MonoFontFamily, fontSize = 11.sp, color = CommandAmber)
                        }
                        Text("PROJECT BASTION", style = MaterialTheme.typography.labelMedium, color = RadarCyan)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("PRIVATE\nCOMMAND", style = MaterialTheme.typography.displayLarge, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Offline-first 2D military real-time strategy built for touch. Build your base, master 17 combat units across 3 tech tiers, and outmaneuver fair AI commanders.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                }

                // Operational readiness telemetry strip
                Surface(
                    color = CommandDeck.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, TacticalBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ReadinessMetric("CHALLENGES", "${uiState.completedChallenges.size}/12", CommandAmber)
                        ReadinessMetric("ROSTER", "17 UNITS", RadarCyan)
                        ReadinessMetric("DEFENSES", "5 TYPES", StatusHealthy)
                        ReadinessMetric("MODE", "OFFLINE", TextPrimary)
                    }
                }
            }

            // RIGHT ACTION STACK
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (uiState.hasRecoverySave) {
                    MainMenuActionCard(
                        tag = "menu_resume_autosave",
                        title = "RESUME AUTO-SAVE",
                        subtitle = "Return immediately to your last active battlefield",
                        icon = Icons.Default.PlayArrow,
                        accent = StatusHealthy,
                        primary = true,
                        onClick = { viewModel.loadFromSlot(SaveManager.RECOVERY_SLOT_ID) }
                    )
                }

                MainMenuActionCard(
                    tag = "menu_skirmish_btn",
                    title = "SKIRMISH",
                    subtitle = "1v1 to 1v3 AI • 4 map layouts • 4 victory rules",
                    icon = Icons.Default.PlayArrow,
                    accent = CommandAmber,
                    primary = !uiState.hasRecoverySave,
                    onClick = { viewModel.navigateTo(AppScreen.SKIRMISH_SETUP) }
                )

                MainMenuActionCard(
                    tag = "menu_challenges_btn",
                    title = "CHALLENGES (${uiState.completedChallenges.size}/12)",
                    subtitle = "Hand-crafted tactical missions from Economy to Colossus",
                    icon = Icons.Default.MilitaryTech,
                    accent = RadarCyan,
                    primary = false,
                    onClick = { viewModel.navigateTo(AppScreen.CHALLENGES) }
                )

                MainMenuActionCard(
                    tag = "menu_tutorial_btn",
                    title = "INTERACTIVE TUTORIAL",
                    subtitle = "Learn base building, factories, and touch orders live",
                    icon = Icons.Default.School,
                    accent = StatusHealthy,
                    primary = false,
                    onClick = { viewModel.startTutorial() }
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.navigateTo(AppScreen.SAVE_LOAD) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("menu_load_btn"),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("LOAD MATCH")
                    }
                    OutlinedButton(
                        onClick = { viewModel.navigateTo(AppScreen.SETTINGS) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("menu_settings_btn"),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("SETTINGS")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadinessMetric(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, fontFamily = MonoFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun MainMenuActionCard(
    tag: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    primary: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = if (primary) accent.copy(alpha = 0.16f) else ArmoredSurface,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.4.dp, if (primary) accent else TacticalBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = if (primary) accent else TextPrimary, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun SkirmishSetupScreen(
    uiState: GameUiState,
    viewModel: GameViewModel
) {
    BackHandler { viewModel.navigateTo(AppScreen.MAIN_MENU) }
    val cfg = uiState.skirmishConfig

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CommandVoid)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.navigateTo(AppScreen.MAIN_MENU) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text("SKIRMISH DEPLOYMENT", style = MaterialTheme.typography.headlineMedium, color = CommandAmber)
            }
            Button(
                onClick = { viewModel.startSkirmish() },
                colors = ButtonDefaults.buttonColors(containerColor = CommandAmber, contentColor = CommandVoid),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("deploy_skirmish_btn")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("DEPLOY FORCES", fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // LEFT COLUMN: Map Layout, Seed, Victory Condition
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionLabel("BATTLEFIELD THEATRE")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MapLayout.entries.forEach { layout ->
                        val selected = cfg.mapLayout == layout
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { viewModel.updateSkirmishConfig { it.copy(mapLayout = layout) } },
                            color = if (selected) RadarCyan.copy(alpha = 0.2f) else ArmoredSurface,
                            border = androidx.compose.foundation.BorderStroke(1.2.dp, if (selected) RadarCyan else TacticalBorder)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(layout.displayName, style = MaterialTheme.typography.labelMedium, color = if (selected) RadarCyan else TextPrimary, fontWeight = FontWeight.Bold)
                                Text(layout.subtitle, fontSize = 10.sp, color = TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                // Deterministic Seed Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ArmoredSurface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("DETERMINISTIC MAP SEED", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text("#${cfg.mapSeed}", fontFamily = MonoFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CommandAmber)
                    }
                    OutlinedButton(
                        onClick = {
                            val nextSeed = Random.nextLong(10000L, 999999L)
                            viewModel.updateSkirmishConfig { it.copy(mapSeed = nextSeed) }
                        }
                    ) {
                        Icon(Icons.Default.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("RANDOMIZE")
                    }
                }

                SectionLabel("VICTORY CONDITION")
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    VictoryCondition.entries.forEach { vc ->
                        val selected = cfg.victoryCondition == vc
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) CommandAmber.copy(alpha = 0.16f) else ArmoredSurface)
                                .border(1.dp, if (selected) CommandAmber else TacticalBorder, RoundedCornerShape(8.dp))
                                .clickable { viewModel.updateSkirmishConfig { it.copy(victoryCondition = vc) } }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(vc.displayName, style = MaterialTheme.typography.labelLarge, color = if (selected) CommandAmber else TextPrimary)
                                Text(vc.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }

            // RIGHT COLUMN: AI Opponents, Difficulty, Resources, Tech & Rules
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionLabel("AI OPPONENTS (FAIR RULES, NO CHEATING)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3).forEach { count ->
                        FilterChip(
                            selected = cfg.aiCount == count,
                            onClick = { viewModel.updateSkirmishConfig { it.copy(aiCount = count) } },
                            label = { Text("1 vs $count AI") }
                        )
                    }
                }

                SectionLabel("AI COMMAND DIFFICULTY")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiDifficulty.entries.forEach { diff ->
                        FilterChip(
                            selected = cfg.aiDifficulty == diff,
                            onClick = { viewModel.updateSkirmishConfig { it.copy(aiDifficulty = diff) } },
                            label = { Text(diff.displayName) }
                        )
                    }
                }

                SectionLabel("STARTING CREDITS")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(800, 1200, 2000, 3500).forEach { cr ->
                        FilterChip(
                            selected = cfg.startingCredits == cr,
                            onClick = { viewModel.updateSkirmishConfig { it.copy(startingCredits = cr) } },
                            label = { Text("$cr CR") }
                        )
                    }
                }

                SectionLabel("MAXIMUM TECH TIER")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3).forEach { tier ->
                        FilterChip(
                            selected = cfg.maxTechTier == tier,
                            onClick = { viewModel.updateSkirmishConfig { it.copy(maxTechTier = tier) } },
                            label = { Text("Tier $tier") }
                        )
                    }
                }

                SectionLabel("MATCH MODIFIERS")
                Surface(
                    color = ArmoredSurface,
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, TacticalBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        RuleToggleRow(
                            title = "Ground-Only Warfare",
                            subtitle = "Disable Air Factory & aircraft units",
                            checked = cfg.groundOnly,
                            onCheckedChange = { v -> viewModel.updateSkirmishConfig { it.copy(groundOnly = v) } }
                        )
                        RuleToggleRow(
                            title = "Superweapons (Missile Silo)",
                            subtitle = "Allow Tier 3 tactical ballistic missiles",
                            checked = cfg.superweaponsEnabled,
                            onCheckedChange = { v -> viewModel.updateSkirmishConfig { it.copy(superweaponsEnabled = v) } }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChallengeSelectScreen(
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.navigateTo(AppScreen.MAIN_MENU) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text("TACTICAL CHALLENGES (12 MISSIONS)", style = MaterialTheme.typography.headlineMedium, color = RadarCyan)
            }
            Text(
                "${uiState.completedChallenges.size} / 12 COMPLETED",
                fontFamily = MonoFontFamily,
                fontSize = 13.sp,
                color = CommandAmber
            )
        }
        Spacer(Modifier.height(10.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 240.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(ChallengeCatalog.allChallenges) { challenge ->
                val done = uiState.completedChallenges.contains(challenge.id)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("challenge_card_${challenge.id}")
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { viewModel.startChallenge(challenge.id) },
                    color = ArmoredSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.2.dp, if (done) StatusHealthy else TacticalBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(challenge.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                            if (done) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Completed", tint = StatusHealthy, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(
                            "${challenge.concept.uppercase()} • ${challenge.mapLayout.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RadarCyan
                        )
                        Text(challenge.briefing, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(2.dp))
                        Text("GOAL: ${challenge.objectiveSummary}", fontSize = 10.sp, color = CommandAmber, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = RadarCyan)
}

@Composable
private fun RuleToggleRow(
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
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
