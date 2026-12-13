package com.example.game.ui.battle

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.core.BalanceData
import com.example.game.core.BuildingType
import com.example.game.core.ControlGroup
import com.example.game.core.Domain
import com.example.game.persistence.SaveManager
import com.example.game.simulation.BuildingEntity
import com.example.game.simulation.WorldState
import com.example.game.ui.AppScreen
import com.example.game.ui.GameUiState
import com.example.game.ui.GameViewModel
import com.example.game.ui.TacticalMode
import com.example.game.ui.battle.BattlefieldRenderer.renderBattlefield
import com.example.ui.theme.ArmoredSurface
import com.example.ui.theme.CommandAmber
import com.example.ui.theme.CommandDeck
import com.example.ui.theme.CommandVoid
import com.example.ui.theme.MegaUnitColor
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RadarCyan
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusHealthy
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.Tier1Color
import com.example.ui.theme.Tier2Color
import com.example.ui.theme.Tier3Color
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BattlefieldScreen(
    viewModel: GameViewModel,
    uiState: GameUiState
) {
    val engine = viewModel.engine ?: return
    val world = engine.world
    val playerFaction = world.faction(0) ?: return

    BackHandler {
        when {
            uiState.showInMatchSaveModal -> viewModel.openInMatchSaveModal(false)
            uiState.showBuildDrawer -> viewModel.toggleBuildDrawer()
            uiState.tacticalMode != TacticalMode.DEFAULT -> viewModel.clearSelection()
            else -> viewModel.togglePauseMenu()
        }
    }

    var viewportW by remember { mutableFloatStateOf(1280f) }
    var viewportH by remember { mutableFloatStateOf(720f) }
    var boxSelectToggle by remember { mutableStateOf(false) }
    var selectionBoxStart by remember { mutableStateOf<Offset?>(null) }
    var selectionBoxEnd by remember { mutableStateOf<Offset?>(null) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapPos by remember { mutableStateOf(Offset.Zero) }

    val leftHanded = uiState.settings.leftHandedMode
    val minimapRight = uiState.settings.minimapOnRight || leftHanded

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CommandVoid)
    ) {
        // 1. FULL-BLEED INTERACTIVE 2D BATTLEFIELD CANVAS
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("battlefield_canvas")
                .semantics { contentDescription = "Interactive battlefield" }
                .onSizeChanged { size ->
                    viewportW = size.width.toFloat().coerceAtLeast(1f)
                    viewportH = size.height.toFloat().coerceAtLeast(1f)
                }
                .pointerInput(uiState.tacticalMode, uiState.pendingBuildType, boxSelectToggle) {
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        val downTime = System.currentTimeMillis()
                        val startPos = firstDown.position
                        var movedDistance = 0f
                        var isBoxSelecting = boxSelectToggle
                        var twoFingerBoxAnchor: Offset? = null
                        var longPressFired = false

                        if (isBoxSelecting) {
                            selectionBoxStart = startPos
                            selectionBoxEnd = startPos
                        }

                        while (true) {
                            val event = awaitPointerEvent()
                            val activePointers = event.changes.filter { it.pressed }
                            if (activePointers.isEmpty()) break

                            if (activePointers.size >= 2) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val p1 = activePointers[0].position
                                val p2 = activePointers[1].position
                                val pinchDelta = abs(zoomChange - 1f)

                                if (pinchDelta > 0.025f && !isBoxSelecting) {
                                    // Pinch-to-zoom (strategic zoom!)
                                    viewModel.zoomCamera(zoomChange, viewportW, viewportH)
                                    movedDistance += 25f
                                } else {
                                    // Two-finger drag box selection (Land Air Sea Warfare pattern)
                                    if (twoFingerBoxAnchor == null) {
                                        twoFingerBoxAnchor = event.calculateCentroid()
                                        selectionBoxStart = p1
                                        selectionBoxEnd = p2
                                        isBoxSelecting = true
                                    } else {
                                        selectionBoxStart = p1
                                        selectionBoxEnd = p2
                                    }
                                    movedDistance += panChange.getDistance()
                                }
                                activePointers.forEach { it.consume() }
                            } else {
                                val change = activePointers[0]
                                val delta = change.position - change.previousPosition
                                movedDistance += delta.getDistance()

                                if (isBoxSelecting) {
                                    selectionBoxEnd = change.position
                                    change.consume()
                                } else if (uiState.tacticalMode == TacticalMode.PLACE_BUILDING) {
                                    val wPos = viewModel.uiState.value.camera.screenToWorld(change.position, viewportW, viewportH)
                                    viewModel.updatePlacementPreview(wPos)
                                    if (movedDistance > 24f) {
                                        viewModel.panCamera(delta.x, delta.y, viewportW, viewportH)
                                    }
                                    change.consume()
                                } else if (movedDistance > 14f) {
                                    viewModel.panCamera(delta.x, delta.y, viewportW, viewportH)
                                    change.consume()
                                } else if (!longPressFired && System.currentTimeMillis() - downTime > 520L) {
                                    longPressFired = true
                                    val wPos = viewModel.uiState.value.camera.screenToWorld(change.position, viewportW, viewportH)
                                    viewModel.onBattlefieldLongPress(wPos)
                                }
                            }
                        }

                        // Gesture release handling
                        if (isBoxSelecting && selectionBoxStart != null && selectionBoxEnd != null) {
                            val cam = viewModel.uiState.value.camera
                            val w1 = cam.screenToWorld(selectionBoxStart!!, viewportW, viewportH)
                            val w2 = cam.screenToWorld(selectionBoxEnd!!, viewportW, viewportH)
                            viewModel.selectUnitsInWorldRect(
                                minOf(w1.x, w2.x), minOf(w1.y, w2.y),
                                maxOf(w1.x, w2.x), maxOf(w1.y, w2.y)
                            )
                            selectionBoxStart = null
                            selectionBoxEnd = null
                            boxSelectToggle = false
                        } else if (movedDistance < 18f && !longPressFired) {
                            val now = System.currentTimeMillis()
                            val cam = viewModel.uiState.value.camera
                            val worldPos = cam.screenToWorld(startPos, viewportW, viewportH)
                            if (now - lastTapTimeMs < 320L && (startPos - lastTapPos).getDistance() < 64f) {
                                viewModel.onBattlefieldDoubleTap(worldPos, viewportW, viewportH)
                                lastTapTimeMs = 0L
                            } else {
                                viewModel.onBattlefieldTap(worldPos)
                                lastTapTimeMs = now
                                lastTapPos = startPos
                            }
                        }
                    }
                }
        ) {
            // Read renderTick so Compose invalidates every simulation frame
            val tick = uiState.renderTick
            if (tick >= 0L) {
                renderBattlefield(
                    world = world,
                    camera = uiState.camera,
                    selectedUnitIds = uiState.selectedUnitIds,
                    selectedBuildingId = uiState.selectedBuildingId,
                    placingBuildingType = uiState.pendingBuildType,
                    placementPreviewWorld = uiState.placementPreviewWorld,
                    placementValid = uiState.placementValid,
                    selectionBoxStart = selectionBoxStart,
                    selectionBoxEnd = selectionBoxEnd,
                    graphicsQuality = uiState.settings.graphicsQuality
                )
            }
        }

        // 2. SAFE-AREA HUD OVERLAY
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            // TOP TELEMETRY BAR
            TopTelemetryBar(
                world = world,
                credits = playerFaction.credits.toInt(),
                powerGen = playerFaction.powerGenerated,
                powerCons = playerFaction.powerConsumed,
                techTier = playerFaction.maxUnlockedTier,
                hasRareOre = playerFaction.hasRareOreMine,
                unitCount = world.units.count { it.factionId == 0 && it.isAlive },
                unitCap = world.config.unitCapPerFaction,
                isPaused = world.isPaused,
                speedMultiplier = world.speedMultiplier,
                isStrategicZoom = uiState.camera.isStrategicZoom,
                onTogglePause = { viewModel.togglePauseSimulation() },
                onToggleSpeed = { viewModel.toggleSpeed() },
                onOpenMenu = { viewModel.togglePauseMenu() },
                modifier = Modifier.align(Alignment.TopCenter)
            )

            // CHALLENGE / TUTORIAL OBJECTIVE & PAUSE / NOTICE BANNER
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (world.isPaused && !uiState.showPauseMenu) {
                    TacticalBanner(
                        text = "SIMULATION PAUSED — ORDERS ENABLED",
                        accent = CommandAmber
                    )
                }
                uiState.objectiveProgress?.let { obj ->
                    TacticalBanner(text = obj.text, accent = RadarCyan)
                }
                uiState.tacticalNotice?.let { notice ->
                    TacticalBanner(text = notice, accent = StatusWarning)
                }
            }

            // AUTO CONTROL GROUPS RAIL (Right edge by default; Left edge in Left-Handed mode)
            ControlGroupsRail(
                world = world,
                boxSelectActive = boxSelectToggle,
                hasSelection = uiState.selectedUnitIds.isNotEmpty() || uiState.selectedBuildingId != null,
                onSelectGroup = { viewModel.selectControlGroup(it) },
                onAssignCustom = { viewModel.assignCustomControlGroup() },
                onToggleBoxSelect = { boxSelectToggle = !boxSelectToggle },
                onClearSelection = { viewModel.clearSelection() },
                modifier = Modifier.align(if (leftHanded) Alignment.CenterStart else Alignment.CenterEnd)
            )

            // BOTTOM HUD ROW (Minimap + Context-Sensitive Production / Orders Panel)
            val selectedBuilding = uiState.selectedBuildingId?.let { id ->
                world.buildings.firstOrNull { it.id == id && it.isAlive }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val minimapBlock: @Composable () -> Unit = {
                    MinimapCanvas(
                        world = world,
                        camera = uiState.camera,
                        viewportWidth = viewportW,
                        viewportHeight = viewportH,
                        hasUnitsSelected = uiState.selectedUnitIds.isNotEmpty(),
                        renderTick = uiState.renderTick,
                        onJumpCamera = { wx, wy -> viewModel.jumpCameraToWorld(wx, wy, viewportW, viewportH) },
                        onMinimapOrder = { wx, wy -> viewModel.issueMinimapOrder(wx, wy) }
                    )
                }

                val commandDockBlock: @Composable () -> Unit = {
                    BottomCommandDock(
                        world = world,
                        uiState = uiState,
                        selectedBuilding = selectedBuilding,
                        viewModel = viewModel,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!minimapRight) {
                    minimapBlock()
                    Spacer(Modifier.width(8.dp))
                    commandDockBlock()
                } else {
                    commandDockBlock()
                    Spacer(Modifier.width(8.dp))
                    minimapBlock()
                }
            }

            // BUILDING CONSTRUCTION DRAWER (Floating above bottom command dock)
            if (uiState.showBuildDrawer) {
                BuildStructureDrawer(
                    techTier = playerFaction.maxUnlockedTier,
                    credits = playerFaction.credits.toInt(),
                    groundOnly = world.config.groundOnly,
                    superweaponsEnabled = world.config.superweaponsEnabled,
                    onSelectBuilding = { viewModel.startBuildingPlacement(it) },
                    onClose = { viewModel.toggleBuildDrawer() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 86.dp)
                )
            }
        }

        // 3. PAUSE MENU & IN-MATCH SAVE/LOAD OVERLAYS
        if (uiState.showPauseMenu) {
            PauseMenuOverlay(
                uiState = uiState,
                viewModel = viewModel
            )
        }
    }
}

@Composable
private fun TopTelemetryBar(
    world: WorldState,
    credits: Int,
    powerGen: Int,
    powerCons: Int,
    techTier: Int,
    hasRareOre: Boolean,
    unitCount: Int,
    unitCap: Int,
    isPaused: Boolean,
    speedMultiplier: Int,
    isStrategicZoom: Boolean,
    onTogglePause: () -> Unit,
    onToggleSpeed: () -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val powerLow = powerCons > powerGen
    val powerColor = if (powerLow) StatusCritical else StatusHealthy
    val mins = (world.matchTimeSeconds / 60f).toInt()
    val secs = (world.matchTimeSeconds % 60f).toInt()
    val timeText = "%02d:%02d".format(mins, secs)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = CommandDeck.copy(alpha = 0.90f),
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, TacticalBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Resources & Tier
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TelemetryChip("CR", credits.toString(), CommandAmber)
                TelemetryChip("PWR", "$powerGen/$powerCons", powerColor)
                TelemetryChip("TIER", "T$techTier", when (techTier) { 1 -> Tier1Color; 2 -> Tier2Color; else -> Tier3Color })
                TelemetryChip("UNITS", "$unitCount/$unitCap", TextPrimary)
                if (hasRareOre) {
                    TelemetryChip("ORE", "LINKED", MegaUnitColor)
                }
                if (isStrategicZoom) {
                    TelemetryChip("VIEW", "STRAT", RadarCyan)
                }
            }

            // Right: Timer, Pause, Speed 1x/2x, Menu
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = timeText,
                    fontFamily = MonoFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary
                )
                HudIconPill(
                    tag = "hud_pause_btn",
                    label = if (isPaused) "PLAY" else "PAUSE",
                    icon = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                    active = isPaused,
                    activeColor = CommandAmber,
                    onClick = onTogglePause
                )
                HudIconPill(
                    tag = "hud_speed_btn",
                    label = "${speedMultiplier}X",
                    icon = Icons.Default.FastForward,
                    active = speedMultiplier == 2,
                    activeColor = RadarCyan,
                    onClick = onToggleSpeed
                )
                HudIconPill(
                    tag = "hud_menu_btn",
                    label = "MENU",
                    icon = Icons.Default.Menu,
                    active = false,
                    activeColor = CommandAmber,
                    onClick = onOpenMenu
                )
            }
        }
    }
}

@Composable
private fun TelemetryChip(label: String, value: String, valueColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

@Composable
private fun HudIconPill(
    tag: String,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .testTag(tag)
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) activeColor.copy(alpha = 0.22f) else ArmoredSurface)
            .border(1.dp, if (active) activeColor else TacticalBorder, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = if (active) activeColor else TextPrimary, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) activeColor else TextPrimary)
    }
}

@Composable
private fun TacticalBanner(text: String, accent: Color) {
    Surface(
        color = CommandDeck.copy(alpha = 0.92f),
        shape = RoundedCornerShape(6.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ControlGroupsRail(
    world: WorldState,
    boxSelectActive: Boolean,
    hasSelection: Boolean,
    onSelectGroup: (ControlGroup) -> Unit,
    onAssignCustom: () -> Unit,
    onToggleBoxSelect: () -> Unit,
    onClearSelection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val landCount = world.units.count { it.factionId == 0 && it.isAlive && it.def.domain != Domain.AIR && !it.def.isBuilder }
    val airCount = world.units.count { it.factionId == 0 && it.isAlive && it.def.domain == Domain.AIR }
    val builderCount = world.units.count { it.factionId == 0 && it.isAlive && it.def.isBuilder }
    val customCount = world.units.count { it.factionId == 0 && it.isAlive && it.customGroupAssigned }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GroupShortcutButton("LAND", landCount, RadarCyan, "group_land_btn", onClick = { onSelectGroup(ControlGroup.LAND) })
        GroupShortcutButton("AIR", airCount, Tier2Color, "group_air_btn", onClick = { onSelectGroup(ControlGroup.AIR) })
        GroupShortcutButton("BLD", builderCount, CommandAmber, "group_builder_btn", onClick = { onSelectGroup(ControlGroup.BUILDER) })
        GroupShortcutButton(
            label = "GRP",
            count = customCount,
            accent = MegaUnitColor,
            tag = "group_custom_btn",
            onClick = { onSelectGroup(ControlGroup.CUSTOM) },
            onLongClick = onAssignCustom
        )
        // One-thumb Box Select toggle (complements 2-finger drag box selection)
        Box(
            modifier = Modifier
                .size(48.dp)
                .testTag("box_select_toggle_btn")
                .clip(RoundedCornerShape(8.dp))
                .background(if (boxSelectActive) RadarCyan.copy(alpha = 0.3f) else CommandDeck.copy(alpha = 0.88f))
                .border(1.2.dp, if (boxSelectActive) RadarCyan else TacticalBorder, RoundedCornerShape(8.dp))
                .clickable(onClick = onToggleBoxSelect),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.SelectAll, contentDescription = "Box Select", tint = if (boxSelectActive) RadarCyan else TextPrimary, modifier = Modifier.size(18.dp))
                Text("BOX", fontSize = 9.sp, fontFamily = MonoFontFamily, color = if (boxSelectActive) RadarCyan else TextSecondary)
            }
        }
        if (hasSelection) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("clear_selection_btn")
                    .clip(RoundedCornerShape(8.dp))
                    .background(StatusCritical.copy(alpha = 0.2f))
                    .border(1.2.dp, StatusCritical, RoundedCornerShape(8.dp))
                    .clickable(onClick = onClearSelection),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, contentDescription = "Clear selection", tint = StatusCritical, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupShortcutButton(
    label: String,
    count: Int,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .testTag(tag)
            .clip(RoundedCornerShape(8.dp))
            .background(CommandDeck.copy(alpha = 0.9f))
            .border(1.2.dp, if (count > 0) accent else TacticalBorder, RoundedCornerShape(8.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = if (count > 0) accent else TextSecondary, fontWeight = FontWeight.Bold)
            Text(count.toString(), fontFamily = MonoFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        }
    }
}

@Composable
private fun BottomCommandDock(
    world: WorldState,
    uiState: GameUiState,
    selectedBuilding: BuildingEntity?,
    viewModel: GameViewModel,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.height(78.dp),
        color = CommandDeck.copy(alpha = 0.92f),
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(1.2.dp, TacticalBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Permanent BUILD button within thumb reach
            Box(
                modifier = Modifier
                    .size(width = 64.dp, height = 62.dp)
                    .testTag("build_drawer_btn")
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (uiState.showBuildDrawer || uiState.tacticalMode == TacticalMode.PLACE_BUILDING) CommandAmber else ArmoredSurface)
                    .border(1.2.dp, CommandAmber, RoundedCornerShape(8.dp))
                    .clickable { viewModel.toggleBuildDrawer() },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Build,
                        contentDescription = "Build Structures",
                        tint = if (uiState.showBuildDrawer || uiState.tacticalMode == TacticalMode.PLACE_BUILDING) CommandVoid else CommandAmber,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        "BUILD",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (uiState.showBuildDrawer || uiState.tacticalMode == TacticalMode.PLACE_BUILDING) CommandVoid else CommandAmber
                    )
                }
            }

            // Context Panel: Building Production OR Unit Orders OR Idle Hint
            when {
                selectedBuilding != null -> {
                    SelectedBuildingPanel(
                        world = world,
                        building = selectedBuilding,
                        viewModel = viewModel,
                        modifier = Modifier.weight(1f)
                    )
                }
                uiState.selectedUnitIds.isNotEmpty() -> {
                    SelectedUnitsCommandPanel(
                        count = uiState.selectedUnitIds.size,
                        mode = uiState.tacticalMode,
                        viewModel = viewModel,
                        modifier = Modifier.weight(1f)
                    )
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (uiState.tacticalMode == TacticalMode.PLACE_BUILDING && uiState.pendingBuildType != null)
                                "TAP BATTLEFIELD TO PLACE ${uiState.pendingBuildType.displayName.uppercase()}"
                            else "TAP UNIT, FACTORY, OR RIGHT-EDGE GROUP TO COMMAND",
                            style = MaterialTheme.typography.labelMedium,
                            color = CommandAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Double-tap unit = same type • Two-finger drag = box select • Pinch = strategic zoom",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedUnitsCommandPanel(
    count: Int,
    mode: TacticalMode,
    viewModel: GameViewModel,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxHeight(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(modifier = Modifier.width(68.dp)) {
            Text("$count UNITS", style = MaterialTheme.typography.labelLarge, color = RadarCyan)
            Text("SELECTED", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                CommandActionChip(
                    tag = "cmd_attack_move",
                    label = "A-MOVE",
                    icon = Icons.Default.GpsFixed,
                    active = mode == TacticalMode.ATTACK_MOVE,
                    accent = StatusCritical,
                    onClick = { viewModel.toggleAttackMoveMode() }
                )
            }
            item {
                CommandActionChip(
                    tag = "cmd_patrol",
                    label = "PATROL",
                    icon = Icons.Default.Flag,
                    active = mode == TacticalMode.PATROL,
                    accent = RadarCyan,
                    onClick = { viewModel.togglePatrolMode() }
                )
            }
            item {
                CommandActionChip(
                    tag = "cmd_hold",
                    label = "HOLD",
                    icon = Icons.Default.Shield,
                    active = false,
                    accent = CommandAmber,
                    onClick = { viewModel.commandHold() }
                )
            }
            item {
                CommandActionChip(
                    tag = "cmd_stop",
                    label = "STOP",
                    icon = Icons.Default.Stop,
                    active = false,
                    accent = TextSecondary,
                    onClick = { viewModel.commandStop() }
                )
            }
            item {
                CommandActionChip(
                    tag = "cmd_retreat",
                    label = "RETREAT",
                    icon = Icons.Default.FastForward,
                    active = false,
                    accent = StatusHealthy,
                    onClick = { viewModel.commandRetreat() }
                )
            }
        }
    }
}

@Composable
private fun SelectedBuildingPanel(
    world: WorldState,
    building: BuildingEntity,
    viewModel: GameViewModel,
    modifier: Modifier = Modifier
) {
    val def = building.def
    val nextTier = building.tier + 1
    val canUpgrade = building.isConstructed && building.upgradingToTier == 0 &&
        nextTier <= def.canUpgradeToTier && nextTier <= world.config.maxTechTier
    val upgradeCost = if (nextTier == 2) def.tier2UpgradeCost else def.tier3UpgradeCost

    val producibleUnits = if (building.isConstructed) {
        BalanceData.unitsForFactory(building.type, building.tier, world.config.groundOnly, world.config.maxTechTier)
    } else emptyList()

    Row(
        modifier = modifier.fillMaxHeight(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Building Info & Actions
        Column(modifier = Modifier.width(106.dp)) {
            Text(
                text = "${building.type.shortCode} T${building.tier}",
                style = MaterialTheme.typography.labelLarge,
                color = CommandAmber,
                maxLines = 1
            )
            Text(
                text = if (!building.isConstructed) "BUILD ${(building.buildProgress * 100).toInt()}%"
                else if (building.upgradingToTier > 0) "UPG ${(building.upgradeProgress * 100).toInt()}%"
                else "HP ${building.hp.toInt()}/${building.maxHp.toInt()}",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }

        // Missile Silo launch control
        if (building.type == BuildingType.MISSILE_SILO && building.isConstructed) {
            val ready = building.missileCharge >= 1f
            Button(
                onClick = { viewModel.activateNukeTargetMode() },
                enabled = ready,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (ready) StatusCritical else ArmoredSurface
                ),
                modifier = Modifier.testTag("launch_missile_btn")
            ) {
                Icon(Icons.Default.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (ready) "LAUNCH WARHEAD" else "CHARGING ${(building.missileCharge * 100).toInt()}%")
            }
        } else {
            // Scrollable unit production + Upgrade + Rally + Queue cancel chips
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canUpgrade) {
                    item {
                        CommandActionChip(
                            tag = "upgrade_factory_btn",
                            label = "T$nextTier (${upgradeCost})",
                            icon = Icons.Default.Upgrade,
                            active = true,
                            accent = CommandAmber,
                            onClick = { viewModel.upgradeSelectedFactory() }
                        )
                    }
                }
                if (building.type == BuildingType.LAND_FACTORY || building.type == BuildingType.AIR_FACTORY || building.type == BuildingType.HQ) {
                    item {
                        CommandActionChip(
                            tag = "set_rally_btn",
                            label = "RALLY",
                            icon = Icons.Default.Flag,
                            active = false,
                            accent = RadarCyan,
                            onClick = { viewModel.activateRallyMode() }
                        )
                    }
                }
                items(producibleUnits) { uDef ->
                    val tierColor = when (uDef.type.tier) {
                        1 -> Tier1Color
                        2 -> Tier2Color
                        else -> if (uDef.requiresRareOre) MegaUnitColor else Tier3Color
                    }
                    val queuedCount = building.productionQueue.count { it.unitType == uDef.type }
                    Column(
                        modifier = Modifier
                            .size(width = 74.dp, height = 58.dp)
                            .testTag("produce_${uDef.type.name.lowercase()}")
                            .clip(RoundedCornerShape(6.dp))
                            .background(ArmoredSurface)
                            .border(1.2.dp, tierColor, RoundedCornerShape(6.dp))
                            .clickable { viewModel.queueUnit(uDef.type) }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (queuedCount > 0) "${uDef.type.shortCode} ($queuedCount)" else uDef.type.shortCode,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = tierColor,
                            maxLines = 1
                        )
                        Text(
                            text = uDef.type.displayName.split(" ").last(),
                            fontSize = 9.sp,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${uDef.creditCost} CR",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            color = CommandAmber
                        )
                    }
                }
                // Queued items (tap to cancel with 80% refund)
                itemsIndexed(building.productionQueue) { idx, item ->
                    Column(
                        modifier = Modifier
                            .size(width = 58.dp, height = 54.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(StatusCritical.copy(alpha = 0.16f))
                            .border(1.dp, StatusCritical.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                            .clickable { viewModel.cancelQueueItem(idx) }
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("× ${item.unitType.shortCode}", fontSize = 9.sp, fontFamily = MonoFontFamily, color = TextPrimary)
                        Text("${item.remainingTime.toInt()}s", fontSize = 10.sp, fontFamily = MonoFontFamily, color = CommandAmber)
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandActionChip(
    tag: String,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .size(width = 64.dp, height = 56.dp)
            .testTag(tag)
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) accent.copy(alpha = 0.25f) else ArmoredSurface)
            .border(1.2.dp, if (active) accent else TacticalBorder, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (active) accent else TextPrimary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 9.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold, color = if (active) accent else TextPrimary, maxLines = 1)
    }
}

@Composable
private fun BuildStructureDrawer(
    techTier: Int,
    credits: Int,
    groundOnly: Boolean,
    superweaponsEnabled: Boolean,
    onSelectBuilding: (BuildingType) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Allow building Tier 1 + Air Factory + Rare Ore Mine + any unlocked Tier 2/3 structure
    val allDefs = BalanceData.buildings.values.filter { def ->
        def.type != BuildingType.HQ &&
            (!groundOnly || def.type != BuildingType.AIR_FACTORY) &&
            (superweaponsEnabled || def.type != BuildingType.MISSILE_SILO)
    }.sortedWith(compareBy({ it.type.tier }, { it.isDefense }, { it.creditCost }))

    Surface(
        modifier = modifier
            .fillMaxWidth(0.76f)
            .height(205.dp),
        color = CommandDeck.copy(alpha = 0.96f),
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, CommandAmber)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("CONSTRUCT STRUCTURE (ENGINEER AUTO-DISPATCH)", style = MaterialTheme.typography.titleSmall, color = CommandAmber)
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Close build menu",
                    tint = TextSecondary,
                    modifier = Modifier
                        .size(28.dp)
                        .clickable(onClick = onClose)
                )
            }
            Spacer(Modifier.height(6.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 128.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(allDefs) { bDef ->
                    val unlocked = bDef.type.tier <= techTier || bDef.type == BuildingType.AIR_FACTORY || bDef.type == BuildingType.RARE_ORE_MINE
                    val affordable = credits >= bDef.creditCost
                    val tierColor = when (bDef.type.tier) { 1 -> Tier1Color; 2 -> Tier2Color; else -> Tier3Color }

                    Column(
                        modifier = Modifier
                            .testTag("build_${bDef.type.name.lowercase()}")
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (unlocked) ArmoredSurface else CommandVoid.copy(alpha = 0.7f))
                            .border(1.dp, if (unlocked && affordable) tierColor else TacticalBorder, RoundedCornerShape(6.dp))
                            .clickable(enabled = unlocked) { onSelectBuilding(bDef.type) }
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(bDef.type.displayName, style = MaterialTheme.typography.labelMedium, color = if (unlocked) TextPrimary else TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("T${bDef.type.tier}", style = MaterialTheme.typography.labelSmall, color = tierColor)
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${bDef.creditCost} CR", fontFamily = MonoFontFamily, fontSize = 10.sp, color = if (affordable) CommandAmber else StatusCritical)
                            val pStr = if (bDef.powerDelta >= 0) "+${bDef.powerDelta} PWR" else "${bDef.powerDelta} PWR"
                            Text(pStr, fontFamily = MonoFontFamily, fontSize = 10.sp, color = if (bDef.powerDelta >= 0) StatusHealthy else TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PauseMenuOverlay(
    uiState: GameUiState,
    viewModel: GameViewModel
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBB05080D))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.width(380.dp),
            color = CommandDeck,
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, CommandAmber)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (uiState.showInMatchSaveModal) "SAVE / LOAD MATCH" else "COMMAND PAUSED",
                    style = MaterialTheme.typography.headlineMedium,
                    color = CommandAmber
                )

                if (uiState.showInMatchSaveModal) {
                    SaveManager.MANUAL_SLOTS.forEachIndexed { idx, slotId ->
                        val meta = uiState.saveSlots.firstOrNull { it.slotId == slotId }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(ArmoredSurface)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Slot ${idx + 1}", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                Text(
                                    text = meta?.let { "${it.mapLayout} • ${(it.matchTimeSeconds / 60).toInt()}m" } ?: "Empty Slot",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    onClick = { viewModel.saveToSlot(slotId, "Slot ${idx + 1}") },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("save_$slotId")
                                ) { Text("SAVE", fontSize = 11.sp) }
                                if (meta != null && !meta.isCorrupted) {
                                    OutlinedButton(
                                        onClick = { viewModel.loadFromSlot(slotId) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) { Text("LOAD", fontSize = 11.sp) }
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { viewModel.openInMatchSaveModal(false) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("BACK TO PAUSE MENU") }
                } else {
                    Button(
                        onClick = { viewModel.togglePauseMenu() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pause_resume_btn")
                    ) { Text("RESUME COMMAND") }
                    OutlinedButton(
                        onClick = { viewModel.openInMatchSaveModal(true) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pause_save_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("SAVE / LOAD MATCH")
                    }
                    OutlinedButton(
                        onClick = { viewModel.navigateTo(AppScreen.SETTINGS) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("SETTINGS") }
                    OutlinedButton(
                        onClick = { viewModel.surrenderMatch() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusCritical)
                    ) { Text("SURRENDER & VIEW STATS") }
                    OutlinedButton(
                        onClick = { viewModel.navigateTo(AppScreen.MAIN_MENU) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("EXIT TO MAIN MENU") }
                }
            }
        }
    }
}
