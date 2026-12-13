package com.example.game.ai

import com.example.game.core.AiDifficulty
import com.example.game.core.BalanceData
import com.example.game.core.BuildingType
import com.example.game.core.Domain
import com.example.game.core.OrderType
import com.example.game.core.UnitType
import com.example.game.simulation.BuildingEntity
import com.example.game.simulation.PlacementResult
import com.example.game.simulation.SimulationEngine
import com.example.game.simulation.UnitEntity
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Fair, rule-abiding RTS AI opponent.
 * Uses identical economy, construction, production queues, tech tiers, and fog-of-war visibility
 * as the human player — never spawns free units or cheats resources.
 */
class FairAiController(
    val factionId: Int,
    val difficulty: AiDifficulty,
    seed: Long
) {
    private val rng = Random(seed + factionId * 7919L)
    private var decisionTimer = rng.nextFloat() * difficulty.decisionIntervalSec
    private var scoutTimer = 8f + rng.nextFloat() * 6f
    private var lastKnownEnemyX: Float? = null
    private var lastKnownEnemyY: Float? = null
    private var observedEnemyAir = 0
    private var observedEnemyHeavy = 0
    private var observedEnemyTurrets = 0

    fun update(engine: SimulationEngine, dt: Float) {
        val world = engine.world
        if (world.isPaused || world.winnerFactionId != null) return
        val faction = world.faction(factionId) ?: return
        if (faction.isDefeated) return

        decisionTimer -= dt
        scoutTimer -= dt
        if (decisionTimer > 0f) return
        decisionTimer = difficulty.decisionIntervalSec

        // 1. Update fair intelligence strictly from currently visible enemy units/buildings
        scanVisibleEnemies(engine)

        val myBuildings = world.buildings.filter { it.factionId == factionId && it.isAlive }
        val myUnits = world.units.filter { it.factionId == factionId && it.isAlive }
        val hq = myBuildings.firstOrNull { it.type == BuildingType.HQ } ?: myBuildings.firstOrNull() ?: return

        // 2. Recovery: ensure at least 1-2 engineers exist
        val builders = myUnits.filter { it.def.isBuilder }
        val targetBuilders = if (difficulty == AiDifficulty.EASY) 1 else 2
        if (builders.size < targetBuilders && hq.type == BuildingType.HQ && hq.productionQueue.isEmpty()) {
            engine.queueUnitProduction(hq.id, UnitType.ENGINEER_TRUCK)
        }

        // 3. Base construction & Economy management
        manageBaseAndEconomy(engine, hq, myBuildings, builders)

        // 4. Factory upgrades (Tier 1 -> Tier 2 -> Tier 3)
        manageTechProgression(engine, myBuildings, faction.credits)

        // 5. Counter-aware Unit production
        manageUnitProduction(engine, myBuildings, myUnits)

        // 6. Superweapon launch if ready & enemy location scouted
        manageSuperweapon(engine, myBuildings)

        // 7. Reconnaissance
        if (scoutTimer <= 0f) {
            scoutTimer = difficulty.scoutFrequencySec
            dispatchScout(engine, myUnits)
        }

        // 8. Army coordination, defense & tactical retreat
        coordinateArmy(engine, hq, myUnits)
    }

    private fun scanVisibleEnemies(engine: SimulationEngine) {
        val world = engine.world
        var airCount = 0
        var heavyCount = 0
        var turretCount = 0

        for (u in world.units) {
            if (u.factionId != factionId && u.isAlive && world.isVisibleTo(factionId, u.x, u.y)) {
                lastKnownEnemyX = u.x
                lastKnownEnemyY = u.y
                if (u.def.domain == Domain.AIR) airCount++
                if (u.type == UnitType.HEAVY_TANK || u.type == UnitType.SIEGE_WALKER || u.type == UnitType.COLOSSUS_WALKER) {
                    heavyCount++
                }
            }
        }
        for (b in world.buildings) {
            if (b.factionId != factionId && b.isAlive && world.isVisibleTo(factionId, b.x, b.y)) {
                lastKnownEnemyX = b.x
                lastKnownEnemyY = b.y
                if (b.def.isDefense) turretCount++
            }
        }
        observedEnemyAir = airCount
        observedEnemyHeavy = heavyCount
        observedEnemyTurrets = turretCount
    }

    private fun manageBaseAndEconomy(
        engine: SimulationEngine,
        hq: BuildingEntity,
        myBuildings: List<BuildingEntity>,
        builders: List<UnitEntity>
    ) {
        val world = engine.world
        val faction = world.faction(factionId) ?: return
        val idleBuilders = builders.filter { it.orderType == OrderType.IDLE }
        if (idleBuilders.isEmpty()) return

        // Priority A: Power shortage or tight power margin
        val powerMargin = faction.powerGenerated - faction.powerConsumed
        val unfinishedGenerators = myBuildings.count { it.type == BuildingType.GENERATOR && !it.isConstructed }
        if (powerMargin < 20 && unfinishedGenerators == 0 && faction.credits >= BalanceData.buildingDef(BuildingType.GENERATOR).creditCost) {
            placeNearBase(engine, hq, BuildingType.GENERATOR, idleBuilders, 110f..210f)
            return
        }

        // Priority B: Expand extractors on explored & unoccupied resource nodes
        val extractors = myBuildings.count { it.type == BuildingType.EXTRACTOR }
        val desiredExtractors = when (difficulty) {
            AiDifficulty.EASY -> 2
            AiDifficulty.NORMAL -> 3
            AiDifficulty.HARD -> 4
            AiDifficulty.EXPERT -> 5
        }
        if (extractors < desiredExtractors && faction.credits >= BalanceData.buildingDef(BuildingType.EXTRACTOR).creditCost) {
            val openNode = world.map.resourceNodes
                .filter { !it.isRareOre && it.occupiedByBuildingId == null && world.isExploredBy(factionId, it.tileX, it.tileY) }
                .minByOrNull { (it.worldX - hq.x) * (it.worldX - hq.x) + (it.worldY - hq.y) * (it.worldY - hq.y) }
            if (openNode != null && rng.nextFloat() <= difficulty.expansionPriority) {
                engine.placeBuilding(factionId, BuildingType.EXTRACTOR, openNode.worldX, openNode.worldY, idleBuilders)
                return
            }
        }

        // Priority C: Land Factory
        val landFactories = myBuildings.count { it.type == BuildingType.LAND_FACTORY }
        val desiredLandFactories = if (difficulty == AiDifficulty.EASY) 1 else 2
        if (landFactories == 0 || (landFactories < desiredLandFactories && faction.credits >= 850)) {
            if (placeNearBase(engine, hq, BuildingType.LAND_FACTORY, idleBuilders, 130f..240f)) return
        }

        // Priority D: Air Factory (if not ground-only)
        val airFactories = myBuildings.count { it.type == BuildingType.AIR_FACTORY }
        if (!world.config.groundOnly && airFactories == 0 && landFactories >= 1 && faction.credits >= 620) {
            if (placeNearBase(engine, hq, BuildingType.AIR_FACTORY, idleBuilders, 140f..260f)) return
        }

        // Priority E: Defensive perimeter (respecting anti-turret-spam)
        val gunTurrets = myBuildings.count { it.type == BuildingType.GUN_TURRET }
        val aaTurrets = myBuildings.count { it.type == BuildingType.AA_TURRET }
        val desiredTurrets = (2 + difficulty.ordinal).coerceAtMost(5)
        if (gunTurrets < desiredTurrets && faction.credits >= 320 && rng.nextFloat() <= difficulty.defensePriority) {
            if (placeNearBase(engine, hq, BuildingType.GUN_TURRET, idleBuilders, 165f..255f)) return
        }
        if (!world.config.groundOnly && (observedEnemyAir > 0 || world.matchTimeSeconds > 180f) && aaTurrets < 2 && faction.credits >= 340) {
            if (placeNearBase(engine, hq, BuildingType.AA_TURRET, idleBuilders, 150f..240f)) return
        }

        // Priority F: Radar Array & Rare-Ore Mine for Tier 3 Colossus
        val hasRadar = myBuildings.any { it.type == BuildingType.RADAR }
        if (!hasRadar && faction.maxUnlockedTier >= 2 && faction.credits >= 400) {
            if (placeNearBase(engine, hq, BuildingType.RADAR, idleBuilders, 120f..210f)) return
        }

        if (faction.maxUnlockedTier >= 2 && !faction.hasRareOreMine && faction.credits >= BalanceData.buildingDef(BuildingType.RARE_ORE_MINE).creditCost) {
            val rareNode = world.map.resourceNodes
                .filter { it.isRareOre && it.occupiedByBuildingId == null && world.isExploredBy(factionId, it.tileX, it.tileY) }
                .minByOrNull { (it.worldX - hq.x) * (it.worldX - hq.x) + (it.worldY - hq.y) * (it.worldY - hq.y) }
            if (rareNode != null) {
                engine.placeBuilding(factionId, BuildingType.RARE_ORE_MINE, rareNode.worldX, rareNode.worldY, idleBuilders)
                return
            }
        }

        // Priority G: Shield Tower & Missile Silo in late game
        if (faction.maxUnlockedTier >= 3 && myBuildings.none { it.type == BuildingType.SHIELD_TOWER } && faction.credits >= 750) {
            if (placeNearBase(engine, hq, BuildingType.SHIELD_TOWER, idleBuilders, 110f..190f)) return
        }
        if (world.config.superweaponsEnabled && difficulty.ordinal >= AiDifficulty.HARD.ordinal &&
            faction.maxUnlockedTier >= 3 && myBuildings.none { it.type == BuildingType.MISSILE_SILO } && faction.credits >= 1800
        ) {
            placeNearBase(engine, hq, BuildingType.MISSILE_SILO, idleBuilders, 130f..220f)
        }
    }

    private fun placeNearBase(
        engine: SimulationEngine,
        hq: BuildingEntity,
        type: BuildingType,
        builders: List<UnitEntity>,
        radiusRange: ClosedFloatingPointRange<Float>
    ): Boolean {
        val map = engine.world.map
        val centerX = map.worldWidth * 0.5f
        val centerY = map.worldHeight * 0.5f
        val baseAngle = kotlin.math.atan2(centerY - hq.y, centerX - hq.x)

        repeat(10) {
            val angle = baseAngle + (rng.nextFloat() - 0.5f) * 3.8f
            val dist = radiusRange.start + rng.nextFloat() * (radiusRange.endInclusive - radiusRange.start)
            val wx = (hq.x + cos(angle) * dist).coerceIn(64f, map.worldWidth - 64f)
            val wy = (hq.y + sin(angle) * dist).coerceIn(64f, map.worldHeight - 64f)
            if (engine.validateBuildingPlacement(factionId, type, wx, wy) is PlacementResult.Valid) {
                return engine.placeBuilding(factionId, type, wx, wy, builders) != null
            }
        }
        return false
    }

    private fun manageTechProgression(
        engine: SimulationEngine,
        myBuildings: List<BuildingEntity>,
        credits: Float
    ) {
        val maxTech = engine.world.config.maxTechTier
        val landFac = myBuildings.firstOrNull { it.type == BuildingType.LAND_FACTORY && it.isConstructed && it.upgradingToTier == 0 }
        if (landFac != null) {
            if (landFac.tier == 1 && maxTech >= 2 && credits >= 680) {
                engine.startFactoryUpgrade(landFac.id)
                return
            }
            if (landFac.tier == 2 && maxTech >= 3 && credits >= 1350 && difficulty != AiDifficulty.EASY) {
                engine.startFactoryUpgrade(landFac.id)
                return
            }
        }
        val airFac = myBuildings.firstOrNull { it.type == BuildingType.AIR_FACTORY && it.isConstructed && it.upgradingToTier == 0 }
        if (airFac != null && airFac.tier == 2 && maxTech >= 3 && credits >= 1200 && difficulty.ordinal >= AiDifficulty.NORMAL.ordinal) {
            engine.startFactoryUpgrade(airFac.id)
        }
    }

    private fun manageUnitProduction(
        engine: SimulationEngine,
        myBuildings: List<BuildingEntity>,
        myUnits: List<UnitEntity>
    ) {
        val world = engine.world
        val faction = world.faction(factionId) ?: return
        if (myUnits.size >= world.config.unitCapPerFaction - 2) return

        for (fac in myBuildings) {
            if (!fac.isConstructed || fac.productionQueue.size >= 2) continue
            if (fac.type == BuildingType.LAND_FACTORY) {
                val chosen = chooseLandUnit(fac.tier, faction.hasRareOreMine, myUnits, faction.credits)
                if (chosen != null) {
                    engine.queueUnitProduction(fac.id, chosen)
                }
            } else if (fac.type == BuildingType.AIR_FACTORY && !world.config.groundOnly) {
                val chosen = chooseAirUnit(fac.tier, myUnits, faction.credits)
                if (chosen != null) {
                    engine.queueUnitProduction(fac.id, chosen)
                }
            }
        }
    }

    private fun chooseLandUnit(
        factoryTier: Int,
        hasRareOre: Boolean,
        myUnits: List<UnitEntity>,
        credits: Float
    ): UnitType? {
        // Tier 3 Mega Unit if possible
        if (factoryTier >= 3 && hasRareOre && credits >= 2400 && myUnits.none { it.type == UnitType.COLOSSUS_WALKER }) {
            return UnitType.COLOSSUS_WALKER
        }

        // Counter enemy air forces
        if (observedEnemyAir > 0 && rng.nextFloat() < difficulty.counterAwareness) {
            if (factoryTier >= 2 && credits >= 360) return UnitType.MISSILE_LAUNCHER
            if (factoryTier >= 2 && credits >= 250) return UnitType.FLAK_TRUCK
        }

        // Counter enemy turret line with artillery
        if (observedEnemyTurrets >= 2 && rng.nextFloat() < difficulty.counterAwareness) {
            if (factoryTier >= 3 && credits >= 840) return UnitType.ROCKET_BATTERY
            if (factoryTier >= 2 && credits >= 410) return UnitType.MOBILE_ARTILLERY
        }

        // Keep 1 repair vehicle with Tier 2+ armies
        if (factoryTier >= 2 && myUnits.size >= 6 && myUnits.none { it.type == UnitType.REPAIR_VEHICLE } && credits >= 280) {
            return UnitType.REPAIR_VEHICLE
        }

        // Core combat mix by tier
        val roll = rng.nextFloat()
        return when {
            factoryTier >= 3 && credits >= 880 && roll < 0.45f -> UnitType.SIEGE_WALKER
            factoryTier >= 3 && credits >= 840 && roll < 0.65f -> UnitType.ROCKET_BATTERY
            factoryTier >= 2 && credits >= 420 && roll < 0.55f -> UnitType.HEAVY_TANK
            factoryTier >= 2 && credits >= 340 && roll < 0.78f -> UnitType.HOVER_TANK
            factoryTier >= 2 && credits >= 410 && roll < 0.90f -> UnitType.MOBILE_ARTILLERY
            credits >= 190 -> UnitType.LIGHT_TANK
            credits >= 110 && myUnits.count { it.type == UnitType.SCOUT_BUGGY } < 2 -> UnitType.SCOUT_BUGGY
            else -> null
        }
    }

    private fun chooseAirUnit(factoryTier: Int, myUnits: List<UnitEntity>, credits: Float): UnitType? {
        if (myUnits.none { it.type == UnitType.SCOUT_PLANE } && credits >= 135) {
            return UnitType.SCOUT_PLANE
        }
        if (factoryTier >= 3 && credits >= 960 && rng.nextFloat() < 0.45f) {
            return UnitType.HEAVY_BOMBER
        }
        if (observedEnemyHeavy > 0 && credits >= 460 && rng.nextFloat() < 0.6f) {
            return UnitType.BOMBER
        }
        if (credits >= 390) return UnitType.GUNSHIP
        return null
    }

    private fun manageSuperweapon(engine: SimulationEngine, myBuildings: List<BuildingEntity>) {
        val silo = myBuildings.firstOrNull { it.type == BuildingType.MISSILE_SILO && it.missileCharge >= 1f } ?: return
        val tx = lastKnownEnemyX ?: return
        val ty = lastKnownEnemyY ?: return
        engine.launchSuperweapon(silo.id, tx, ty)
    }

    private fun dispatchScout(engine: SimulationEngine, myUnits: List<UnitEntity>) {
        val scout = myUnits.firstOrNull {
            (it.type == UnitType.SCOUT_PLANE || it.type == UnitType.SCOUT_BUGGY) && it.orderType == OrderType.IDLE
        } ?: return

        val map = engine.world.map
        // Scout unexplored quadrants or enemy expansion regions fairly (no omniscience)
        val targetX = rng.nextFloat() * (map.worldWidth - 160f) + 80f
        val targetY = rng.nextFloat() * (map.worldHeight - 160f) + 80f
        engine.issueMoveOrder(scout, targetX, targetY, attackMove = false)
    }

    private fun coordinateArmy(engine: SimulationEngine, hq: BuildingEntity, myUnits: List<UnitEntity>) {
        val world = engine.world
        val combatUnits = myUnits.filter { !it.def.isBuilder && !it.def.isRepairer }
        if (combatUnits.isEmpty()) return

        // Priority 1: Defend base if visible enemies are attacking near HQ
        val baseThreat = world.units.firstOrNull { enemy ->
            enemy.factionId != factionId && enemy.isAlive &&
                world.isVisibleTo(factionId, enemy.x, enemy.y) &&
                ((enemy.x - hq.x) * (enemy.x - hq.x) + (enemy.y - hq.y) * (enemy.y - hq.y)) < 360f * 360f
        }
        if (baseThreat != null) {
            engine.issueGroupMoveOrder(combatUnits, baseThreat.x, baseThreat.y, attackMove = true)
            return
        }

        // Priority 2: Retreat critically wounded expensive units back to base
        val damagedExpensive = combatUnits.filter {
            it.hp < it.maxHp * 0.25f && it.def.creditCost >= 380 && it.orderType != OrderType.RETREAT
        }
        if (damagedExpensive.isNotEmpty() && difficulty.ordinal >= AiDifficulty.NORMAL.ordinal) {
            engine.issueRetreatOrder(damagedExpensive, factionId)
        }

        // Priority 3: Coordinated attack wave once enough combat units are ready
        val readyAttackers = combatUnits.filter { it.orderType == OrderType.IDLE && it.hp > it.maxHp * 0.55f }
        if (readyAttackers.size >= difficulty.attackWaveSize) {
            val map = world.map
            val tx = lastKnownEnemyX ?: (map.worldWidth - hq.x).coerceIn(120f, map.worldWidth - 120f)
            val ty = lastKnownEnemyY ?: (map.worldHeight - hq.y).coerceIn(120f, map.worldHeight - 120f)
            engine.issueGroupMoveOrder(readyAttackers, tx, ty, attackMove = true)
        }
    }
}
