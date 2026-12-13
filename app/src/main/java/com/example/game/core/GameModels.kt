package com.example.game.core

enum class MapLayout(val displayName: String, val subtitle: String) {
    MAINLAND("Mainland", "Open continental theatre with central ridges and flanking lanes"),
    CHOKE_POINT("Choke Point", "Twin river crossings and fortified mountain passes"),
    CENTER_POINT("Center Point", "High-value rare ore basin contested in the middle"),
    OUTLANDS("Outlands", "Broken badlands with scattered plateaus and expansion pockets")
}

enum class AiDifficulty(
    val displayName: String,
    val decisionIntervalSec: Float,
    val scoutFrequencySec: Float,
    val attackWaveSize: Int,
    val counterAwareness: Float,
    val expansionPriority: Float,
    val defensePriority: Float
) {
    EASY("Easy", 4.0f, 38f, 4, 0.25f, 0.35f, 0.35f),
    NORMAL("Normal", 2.4f, 24f, 7, 0.55f, 0.65f, 0.60f),
    HARD("Hard", 1.5f, 16f, 10, 0.80f, 0.85f, 0.80f),
    EXPERT("Expert", 0.9f, 11f, 14, 1.0f, 1.0f, 0.95f)
}

enum class VictoryCondition(val displayName: String, val description: String) {
    ELIMINATION(
        "Elimination",
        "Destroy every enemy structure and combat unit on the battlefield."
    ),
    ASSASSINATION(
        "Assassination",
        "Destroy the enemy Command HQ to decapitate their command network."
    ),
    ARMS_RACE(
        "Arms Race",
        "Be the first commander to unlock Tier 3 tech and field 25+ active combat units."
    ),
    MEGA_PROJECT(
        "Mega Project",
        "Secure Rare Ore, construct a Colossus Walker, and keep it operational for 60 seconds."
    )
}

enum class Domain {
    GROUND,
    HOVER,
    AIR
}

enum class ArmorClass {
    LIGHT,
    HEAVY,
    AIRCRAFT,
    ARTILLERY,
    STRUCTURE,
    MEGA
}

enum class WeaponClass {
    CANNON,
    HEAVY_CANNON,
    ANTI_AIR,
    ARTILLERY_SHELL,
    AIR_STRIKE,
    REPAIR_BEAM,
    MEGA_BEAM,
    NONE
}

enum class UnitType(val tier: Int, val displayName: String, val shortCode: String) {
    // Tier 1
    ENGINEER_TRUCK(1, "Engineer Truck", "ENG"),
    SCOUT_BUGGY(1, "Scout Buggy", "SCT"),
    SCOUT_PLANE(1, "Scout Plane", "REC"),
    LIGHT_TANK(1, "Light Tank", "LTK"),
    // Tier 2
    HEAVY_ENGINEER(2, "Heavy Engineer", "H-ENG"),
    HEAVY_TANK(2, "Heavy Tank", "HTK"),
    HOVER_TANK(2, "Hover Tank", "HVR"),
    FLAK_TRUCK(2, "Flak Truck", "FLK"),
    MISSILE_LAUNCHER(2, "Missile Launcher", "SAM"),
    MOBILE_ARTILLERY(2, "Mobile Artillery", "ART"),
    GUNSHIP(2, "Gunship", "GUN"),
    BOMBER(2, "Bomber", "BMB"),
    REPAIR_VEHICLE(2, "Repair Vehicle", "REP"),
    // Tier 3
    SIEGE_WALKER(3, "Siege Walker", "SGW"),
    ROCKET_BATTERY(3, "Rocket Battery", "RKT"),
    HEAVY_BOMBER(3, "Heavy Bomber", "HBMB"),
    COLOSSUS_WALKER(3, "Colossus Walker", "COL")
}

enum class BuildingType(val tier: Int, val displayName: String, val shortCode: String) {
    HQ(1, "Command HQ", "HQ"),
    EXTRACTOR(1, "Credit Extractor", "EXT"),
    RARE_ORE_MINE(2, "Rare-Ore Mine", "ORE"),
    GENERATOR(1, "Power Generator", "PWR"),
    LAND_FACTORY(1, "Land Factory", "L-FAC"),
    AIR_FACTORY(2, "Air Factory", "A-FAC"),
    GUN_TURRET(1, "Gun Turret", "TUR"),
    WALL(1, "Armored Wall", "WAL"),
    AA_TURRET(2, "Anti-Air Turret", "AAT"),
    RADAR(2, "Radar Array", "RDR"),
    SHIELD_TOWER(3, "Shield Tower", "SHD"),
    MISSILE_SILO(3, "Missile Silo", "NUK")
}

enum class TerrainType(val groundPassable: Boolean, val hoverPassable: Boolean, val buildable: Boolean) {
    PLAINS(true, true, true),
    HIGHLAND(true, true, true),
    WATER(false, true, false),
    CLIFF(false, false, false),
    ROAD(true, true, true)
}

enum class OrderType {
    IDLE,
    MOVE,
    ATTACK_MOVE,
    ATTACK_TARGET,
    PATROL,
    HOLD_POSITION,
    RETREAT,
    BUILD,
    REPAIR
}

enum class ControlGroup(val label: String) {
    LAND("LAND"),
    AIR("AIR"),
    BUILDER("BLD"),
    CUSTOM("GRP")
}

enum class GraphicsQuality(val displayName: String, val effectScale: Float) {
    LOW("Low (Battery)", 0.5f),
    MEDIUM("Balanced", 0.8f),
    HIGH("High Fidelity", 1.0f)
}

enum class PlayerSkin(val displayName: String, val colorHex: Long) {
    COBALT_COMMAND("Cobalt Command", 0xFF38BDF8),
    EMERALD_VANGUARD("Emerald Vanguard", 0xFF34D399),
    AMBER_BASTION("Amber Bastion", 0xFFFBBF24),
    STEEL_PHANTOM("Steel Phantom", 0xFF60A5FA)
}

data class MatchConfig(
    val mapLayout: MapLayout = MapLayout.MAINLAND,
    val mapSeed: Long = 104729L,
    val aiCount: Int = 1,
    val aiDifficulty: AiDifficulty = AiDifficulty.NORMAL,
    val startingCredits: Int = 1200,
    val maxTechTier: Int = 3,
    val groundOnly: Boolean = false,
    val superweaponsEnabled: Boolean = true,
    val victoryCondition: VictoryCondition = VictoryCondition.ASSASSINATION,
    val unitCapPerFaction: Int = 120,
    val challengeId: Int? = null,
    val isTutorial: Boolean = false,
    val mapWidthTiles: Int = 64,
    val mapHeightTiles: Int = 44
)

data class GameSettings(
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val resolutionScale: Float = 1.0f,
    val targetFps: Int = 60,
    val masterVolume: Float = 0.85f,
    val musicVolume: Float = 0.45f,
    val sfxVolume: Float = 0.85f,
    val uiVolume: Float = 0.75f,
    val cameraSensitivity: Float = 1.0f,
    val zoomSensitivity: Float = 1.0f,
    val uiScale: Float = 1.0f,
    val leftHandedMode: Boolean = false,
    val minimapOnRight: Boolean = false,
    val hapticFeedback: Boolean = true,
    val playerSkin: PlayerSkin = PlayerSkin.COBALT_COMMAND,
    val languageCode: String = "en"
)

data class FactionStats(
    val factionId: Int,
    var creditsEarned: Int = 0,
    var creditsSpent: Int = 0,
    var unitsProduced: Int = 0,
    var unitsLost: Int = 0,
    var enemyUnitsDestroyed: Int = 0,
    var buildingsConstructed: Int = 0,
    var buildingsDestroyed: Int = 0,
    var damageDealt: Float = 0f,
    var peakPowerGenerated: Int = 0
)

sealed class GameEvent {
    data class WeaponFired(val weaponClass: WeaponClass, val x: Float, val y: Float) : GameEvent()
    data class Explosion(val radius: Float, val x: Float, val y: Float, val isNuke: Boolean = false) : GameEvent()
    data class BuildingCompleted(val factionId: Int, val type: BuildingType, val x: Float, val y: Float) : GameEvent()
    data class UnitCompleted(val factionId: Int, val type: UnitType, val x: Float, val y: Float) : GameEvent()
    data class SuperweaponLaunched(val factionId: Int, val targetX: Float, val targetY: Float) : GameEvent()
    data class LowPowerAlert(val factionId: Int) : GameEvent()
    data class TacticalNotice(val message: String) : GameEvent()
    data class MatchEnded(val winnerFactionId: Int, val reason: String) : GameEvent()
}
