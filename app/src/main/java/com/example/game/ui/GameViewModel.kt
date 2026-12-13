package com.example.game.ui

import android.app.Application
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.ai.FairAiController
import com.example.game.audio.AudioEngine
import com.example.game.core.BalanceData
import com.example.game.core.BuildingType
import com.example.game.core.ControlGroup
import com.example.game.core.Domain
import com.example.game.core.GameEvent
import com.example.game.core.GameSettings
import com.example.game.core.MatchConfig
import com.example.game.core.UnitType
import com.example.game.missions.ChallengeCatalog
import com.example.game.missions.ObjectiveProgress
import com.example.game.persistence.SaveLoadResult
import com.example.game.persistence.SaveManager
import com.example.game.persistence.SaveSlotMetadata
import com.example.game.persistence.SettingsRepository
import com.example.game.simulation.PlacementResult
import com.example.game.simulation.SimulationEngine
import com.example.game.ui.battle.CameraState
import com.example.game.world.MatchFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.sqrt

enum class AppScreen {
    SPLASH,
    MAIN_MENU,
    SKIRMISH_SETUP,
    CHALLENGES,
    SETTINGS,
    SAVE_LOAD,
    BATTLEFIELD,
    MATCH_SUMMARY
}

enum class TacticalMode {
    DEFAULT,
    ATTACK_MOVE,
    PATROL,
    PLACE_BUILDING,
    SET_RALLY,
    LAUNCH_NUKE
}

data class GameUiState(
    val screen: AppScreen = AppScreen.SPLASH,
    val previousScreen: AppScreen = AppScreen.MAIN_MENU,
    val settings: GameSettings = GameSettings(),
    val skirmishConfig: MatchConfig = MatchConfig(),
    val completedChallenges: Set<Int> = emptySet(),
    val saveSlots: List<SaveSlotMetadata> = emptyList(),
    val hasRecoverySave: Boolean = false,
    val renderTick: Long = 0L,
    val camera: CameraState = CameraState(),
    val selectedUnitIds: Set<Int> = emptySet(),
    val selectedBuildingId: Int? = null,
    val tacticalMode: TacticalMode = TacticalMode.DEFAULT,
    val pendingBuildType: BuildingType? = null,
    val placementPreviewWorld: Offset? = null,
    val placementValid: Boolean = false,
    val showBuildDrawer: Boolean = false,
    val showPauseMenu: Boolean = false,
    val showInMatchSaveModal: Boolean = false,
    val objectiveProgress: ObjectiveProgress? = null,
    val tacticalNotice: String? = null,
    val noticeExpiryTick: Long = 0L,
    val matchSummaryWinnerId: Int? = null,
    val matchSummaryReason: String = "",
    val matchSummaryRating: String = ""
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = SettingsRepository(application)
    val saveManager = SaveManager(File(application.filesDir, "private_command_saves"))
    val audioEngine = AudioEngine()

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    var engine: SimulationEngine? = null
        private set

    private val aiControllers = mutableListOf<FairAiController>()
    private var loopJob: Job? = null
    private var autoSaveCounter = 0

    init {
        val loadedSettings = settingsRepo.loadSettings()
        audioEngine.updateSettings(loadedSettings)
        _uiState.update {
            it.copy(
                settings = loadedSettings,
                completedChallenges = settingsRepo.loadCompletedChallenges(),
                saveSlots = saveManager.listSlotMetadata(),
                hasRecoverySave = saveManager.hasRecoverySave()
            )
        }
        // Splash auto-advance
        viewModelScope.launch {
            delay(1350L)
            if (_uiState.value.screen == AppScreen.SPLASH) {
                _uiState.update { it.copy(screen = AppScreen.MAIN_MENU) }
            }
        }
    }

    fun navigateTo(screen: AppScreen) {
        audioEngine.playUiClick()
        _uiState.update {
            it.copy(
                previousScreen = if (it.screen != screen) it.screen else it.previousScreen,
                screen = screen,
                saveSlots = if (screen == AppScreen.SAVE_LOAD || screen == AppScreen.MAIN_MENU) saveManager.listSlotMetadata() else it.saveSlots,
                hasRecoverySave = saveManager.hasRecoverySave()
            )
        }
    }

    fun navigateBack() {
        val cur = _uiState.value
        when (cur.screen) {
            AppScreen.BATTLEFIELD -> togglePauseMenu()
            AppScreen.SKIRMISH_SETUP, AppScreen.CHALLENGES, AppScreen.SETTINGS, AppScreen.SAVE_LOAD, AppScreen.MATCH_SUMMARY -> {
                navigateTo(AppScreen.MAIN_MENU)
            }
            else -> Unit
        }
    }

    fun updateSkirmishConfig(transform: (MatchConfig) -> MatchConfig) {
        audioEngine.playUiClick()
        _uiState.update { it.copy(skirmishConfig = transform(it.skirmishConfig)) }
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        val updated = transform(_uiState.value.settings)
        settingsRepo.saveSettings(updated)
        audioEngine.updateSettings(updated)
        _uiState.update { it.copy(settings = updated) }
    }

    fun startSkirmish() {
        val cfg = _uiState.value.skirmishConfig.copy(challengeId = null, isTutorial = false)
        val newEngine = MatchFactory.createSkirmish(cfg, _uiState.value.settings.playerSkin)
        bootMatch(newEngine)
    }

    fun startChallenge(challengeId: Int) {
        val newEngine = ChallengeCatalog.createChallengeMatch(challengeId, _uiState.value.settings.playerSkin)
        bootMatch(newEngine)
    }

    fun startTutorial() {
        val newEngine = ChallengeCatalog.createTutorialMatch(_uiState.value.settings.playerSkin)
        bootMatch(newEngine)
    }

    fun loadFromSlot(slotId: String): Boolean {
        return when (val result = saveManager.loadWorld(slotId)) {
            is SaveLoadResult.Success -> {
                bootMatch(result.engine)
                showNotice("Match loaded from $slotId")
                true
            }
            is SaveLoadResult.Corrupted -> {
                showNotice(result.reason)
                false
            }
            SaveLoadResult.NotFound -> {
                showNotice("Save slot is empty")
                false
            }
        }
    }

    fun saveToSlot(slotId: String, label: String): Boolean {
        val world = engine?.world ?: return false
        val ok = saveManager.saveWorld(slotId, label, world)
        _uiState.update {
            it.copy(
                saveSlots = saveManager.listSlotMetadata(),
                hasRecoverySave = saveManager.hasRecoverySave()
            )
        }
        showNotice(if (ok) "Saved to $label" else "Failed to save match")
        return ok
    }

    fun deleteSaveSlot(slotId: String) {
        saveManager.deleteSlot(slotId)
        _uiState.update {
            it.copy(
                saveSlots = saveManager.listSlotMetadata(),
                hasRecoverySave = saveManager.hasRecoverySave()
            )
        }
    }

    private fun bootMatch(newEngine: SimulationEngine) {
        stopLoop()
        engine = newEngine
        aiControllers.clear()
        val world = newEngine.world
        for (faction in world.factions) {
            if (!faction.isHuman) {
                // Keep tutorial enemy defensive/passive until attacked
                val aiDiff = if (world.config.isTutorial) com.example.game.core.AiDifficulty.EASY else world.config.aiDifficulty
                aiControllers.add(FairAiController(faction.factionId, aiDiff, world.config.mapSeed))
            }
        }

        val playerHq = world.buildings.firstOrNull { it.factionId == 0 && it.type == BuildingType.HQ }
        val initialCam = CameraState(
            x = playerHq?.x ?: (world.map.worldWidth * 0.25f),
            y = playerHq?.y ?: (world.map.worldHeight * 0.75f),
            zoom = 0.92f
        )

        _uiState.update {
            it.copy(
                screen = AppScreen.BATTLEFIELD,
                camera = initialCam,
                selectedUnitIds = emptySet(),
                selectedBuildingId = null,
                tacticalMode = TacticalMode.DEFAULT,
                pendingBuildType = null,
                placementPreviewWorld = null,
                showBuildDrawer = false,
                showPauseMenu = false,
                showInMatchSaveModal = false,
                objectiveProgress = computeObjectiveProgress(newEngine, 0),
                tacticalNotice = if (world.config.isTutorial) "Welcome Commander! Follow the top objective bar." else null,
                matchSummaryWinnerId = null,
                matchSummaryReason = "",
                matchSummaryRating = ""
            )
        }
        startSimulationLoop()
    }

    private fun startSimulationLoop() {
        stopLoop()
        autoSaveCounter = 0
        loopJob = viewModelScope.launch {
            while (true) {
                val targetFps = _uiState.value.settings.targetFps.coerceIn(30, 60)
                val frameMs = (1000L / targetFps).coerceAtLeast(16L)
                val eng = engine
                if (eng != null && _uiState.value.screen == AppScreen.BATTLEFIELD) {
                    val world = eng.world
                    if (!world.isPaused && world.winnerFactionId == null) {
                        val steps = world.speedMultiplier.coerceIn(1, 2)
                        repeat(steps) {
                            eng.stepFixed(SimulationEngine.FIXED_DT)
                            if (!world.config.isTutorial) {
                                for (ai in aiControllers) {
                                    ai.update(eng, SimulationEngine.FIXED_DT)
                                }
                            }
                        }

                        // Drain simulation events -> Audio & Tactical HUD notices
                        for (ev in eng.drainEvents()) {
                            audioEngine.handleEvent(ev)
                            when (ev) {
                                is GameEvent.TacticalNotice -> showNotice(ev.message)
                                is GameEvent.LowPowerAlert -> if (ev.factionId == 0) showNotice("LOW POWER! Build Power Generators")
                                is GameEvent.MatchEnded -> handleMatchFinished(ev.winnerFactionId, ev.reason, "")
                                else -> Unit
                            }
                        }

                        // Evaluate challenge / tutorial objectives
                        if (world.config.challengeId != null || world.config.isTutorial) {
                            val obj = computeObjectiveProgress(eng, _uiState.value.selectedUnitIds.size)
                            if (obj != null) {
                                if (obj.isComplete) {
                                    world.config.challengeId?.let { cid ->
                                        settingsRepo.markChallengeCompleted(cid)
                                        _uiState.update { it.copy(completedChallenges = settingsRepo.loadCompletedChallenges()) }
                                    }
                                    eng.finishMatch(0, obj.text)
                                    handleMatchFinished(0, obj.text, obj.rating)
                                } else if (obj.isFailed) {
                                    eng.finishMatch(1, obj.text)
                                    handleMatchFinished(1, obj.text, "")
                                }
                            }
                        }

                        // Auto-recovery save roughly every 45 seconds
                        autoSaveCounter++
                        if (autoSaveCounter >= targetFps * 45) {
                            autoSaveCounter = 0
                            saveManager.saveWorld(SaveManager.RECOVERY_SLOT_ID, "Auto-Recovery", world)
                        }
                    }

                    // Prune dead units/buildings from selection
                    val cur = _uiState.value
                    val aliveSelectedUnits = cur.selectedUnitIds.filter { id ->
                        world.units.any { it.id == id && it.isAlive }
                    }.toSet()
                    val aliveSelectedBld = cur.selectedBuildingId?.takeIf { id ->
                        world.buildings.any { it.id == id && it.isAlive }
                    }
                    val nextTick = cur.renderTick + 1L
                    val notice = if (nextTick > cur.noticeExpiryTick) null else cur.tacticalNotice

                    _uiState.update {
                        it.copy(
                            renderTick = nextTick,
                            selectedUnitIds = aliveSelectedUnits,
                            selectedBuildingId = aliveSelectedBld,
                            objectiveProgress = computeObjectiveProgress(eng, aliveSelectedUnits.size),
                            tacticalNotice = notice
                        )
                    }
                }
                delay(frameMs)
            }
        }
    }

    private fun computeObjectiveProgress(eng: SimulationEngine, selectedCount: Int): ObjectiveProgress? {
        return when {
            eng.world.config.challengeId != null -> ChallengeCatalog.evaluateChallengeProgress(eng)
            eng.world.config.isTutorial -> ChallengeCatalog.evaluateTutorialStep(eng, selectedCount)
            else -> null
        }
    }

    private fun handleMatchFinished(winnerId: Int, reason: String, rating: String) {
        triggerHaptic()
        _uiState.update {
            it.copy(
                screen = AppScreen.MATCH_SUMMARY,
                matchSummaryWinnerId = winnerId,
                matchSummaryReason = reason,
                matchSummaryRating = rating,
                showPauseMenu = false
            )
        }
    }

    fun surrenderMatch() {
        engine?.finishMatch(1, "Commander surrendered the sector.")
        handleMatchFinished(1, "Commander surrendered the sector.", "")
    }

    fun rematch() {
        val world = engine?.world ?: return
        when {
            world.config.challengeId != null -> startChallenge(world.config.challengeId)
            world.config.isTutorial -> startTutorial()
            else -> {
                _uiState.update { it.copy(skirmishConfig = world.config) }
                startSkirmish()
            }
        }
    }

    // =========================================================================
    // PAUSE, SPEED & LIFECYCLE
    // =========================================================================

    fun togglePauseSimulation() {
        val world = engine?.world ?: return
        world.isPaused = !world.isPaused
        audioEngine.playUiClick(highPitch = !world.isPaused)
        _uiState.update { it.copy(renderTick = it.renderTick + 1L) }
    }

    fun toggleSpeed() {
        val world = engine?.world ?: return
        world.speedMultiplier = if (world.speedMultiplier == 1) 2 else 1
        audioEngine.playUiClick(highPitch = world.speedMultiplier == 2)
        _uiState.update { it.copy(renderTick = it.renderTick + 1L) }
    }

    fun togglePauseMenu() {
        val opening = !_uiState.value.showPauseMenu
        engine?.world?.isPaused = opening
        audioEngine.playUiClick()
        _uiState.update { it.copy(showPauseMenu = opening, showInMatchSaveModal = false) }
    }

    fun openInMatchSaveModal(open: Boolean) {
        audioEngine.playUiClick()
        _uiState.update {
            it.copy(
                showInMatchSaveModal = open,
                saveSlots = saveManager.listSlotMetadata()
            )
        }
    }

    fun onAppPaused() {
        audioEngine.onPause()
        val world = engine?.world
        if (world != null && _uiState.value.screen == AppScreen.BATTLEFIELD && world.winnerFactionId == null) {
            world.isPaused = true
            saveManager.saveWorld(SaveManager.RECOVERY_SLOT_ID, "Auto-Recovery", world)
        }
    }

    fun onAppResumed() {
        audioEngine.onResume()
    }

    // =========================================================================
    // CAMERA, SELECTION & TOUCH COMMANDS
    // =========================================================================

    fun panCamera(deltaScreenX: Float, deltaScreenY: Float, vw: Float, vh: Float) {
        val world = engine?.world ?: return
        val sens = _uiState.value.settings.cameraSensitivity
        _uiState.update { state ->
            val cam = state.camera
            val next = cam.copy(
                x = cam.x - (deltaScreenX * sens) / cam.zoom,
                y = cam.y - (deltaScreenY * sens) / cam.zoom
            ).clamped(world.map.worldWidth, world.map.worldHeight, vw, vh)
            state.copy(camera = next)
        }
    }

    fun zoomCamera(zoomFactor: Float, vw: Float, vh: Float) {
        val world = engine?.world ?: return
        val sens = _uiState.value.settings.zoomSensitivity
        val adjustedFactor = 1f + (zoomFactor - 1f) * sens
        _uiState.update { state ->
            val cam = state.camera
            val next = cam.copy(zoom = cam.zoom * adjustedFactor)
                .clamped(world.map.worldWidth, world.map.worldHeight, vw, vh)
            state.copy(camera = next)
        }
    }

    fun jumpCameraToWorld(wx: Float, wy: Float, vw: Float, vh: Float) {
        val world = engine?.world ?: return
        _uiState.update { state ->
            state.copy(camera = state.camera.copy(x = wx, y = wy).clamped(world.map.worldWidth, world.map.worldHeight, vw, vh))
        }
    }

    fun issueMinimapOrder(wx: Float, wy: Float) {
        val eng = engine ?: return
        val selected = getSelectedUnits()
        if (selected.isEmpty()) return
        val attackMove = _uiState.value.tacticalMode == TacticalMode.ATTACK_MOVE
        eng.issueGroupMoveOrder(selected, wx, wy, attackMove = attackMove)
        audioEngine.playOrderConfirm()
    }

    fun onBattlefieldTap(worldPos: Offset) {
        val eng = engine ?: return
        val world = eng.world
        val state = _uiState.value

        // 1. Building placement mode
        if (state.tacticalMode == TacticalMode.PLACE_BUILDING && state.pendingBuildType != null) {
            val selectedBuilders = getSelectedUnits().filter { it.def.isBuilder }
            val placed = eng.placeBuilding(0, state.pendingBuildType, worldPos.x, worldPos.y, selectedBuilders)
            if (placed != null) {
                triggerHaptic()
                audioEngine.playOrderConfirm()
                // Keep Walls active for rapid line-building; exit mode for other structures
                if (state.pendingBuildType != BuildingType.WALL) {
                    _uiState.update {
                        it.copy(
                            tacticalMode = TacticalMode.DEFAULT,
                            pendingBuildType = null,
                            placementPreviewWorld = null
                        )
                    }
                }
            } else {
                audioEngine.playUiClick()
            }
            return
        }

        // 2. Superweapon Launch target mode
        if (state.tacticalMode == TacticalMode.LAUNCH_NUKE && state.selectedBuildingId != null) {
            if (eng.launchSuperweapon(state.selectedBuildingId, worldPos.x, worldPos.y)) {
                triggerHaptic()
                _uiState.update { it.copy(tacticalMode = TacticalMode.DEFAULT) }
            }
            return
        }

        // 3. Factory Rally Point mode
        if (state.tacticalMode == TacticalMode.SET_RALLY && state.selectedBuildingId != null) {
            eng.setFactoryRallyPoint(state.selectedBuildingId, worldPos.x, worldPos.y)
            audioEngine.playOrderConfirm()
            showNotice("Rally point updated")
            _uiState.update { it.copy(tacticalMode = TacticalMode.DEFAULT) }
            return
        }

        // Hit-testing tolerance generous for mobile fingers (minimum 48dp feel)
        val tapTolerance = (26f / state.camera.zoom).coerceIn(22f, 54f)

        // Check if tapped an enemy unit or building while friendly units are selected
        val selectedUnits = getSelectedUnits()
        val tappedEnemyUnit = world.units.firstOrNull { u ->
            u.factionId != 0 && u.isAlive && world.isVisibleTo(0, u.x, u.y) &&
                dist(u.x, u.y, worldPos.x, worldPos.y) <= u.def.radius + tapTolerance
        }
        val tappedEnemyBuilding = if (tappedEnemyUnit == null) {
            world.buildings.firstOrNull { b ->
                b.factionId != 0 && b.isAlive && world.isVisibleTo(0, b.x, b.y) &&
                    dist(b.x, b.y, worldPos.x, worldPos.y) <= b.def.radius + tapTolerance * 0.7f
            }
        } else null

        if (selectedUnits.isNotEmpty() && (tappedEnemyUnit != null || tappedEnemyBuilding != null)) {
            val targetId = tappedEnemyUnit?.id ?: tappedEnemyBuilding!!.id
            val tx = tappedEnemyUnit?.x ?: tappedEnemyBuilding!!.x
            val ty = tappedEnemyUnit?.y ?: tappedEnemyBuilding!!.y
            eng.issueAttackOrder(selectedUnits, targetId, tx, ty)
            audioEngine.playOrderConfirm()
            triggerHaptic()
            return
        }

        // Check if tapped a friendly unit -> select it
        val tappedFriendlyUnit = world.units
            .filter { it.factionId == 0 && it.isAlive }
            .minByOrNull { dist(it.x, it.y, worldPos.x, worldPos.y) }
            ?.takeIf { dist(it.x, it.y, worldPos.x, worldPos.y) <= it.def.radius + tapTolerance }

        if (tappedFriendlyUnit != null && state.tacticalMode == TacticalMode.DEFAULT) {
            audioEngine.playUiClick(highPitch = true)
            _uiState.update {
                it.copy(
                    selectedUnitIds = setOf(tappedFriendlyUnit.id),
                    selectedBuildingId = null,
                    showBuildDrawer = false
                )
            }
            return
        }

        // Check if tapped a friendly building -> select it
        val tappedFriendlyBuilding = world.buildings
            .filter { it.factionId == 0 && it.isAlive }
            .minByOrNull { dist(it.x, it.y, worldPos.x, worldPos.y) }
            ?.takeIf { dist(it.x, it.y, worldPos.x, worldPos.y) <= it.def.radius + tapTolerance * 0.6f }

        if (tappedFriendlyBuilding != null && state.tacticalMode == TacticalMode.DEFAULT) {
            audioEngine.playUiClick(highPitch = true)
            _uiState.update {
                it.copy(
                    selectedBuildingId = tappedFriendlyBuilding.id,
                    selectedUnitIds = emptySet(),
                    showBuildDrawer = false
                )
            }
            return
        }

        // Otherwise issue Move / Attack-Move / Patrol order to selected units
        if (selectedUnits.isNotEmpty()) {
            when (state.tacticalMode) {
                TacticalMode.PATROL -> {
                    eng.issuePatrolOrder(selectedUnits, worldPos.x, worldPos.y)
                    _uiState.update { it.copy(tacticalMode = TacticalMode.DEFAULT) }
                }
                TacticalMode.ATTACK_MOVE -> {
                    eng.issueGroupMoveOrder(selectedUnits, worldPos.x, worldPos.y, attackMove = true)
                }
                else -> {
                    eng.issueGroupMoveOrder(selectedUnits, worldPos.x, worldPos.y, attackMove = false)
                }
            }
            audioEngine.playOrderConfirm()
        } else {
            // Tapped empty ground with a building selected -> deselect building
            _uiState.update { it.copy(selectedBuildingId = null) }
        }
    }

    /**
     * Double-tap a unit: selects ALL visible friendly units of that exact same type (Land Air Sea Warfare pattern).
     */
    fun onBattlefieldDoubleTap(worldPos: Offset, viewportW: Float, viewportH: Float) {
        val world = engine?.world ?: return
        val cam = _uiState.value.camera
        val tol = (28f / cam.zoom).coerceIn(24f, 56f)
        val tapped = world.units
            .filter { it.factionId == 0 && it.isAlive }
            .minByOrNull { dist(it.x, it.y, worldPos.x, worldPos.y) }
            ?.takeIf { dist(it.x, it.y, worldPos.x, worldPos.y) <= it.def.radius + tol }
            ?: return

        val halfW = (viewportW * 0.5f) / cam.zoom
        val halfH = (viewportH * 0.5f) / cam.zoom
        val matching = world.units.filter { u ->
            u.factionId == 0 && u.isAlive && u.type == tapped.type &&
                u.x in (cam.x - halfW)..(cam.x + halfW) &&
                u.y in (cam.y - halfH)..(cam.y + halfH)
        }.map { it.id }.toSet()

        audioEngine.playUiClick(highPitch = true)
        triggerHaptic()
        _uiState.update { it.copy(selectedUnitIds = matching, selectedBuildingId = null) }
        showNotice("Selected ${matching.size} × ${tapped.type.displayName}")
    }

    /**
     * Long-press: on a factory activates Rally Point placement; on battlefield sets contextual Attack-Move.
     */
    fun onBattlefieldLongPress(worldPos: Offset) {
        val world = engine?.world ?: return
        val factory = world.buildings.firstOrNull { b ->
            b.factionId == 0 && b.isAlive &&
                (b.type == BuildingType.LAND_FACTORY || b.type == BuildingType.AIR_FACTORY || b.type == BuildingType.HQ) &&
                dist(b.x, b.y, worldPos.x, worldPos.y) <= b.def.radius + 24f
        }
        if (factory != null) {
            triggerHaptic()
            audioEngine.playUiClick(highPitch = true)
            _uiState.update {
                it.copy(
                    selectedBuildingId = factory.id,
                    selectedUnitIds = emptySet(),
                    tacticalMode = TacticalMode.SET_RALLY
                )
            }
            showNotice("Tap battlefield to set ${factory.type.displayName} rally point")
            return
        }

        val selected = getSelectedUnits()
        if (selected.isNotEmpty()) {
            triggerHaptic()
            engine?.issueGroupMoveOrder(selected, worldPos.x, worldPos.y, attackMove = true)
            audioEngine.playOrderConfirm()
            showNotice("Attack-Move ordered")
        }
    }

    fun selectUnitsInWorldRect(minX: Float, minY: Float, maxX: Float, maxY: Float) {
        val world = engine?.world ?: return
        val inside = world.units.filter { u ->
            u.factionId == 0 && u.isAlive && u.x in minX..maxX && u.y in minY..maxY
        }.map { it.id }.toSet()

        if (inside.isNotEmpty()) {
            triggerHaptic()
            audioEngine.playUiClick(highPitch = true)
            _uiState.update { it.copy(selectedUnitIds = inside, selectedBuildingId = null) }
        }
    }

    fun updatePlacementPreview(worldPos: Offset?) {
        val eng = engine ?: return
        val buildType = _uiState.value.pendingBuildType ?: return
        if (worldPos == null) {
            _uiState.update { it.copy(placementPreviewWorld = null) }
            return
        }
        val check = eng.validateBuildingPlacement(0, buildType, worldPos.x, worldPos.y)
        val previewPos = if (check is PlacementResult.Valid) Offset(check.worldX, check.worldY) else worldPos
        _uiState.update {
            it.copy(
                placementPreviewWorld = previewPos,
                placementValid = check is PlacementResult.Valid
            )
        }
    }

    // =========================================================================
    // AUTO CONTROL GROUPS & UNIT/BUILDING COMMAND BUTTONS
    // =========================================================================

    fun selectControlGroup(group: ControlGroup) {
        val world = engine?.world ?: return
        val ids = world.units.filter { u ->
            u.factionId == 0 && u.isAlive && when (group) {
                ControlGroup.LAND -> u.def.domain != Domain.AIR && !u.def.isBuilder
                ControlGroup.AIR -> u.def.domain == Domain.AIR
                ControlGroup.BUILDER -> u.def.isBuilder
                ControlGroup.CUSTOM -> u.customGroupAssigned
            }
        }.map { it.id }.toSet()

        audioEngine.playUiClick(highPitch = ids.isNotEmpty())
        if (ids.isEmpty()) {
            showNotice("No units in ${group.label} group")
            return
        }
        _uiState.update {
            it.copy(
                selectedUnitIds = ids,
                selectedBuildingId = null,
                tacticalMode = TacticalMode.DEFAULT,
                pendingBuildType = null
            )
        }
    }

    fun assignCustomControlGroup() {
        val world = engine?.world ?: return
        val selected = _uiState.value.selectedUnitIds
        if (selected.isEmpty()) {
            showNotice("Select units first, then long-press GRP to assign")
            return
        }
        world.units.filter { it.factionId == 0 }.forEach {
            it.customGroupAssigned = selected.contains(it.id)
        }
        triggerHaptic()
        audioEngine.playOrderConfirm()
        showNotice("Assigned ${selected.size} units to Custom Group")
    }

    fun clearSelection() {
        audioEngine.playUiClick()
        _uiState.update {
            it.copy(
                selectedUnitIds = emptySet(),
                selectedBuildingId = null,
                tacticalMode = TacticalMode.DEFAULT,
                pendingBuildType = null,
                placementPreviewWorld = null,
                showBuildDrawer = false
            )
        }
    }

    fun toggleBuildDrawer() {
        audioEngine.playUiClick()
        _uiState.update {
            val opening = !it.showBuildDrawer
            it.copy(
                showBuildDrawer = opening,
                tacticalMode = if (!opening && it.tacticalMode == TacticalMode.PLACE_BUILDING) TacticalMode.DEFAULT else it.tacticalMode,
                pendingBuildType = if (!opening) null else it.pendingBuildType
            )
        }
    }

    fun startBuildingPlacement(type: BuildingType) {
        audioEngine.playUiClick(highPitch = true)
        _uiState.update {
            it.copy(
                tacticalMode = TacticalMode.PLACE_BUILDING,
                pendingBuildType = type,
                showBuildDrawer = false
            )
        }
        showNotice("Tap battlefield to construct ${type.displayName}")
    }

    fun toggleAttackMoveMode() {
        audioEngine.playUiClick()
        _uiState.update {
            val next = if (it.tacticalMode == TacticalMode.ATTACK_MOVE) TacticalMode.DEFAULT else TacticalMode.ATTACK_MOVE
            it.copy(tacticalMode = next, pendingBuildType = null)
        }
    }

    fun togglePatrolMode() {
        audioEngine.playUiClick()
        _uiState.update {
            val next = if (it.tacticalMode == TacticalMode.PATROL) TacticalMode.DEFAULT else TacticalMode.PATROL
            it.copy(tacticalMode = next, pendingBuildType = null)
        }
    }

    fun commandStop() {
        val units = getSelectedUnits()
        if (units.isNotEmpty()) {
            engine?.issueStopOrder(units)
            audioEngine.playUiClick()
        }
    }

    fun commandHold() {
        val units = getSelectedUnits()
        if (units.isNotEmpty()) {
            engine?.issueHoldOrder(units)
            audioEngine.playOrderConfirm()
        }
    }

    fun commandRetreat() {
        val units = getSelectedUnits()
        if (units.isNotEmpty()) {
            engine?.issueRetreatOrder(units, 0)
            audioEngine.playOrderConfirm()
            showNotice("Units retreating to HQ")
        }
    }

    fun queueUnit(unitType: UnitType) {
        val bId = _uiState.value.selectedBuildingId ?: return
        if (engine?.queueUnitProduction(bId, unitType) == true) {
            audioEngine.playUiClick(highPitch = true)
            _uiState.update { it.copy(renderTick = it.renderTick + 1L) }
        }
    }

    fun cancelQueueItem(index: Int) {
        val bId = _uiState.value.selectedBuildingId ?: return
        if (engine?.cancelQueuedUnit(bId, index) == true) {
            audioEngine.playUiClick()
            _uiState.update { it.copy(renderTick = it.renderTick + 1L) }
        }
    }

    fun upgradeSelectedFactory() {
        val bId = _uiState.value.selectedBuildingId ?: return
        if (engine?.startFactoryUpgrade(bId) == true) {
            audioEngine.playOrderConfirm()
            triggerHaptic()
            _uiState.update { it.copy(renderTick = it.renderTick + 1L) }
        }
    }

    fun activateRallyMode() {
        audioEngine.playUiClick()
        _uiState.update { it.copy(tacticalMode = TacticalMode.SET_RALLY) }
        showNotice("Tap battlefield to place Rally Point")
    }

    fun activateNukeTargetMode() {
        audioEngine.playUiClick(highPitch = true)
        _uiState.update { it.copy(tacticalMode = TacticalMode.LAUNCH_NUKE) }
        showNotice("SELECT TARGET COORDINATES FOR BALLISTIC MISSILE")
    }

    private fun getSelectedUnits() = engine?.world?.units?.filter {
        it.factionId == 0 && it.isAlive && _uiState.value.selectedUnitIds.contains(it.id)
    } ?: emptyList()

    private fun showNotice(msg: String) {
        _uiState.update {
            it.copy(tacticalNotice = msg, noticeExpiryTick = it.renderTick + 160L)
        }
    }

    private fun triggerHaptic() {
        if (!_uiState.value.settings.hapticFeedback) return
        runCatching {
            val vibrator = getApplication<Application>().getSystemService(Vibrator::class.java) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(18L)
            }
        }
    }

    private fun dist(ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax
        val dy = by - ay
        return sqrt(dx * dx + dy * dy)
    }

    private fun stopLoop() {
        loopJob?.cancel()
        loopJob = null
    }

    override fun onCleared() {
        super.onCleared()
        stopLoop()
    }
}
