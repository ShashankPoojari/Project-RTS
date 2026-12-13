package com.example.game.missions

import com.example.game.core.AiDifficulty
import com.example.game.core.BuildingType
import com.example.game.core.MapLayout
import com.example.game.core.MatchConfig
import com.example.game.core.PlayerSkin
import com.example.game.core.UnitType
import com.example.game.core.VictoryCondition
import com.example.game.simulation.SimulationEngine
import com.example.game.world.MatchFactory

data class ChallengeDefinition(
    val id: Int,
    val title: String,
    val concept: String,
    val briefing: String,
    val objectiveSummary: String,
    val mapLayout: MapLayout,
    val seed: Long,
    val difficulty: AiDifficulty,
    val parTimeSeconds: Int
)

data class ObjectiveProgress(
    val text: String,
    val isComplete: Boolean,
    val isFailed: Boolean = false,
    val rating: String = ""
)

object ChallengeCatalog {

    val allChallenges: List<ChallengeDefinition> = listOf(
        ChallengeDefinition(
            id = 1,
            title = "01. Supply Lines",
            concept = "Economy Fundamentals",
            briefing = "Establish a stable power grid and credit income before enemy scouts arrive.",
            objectiveSummary = "Operate 2 Credit Extractors, 1 Power Generator, and reach 900 Credits.",
            mapLayout = MapLayout.MAINLAND,
            seed = 1001L,
            difficulty = AiDifficulty.EASY,
            parTimeSeconds = 180
        ),
        ChallengeDefinition(
            id = 2,
            title = "02. Forward Claim",
            concept = "Resource Expansion",
            briefing = "Your home pools are not enough. Expand outward and defend your forward extractors.",
            objectiveSummary = "Operate 3 Credit Extractors simultaneously and destroy enemy raiders.",
            mapLayout = MapLayout.OUTLANDS,
            seed = 1002L,
            difficulty = AiDifficulty.EASY,
            parTimeSeconds = 240
        ),
        ChallengeDefinition(
            id = 3,
            title = "03. Iron Foundry",
            concept = "Basic Construction",
            briefing = "Bring a mechanized factory online and deploy an armored response squad.",
            objectiveSummary = "Construct a Land Factory, Gun Turret, and field 4 Light Tanks.",
            mapLayout = MapLayout.MAINLAND,
            seed = 1003L,
            difficulty = AiDifficulty.EASY,
            parTimeSeconds = 240
        ),
        ChallengeDefinition(
            id = 4,
            title = "04. Precision Command",
            concept = "Unit Selection",
            briefing = "Use tap, double-tap (same type), and two-finger box drag to coordinate a mixed assault.",
            objectiveSummary = "Destroy the enemy forward Command HQ with your strike force.",
            mapLayout = MapLayout.MAINLAND,
            seed = 1004L,
            difficulty = AiDifficulty.EASY,
            parTimeSeconds = 210
        ),
        ChallengeDefinition(
            id = 5,
            title = "05. Combined Arms",
            concept = "Control Groups",
            briefing = "Use LAND, AIR, and BLD auto-groups plus your custom group to break the enemy line.",
            objectiveSummary = "Destroy the enemy HQ using coordinated land and air detachments.",
            mapLayout = MapLayout.CENTER_POINT,
            seed = 1005L,
            difficulty = AiDifficulty.NORMAL,
            parTimeSeconds = 300
        ),
        ChallengeDefinition(
            id = 6,
            title = "06. Fog Breaker",
            concept = "Scouting & Detection",
            briefing = "Enemy forces operate behind thick fog of war. Build Radar and launch recon sweeps.",
            objectiveSummary = "Build a Radar Array, reveal the enemy base, and destroy their HQ.",
            mapLayout = MapLayout.OUTLANDS,
            seed = 1006L,
            difficulty = AiDifficulty.NORMAL,
            parTimeSeconds = 320
        ),
        ChallengeDefinition(
            id = 7,
            title = "07. Bastion Crossing",
            concept = "Defensive Positioning",
            briefing = "Hold the river crossings with Walls, Gun Turrets, and Repair support without spamming.",
            objectiveSummary = "Build 2 Gun Turrets & 2 Walls, survive 90s, and destroy the enemy assault.",
            mapLayout = MapLayout.CHOKE_POINT,
            seed = 1007L,
            difficulty = AiDifficulty.NORMAL,
            parTimeSeconds = 280
        ),
        ChallengeDefinition(
            id = 8,
            title = "08. Sky Shield",
            concept = "Anti-Air Combat",
            briefing = "Hostile Gunships and Bombers are inbound. Deploy AA Turrets and Flak Trucks immediately.",
            objectiveSummary = "Shoot down all enemy aircraft and eliminate the enemy Air Factory.",
            mapLayout = MapLayout.MAINLAND,
            seed = 1008L,
            difficulty = AiDifficulty.NORMAL,
            parTimeSeconds = 260
        ),
        ChallengeDefinition(
            id = 9,
            title = "09. Hammer Fall",
            concept = "Artillery Siege",
            briefing = "Heavy enemy turrets guard the approaches. Outrange them with Mobile Artillery.",
            objectiveSummary = "Use Mobile Artillery to dismantle enemy turrets and destroy the enemy HQ.",
            mapLayout = MapLayout.CHOKE_POINT,
            seed = 1009L,
            difficulty = AiDifficulty.NORMAL,
            parTimeSeconds = 300
        ),
        ChallengeDefinition(
            id = 10,
            title = "10. Air Superiority",
            concept = "Air Power",
            briefing = "An enemy heavy tank column lacks anti-air escort. Punish them from the skies.",
            objectiveSummary = "Field Gunships & Bombers to destroy the enemy armor column and HQ.",
            mapLayout = MapLayout.CENTER_POINT,
            seed = 1010L,
            difficulty = AiDifficulty.HARD,
            parTimeSeconds = 320
        ),
        ChallengeDefinition(
            id = 11,
            title = "11. Escalation",
            concept = "Technology Progression",
            briefing = "Upgrade your Land Factory in place through Tier 2 to Tier 3 to deploy Siege Walkers.",
            objectiveSummary = "Reach Tech Tier 3, build a Siege Walker, and destroy the enemy HQ.",
            mapLayout = MapLayout.MAINLAND,
            seed = 1011L,
            difficulty = AiDifficulty.HARD,
            parTimeSeconds = 420
        ),
        ChallengeDefinition(
            id = 12,
            title = "12. Project Colossus",
            concept = "Mega Units",
            briefing = "Secure a Rare-Ore deposit, construct a Rare-Ore Mine, and deploy the experimental Colossus Walker.",
            objectiveSummary = "Deploy the Colossus Walker and annihilate the enemy HQ.",
            mapLayout = MapLayout.CENTER_POINT,
            seed = 1012L,
            difficulty = AiDifficulty.HARD,
            parTimeSeconds = 480
        )
    )

    fun createChallengeMatch(challengeId: Int, skin: PlayerSkin): SimulationEngine {
        val def = allChallenges.firstOrNull { it.id == challengeId } ?: allChallenges.first()
        val config = MatchConfig(
            mapLayout = def.mapLayout,
            mapSeed = def.seed,
            aiCount = 1,
            aiDifficulty = def.difficulty,
            startingCredits = when (challengeId) {
                1, 2, 3 -> 900
                11, 12 -> 2000
                else -> 1400
            },
            maxTechTier = 3,
            groundOnly = challengeId in listOf(1, 2, 3, 7, 9),
            superweaponsEnabled = challengeId == 12,
            victoryCondition = VictoryCondition.ASSASSINATION,
            challengeId = challengeId
        )
        val engine = MatchFactory.createSkirmish(config, skin)
        val world = engine.world
        val playerHq = world.buildings.first { it.factionId == 0 && it.type == BuildingType.HQ }
        val enemyHq = world.buildings.first { it.factionId == 1 && it.type == BuildingType.HQ }

        // Mission-specific starting forces
        when (challengeId) {
            4 -> {
                repeat(4) { MatchFactory.spawnUnitDirect(world, 0, UnitType.LIGHT_TANK, playerHq.x + 70f + it * 24f, playerHq.y - 30f) }
                repeat(2) { MatchFactory.spawnUnitDirect(world, 0, UnitType.SCOUT_BUGGY, playerHq.x + 80f + it * 24f, playerHq.y - 68f) }
                repeat(3) { MatchFactory.spawnUnitDirect(world, 1, UnitType.LIGHT_TANK, enemyHq.x - 90f, enemyHq.y + 40f + it * 26f) }
            }
            5 -> {
                repeat(3) { MatchFactory.spawnUnitDirect(world, 0, UnitType.HEAVY_TANK, playerHq.x + 90f + it * 28f, playerHq.y - 30f) }
                repeat(2) { MatchFactory.spawnUnitDirect(world, 0, UnitType.GUNSHIP, playerHq.x + 70f + it * 30f, playerHq.y - 90f) }
                engine.placeBuilding(0, BuildingType.GENERATOR, playerHq.x - 75f, playerHq.y - 75f, instant = true)
            }
            6 -> {
                MatchFactory.spawnUnitDirect(world, 0, UnitType.SCOUT_PLANE, playerHq.x + 80f, playerHq.y - 80f)
                repeat(3) { MatchFactory.spawnUnitDirect(world, 0, UnitType.LIGHT_TANK, playerHq.x + 80f + it * 26f, playerHq.y) }
            }
            7 -> {
                MatchFactory.spawnUnitDirect(world, 0, UnitType.ENGINEER_TRUCK, playerHq.x + 90f, playerHq.y)
                MatchFactory.spawnUnitDirect(world, 0, UnitType.REPAIR_VEHICLE, playerHq.x + 115f, playerHq.y - 24f)
                repeat(3) { MatchFactory.spawnUnitDirect(world, 0, UnitType.LIGHT_TANK, playerHq.x + 140f, playerHq.y - 40f + it * 28f) }
                repeat(5) { MatchFactory.spawnUnitDirect(world, 1, UnitType.LIGHT_TANK, enemyHq.x - 120f, enemyHq.y + 40f + it * 26f) }
            }
            8 -> {
                engine.placeBuilding(0, BuildingType.GENERATOR, playerHq.x - 70f, playerHq.y - 60f, instant = true)
                repeat(3) { MatchFactory.spawnUnitDirect(world, 0, UnitType.FLAK_TRUCK, playerHq.x + 85f + it * 26f, playerHq.y - 20f) }
                repeat(2) { MatchFactory.spawnUnitDirect(world, 0, UnitType.MISSILE_LAUNCHER, playerHq.x + 85f + it * 28f, playerHq.y + 24f) }
                engine.placeBuilding(1, BuildingType.AIR_FACTORY, enemyHq.x - 110f, enemyHq.y + 80f, instant = true)
                repeat(3) { MatchFactory.spawnUnitDirect(world, 1, UnitType.GUNSHIP, enemyHq.x - 130f, enemyHq.y + 110f + it * 28f) }
                repeat(2) { MatchFactory.spawnUnitDirect(world, 1, UnitType.BOMBER, enemyHq.x - 150f, enemyHq.y + 130f + it * 28f) }
            }
            9 -> {
                repeat(3) { MatchFactory.spawnUnitDirect(world, 0, UnitType.MOBILE_ARTILLERY, playerHq.x + 95f + it * 28f, playerHq.y - 30f) }
                repeat(2) { MatchFactory.spawnUnitDirect(world, 0, UnitType.LIGHT_TANK, playerHq.x + 140f, playerHq.y - 20f + it * 32f) }
                engine.placeBuilding(1, BuildingType.GUN_TURRET, enemyHq.x - 120f, enemyHq.y + 30f, instant = true)
                engine.placeBuilding(1, BuildingType.GUN_TURRET, enemyHq.x - 95f, enemyHq.y + 95f, instant = true)
            }
            10 -> {
                engine.placeBuilding(0, BuildingType.GENERATOR, playerHq.x - 75f, playerHq.y - 50f, instant = true)
                engine.placeBuilding(0, BuildingType.AIR_FACTORY, playerHq.x + 110f, playerHq.y - 90f, instant = true)
                repeat(3) { MatchFactory.spawnUnitDirect(world, 0, UnitType.GUNSHIP, playerHq.x + 130f + it * 28f, playerHq.y - 120f) }
                repeat(2) { MatchFactory.spawnUnitDirect(world, 0, UnitType.BOMBER, playerHq.x + 130f + it * 30f, playerHq.y - 150f) }
                repeat(4) { MatchFactory.spawnUnitDirect(world, 1, UnitType.HEAVY_TANK, enemyHq.x - 110f, enemyHq.y + 40f + it * 30f) }
            }
            11 -> {
                engine.placeBuilding(0, BuildingType.GENERATOR, playerHq.x - 75f, playerHq.y - 60f, instant = true)
                engine.placeBuilding(0, BuildingType.GENERATOR, playerHq.x - 75f, playerHq.y + 10f, instant = true)
                engine.placeBuilding(0, BuildingType.LAND_FACTORY, playerHq.x + 115f, playerHq.y - 40f, instant = true)
            }
            12 -> {
                engine.placeBuilding(0, BuildingType.GENERATOR, playerHq.x - 75f, playerHq.y - 60f, instant = true)
                engine.placeBuilding(0, BuildingType.GENERATOR, playerHq.x - 75f, playerHq.y + 15f, instant = true)
                val fac = engine.placeBuilding(0, BuildingType.LAND_FACTORY, playerHq.x + 115f, playerHq.y - 40f, instant = true)
                fac?.tier = 3
                repeat(2) { MatchFactory.spawnUnitDirect(world, 0, UnitType.HEAVY_TANK, playerHq.x + 150f, playerHq.y - 60f + it * 32f) }
                MatchFactory.spawnUnitDirect(world, 0, UnitType.HEAVY_ENGINEER, playerHq.x + 95f, playerHq.y + 50f)
            }
        }
        engine.recalculateFactionMetrics()
        return engine
    }

    fun evaluateChallengeProgress(engine: SimulationEngine): ObjectiveProgress {
        val world = engine.world
        val challengeId = world.config.challengeId ?: return ObjectiveProgress("", false)
        val def = allChallenges.firstOrNull { it.id == challengeId } ?: return ObjectiveProgress("", false)

        val playerFaction = world.faction(0)
        val playerHqAlive = world.buildings.any { it.factionId == 0 && it.isAlive && it.type == BuildingType.HQ }
        if (!playerHqAlive || playerFaction == null) {
            return ObjectiveProgress("Command HQ destroyed — Mission Failed", isComplete = false, isFailed = true)
        }

        val enemyHqAlive = world.buildings.any { it.factionId == 1 && it.isAlive && it.type == BuildingType.HQ }
        val playerBuildings = world.buildings.filter { it.factionId == 0 && it.isAlive && it.isConstructed }
        val playerUnits = world.units.filter { it.factionId == 0 && it.isAlive }

        val (text, complete) = when (challengeId) {
            1 -> {
                val ext = playerBuildings.count { it.type == BuildingType.EXTRACTOR }
                val gen = playerBuildings.count { it.type == BuildingType.GENERATOR }
                val cred = playerFaction.credits.toInt()
                "Extractors $ext/2 • Generators $gen/1 • Credits $cred/900" to (ext >= 2 && gen >= 1 && cred >= 900)
            }
            2 -> {
                val ext = playerBuildings.count { it.type == BuildingType.EXTRACTOR }
                val kills = playerFaction.stats.enemyUnitsDestroyed
                "Extractors $ext/3 • Raiders eliminated $kills/2" to (ext >= 3 && kills >= 2)
            }
            3 -> {
                val fac = playerBuildings.count { it.type == BuildingType.LAND_FACTORY }
                val tur = playerBuildings.count { it.type == BuildingType.GUN_TURRET }
                val tanks = playerUnits.count { it.type == UnitType.LIGHT_TANK }
                "Factory $fac/1 • Turret $tur/1 • Light Tanks $tanks/4" to (fac >= 1 && tur >= 1 && tanks >= 4)
            }
            4, 5, 9, 10 -> {
                val msg = if (enemyHqAlive) def.objectiveSummary else "Enemy Command HQ Destroyed!"
                msg to !enemyHqAlive
            }
            6 -> {
                val radar = playerBuildings.count { it.type == BuildingType.RADAR }
                "Radar Array $radar/1 • Destroy Enemy HQ" to (radar >= 1 && !enemyHqAlive)
            }
            7 -> {
                val tur = playerBuildings.count { it.type == BuildingType.GUN_TURRET }
                val walls = playerBuildings.count { it.type == BuildingType.WALL }
                val t = world.matchTimeSeconds.toInt().coerceAtMost(90)
                "Turrets $tur/2 • Walls $walls/2 • Hold $t/90s" to (tur >= 2 && walls >= 2 && world.matchTimeSeconds >= 90f)
            }
            8 -> {
                val enemyAir = world.units.count { it.factionId == 1 && it.isAlive && it.def.domain == com.example.game.core.Domain.AIR }
                val enemyAirFac = world.buildings.count { it.factionId == 1 && it.isAlive && it.type == BuildingType.AIR_FACTORY }
                "Hostile Aircraft remaining: $enemyAir • Enemy Air Factory: $enemyAirFac" to (enemyAir == 0 && enemyAirFac == 0)
            }
            11 -> {
                val tier = playerFaction.maxUnlockedTier
                val walkers = playerUnits.count { it.type == UnitType.SIEGE_WALKER }
                "Tech Tier $tier/3 • Siege Walkers $walkers/1 • Destroy Enemy HQ" to (tier >= 3 && walkers >= 1 && !enemyHqAlive)
            }
            12 -> {
                val hasOre = playerFaction.hasRareOreMine
                val hasColossus = playerUnits.any { it.type == UnitType.COLOSSUS_WALKER }
                "Rare-Ore Mine ${if (hasOre) "1/1" else "0/1"} • Colossus ${if (hasColossus) "DEPLOYED" else "0/1"} • Destroy Enemy HQ" to (hasColossus && !enemyHqAlive)
            }
            else -> def.objectiveSummary to !enemyHqAlive
        }

        val rating = if (complete) {
            when {
                world.matchTimeSeconds <= def.parTimeSeconds -> "GOLD ★ ★ ★"
                world.matchTimeSeconds <= def.parTimeSeconds * 1.4f -> "SILVER ★ ★"
                else -> "BRONZE ★"
            }
        } else ""

        return ObjectiveProgress(text = text, isComplete = complete, rating = rating)
    }

    fun createTutorialMatch(skin: PlayerSkin): SimulationEngine {
        val config = MatchConfig(
            mapLayout = MapLayout.MAINLAND,
            mapSeed = 4242L,
            aiCount = 1,
            aiDifficulty = AiDifficulty.EASY,
            startingCredits = 1600,
            maxTechTier = 2,
            groundOnly = true,
            superweaponsEnabled = false,
            victoryCondition = VictoryCondition.ASSASSINATION,
            isTutorial = true
        )
        val engine = MatchFactory.createSkirmish(config, skin)
        val world = engine.world
        val enemyHq = world.buildings.first { it.factionId == 1 && it.type == BuildingType.HQ }
        // Keep tutorial AI passive with a small forward outpost to destroy
        enemyHq.hp = 600f
        return engine
    }

    fun evaluateTutorialStep(engine: SimulationEngine, selectedUnitCount: Int): ObjectiveProgress {
        val world = engine.world
        val playerBuildings = world.buildings.filter { it.factionId == 0 && it.isAlive && it.isConstructed }
        val playerUnits = world.units.filter { it.factionId == 0 && it.isAlive }
        val enemyHqAlive = world.buildings.any { it.factionId == 1 && it.isAlive && it.type == BuildingType.HQ }

        val extractors = playerBuildings.count { it.type == BuildingType.EXTRACTOR }
        val factories = playerBuildings.count { it.type == BuildingType.LAND_FACTORY }
        val tanks = playerUnits.count { it.type == UnitType.LIGHT_TANK }

        return when {
            extractors < 2 -> ObjectiveProgress(
                text = "STEP 1/4: Tap BUILD -> Credit Extractor, then tap a glowing gold deposit on the map.",
                isComplete = false
            )
            factories < 1 -> ObjectiveProgress(
                text = "STEP 2/4: Tap BUILD -> Land Factory, then tap open ground near your HQ.",
                isComplete = false
            )
            tanks < 2 -> ObjectiveProgress(
                text = "STEP 3/4: Tap your Land Factory, then tap Light Tank twice to train 2 tanks ($tanks/2).",
                isComplete = false
            )
            enemyHqAlive -> ObjectiveProgress(
                text = "STEP 4/4: Tap LAND group on the right edge, toggle A-MOVE, and tap the top-right minimap to destroy the Enemy HQ!",
                isComplete = false
            )
            else -> ObjectiveProgress(
                text = "TUTORIAL COMPLETE! You mastered Private Command field controls.",
                isComplete = true,
                rating = "CERTIFIED COMMANDER ★ ★ ★"
            )
        }
    }
}
