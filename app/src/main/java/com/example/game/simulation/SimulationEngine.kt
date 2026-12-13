package com.example.game.simulation

import com.example.game.core.BalanceData
import com.example.game.core.BuildingType
import com.example.game.core.Domain
import com.example.game.core.GameEvent
import com.example.game.core.OrderType
import com.example.game.core.UnitType
import com.example.game.core.VictoryCondition
import com.example.game.core.WeaponClass
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Deterministic fixed-timestep RTS simulation engine.
 * Strict separation from rendering and UI: consumes commands and emits GameEvents.
 */
class SimulationEngine(val world: WorldState) {
    companion object {
        const val FIXED_DT = 0.05f // 20 Hz simulation tick
    }

    val spatialGrid = SpatialGrid(world.map.worldWidth, world.map.worldHeight)
    val pathfinder = Pathfinder(world.map)

    private val pendingEvents = mutableListOf<GameEvent>()
    private var pathMaskDirty = true
    private var fogTickCounter = 0

    init {
        pathfinder.rebuildBuildingMask(world.buildings)
        spatialGrid.rebuild(world.units, world.buildings)
        recalculateFactionMetrics()
        FogOfWarSystem.updateFog(world)
    }

    fun drainEvents(): List<GameEvent> {
        if (pendingEvents.isEmpty()) return emptyList()
        val copy = pendingEvents.toList()
        pendingEvents.clear()
        return copy
    }

    private fun emit(event: GameEvent) {
        pendingEvents.add(event)
    }

    /**
     * Advances simulation by one fixed step (respects pause and match end).
     */
    fun stepFixed(dt: Float = FIXED_DT) {
        if (world.isPaused || world.winnerFactionId != null) return

        world.tickCount++
        world.matchTimeSeconds += dt

        if (pathMaskDirty) {
            pathfinder.rebuildBuildingMask(world.buildings)
            pathMaskDirty = false
        }
        spatialGrid.rebuild(world.units, world.buildings)

        updateEconomyAndPower(dt)
        updateBuildings(dt)
        updateUnits(dt)
        CombatSystem.updateUnitCombat(world, spatialGrid, dt, ::emit)
        CombatSystem.updateBuildingCombat(world, spatialGrid, dt, ::emit)
        CombatSystem.updateProjectiles(world, spatialGrid, dt, ::handleBuildingDestroyed, ::emit)
        updateVisualEffects(dt)

        // Cleanup dead entities
        cleanupDeadEntities()

        // Fog of war refresh every 4 ticks (5 Hz) for smooth mobile performance
        fogTickCounter++
        if (fogTickCounter >= 4) {
            fogTickCounter = 0
            FogOfWarSystem.updateFog(world)
        }

        evaluateVictoryConditions(dt)
    }

    private fun updateEconomyAndPower(dt: Float) {
        recalculateFactionMetrics()
        for (faction in world.factions) {
            if (faction.isDefeated) continue
            if (faction.lowPowerWarningCooldown > 0f) {
                faction.lowPowerWarningCooldown = (faction.lowPowerWarningCooldown - dt).coerceAtLeast(0f)
            }

            var incomePerSec = 0f
            for (i in world.buildings.indices) {
                val b = world.buildings[i]
                if (b.factionId == faction.factionId && b.isAlive && b.isConstructed) {
                    val base = b.def.creditIncomePerSec
                    if (base > 0f) {
                        // HQ passive recovery income always works at 100%, extractors scale slightly with power
                        incomePerSec += if (b.type == BuildingType.HQ) base else base * (0.65f + 0.35f * faction.powerEfficiency)
                    }
                }
            }
            val earned = incomePerSec * dt
            val prevInt = faction.credits.toInt()
            faction.credits += earned
            val deltaInt = faction.credits.toInt() - prevInt
            if (deltaInt > 0) faction.stats.creditsEarned += deltaInt

            if (faction.powerConsumed > faction.powerGenerated && faction.lowPowerWarningCooldown <= 0f) {
                faction.lowPowerWarningCooldown = 14f
                emit(GameEvent.LowPowerAlert(faction.factionId))
            }
        }
    }

    fun recalculateFactionMetrics() {
        for (faction in world.factions) {
            var gen = 0
            var cons = 0
            var maxTier = 1
            var hasRareOre = false

            for (i in world.buildings.indices) {
                val b = world.buildings[i]
                if (b.factionId != faction.factionId || !b.isAlive || !b.isConstructed) continue
                val delta = b.def.powerDelta
                if (delta >= 0) gen += delta else cons += -delta
                if (b.tier > maxTier) maxTier = b.tier
                if (b.type == BuildingType.RARE_ORE_MINE) hasRareOre = true
            }

            faction.powerGenerated = gen
            faction.powerConsumed = cons
            if (gen > faction.stats.peakPowerGenerated) faction.stats.peakPowerGenerated = gen
            faction.powerEfficiency = when {
                cons <= gen -> 1.0f
                gen <= 0 -> BalanceData.LOW_POWER_EFFICIENCY_FLOOR
                else -> (gen.toFloat() / cons.toFloat()).coerceIn(BalanceData.LOW_POWER_EFFICIENCY_FLOOR, 1.0f)
            }
            faction.maxUnlockedTier = maxTier.coerceAtMost(world.config.maxTechTier)
            faction.hasRareOreMine = hasRareOre
        }
    }

    private fun updateBuildings(dt: Float) {
        for (i in world.buildings.indices) {
            val b = world.buildings[i]
            if (!b.isAlive || !b.isConstructed) continue
            val faction = world.faction(b.factionId) ?: continue
            val eff = faction.powerEfficiency

            // In-place Factory upgrade progress
            if (b.upgradingToTier > b.tier) {
                val upgradeDuration = if (b.upgradingToTier == 2) 12f else 18f
                b.upgradeProgress += (dt * eff) / upgradeDuration
                if (b.upgradeProgress >= 1f) {
                    b.tier = b.upgradingToTier
                    b.upgradingToTier = 0
                    b.upgradeProgress = 0f
                    recalculateFactionMetrics()
                    if (faction.isHuman) {
                        emit(GameEvent.TacticalNotice("${b.def.type.displayName} upgraded to Tier ${b.tier}"))
                    }
                }
            }

            // Missile Silo charging
            if (b.type == BuildingType.MISSILE_SILO && world.config.superweaponsEnabled) {
                if (b.missileCharge < 1f) {
                    b.missileCharge = (b.missileCharge + (dt * eff) / BalanceData.MISSILE_CHARGE_TIME_SEC).coerceAtMost(1f)
                    if (b.missileCharge >= 1f && faction.isHuman) {
                        emit(GameEvent.TacticalNotice("BALLISTIC MISSILE READY — SELECT SILO TO LAUNCH"))
                    }
                }
            }

            // Unit Production queue
            if (b.productionQueue.isNotEmpty()) {
                val current = b.productionQueue[0]
                current.remainingTime -= dt * eff
                if (current.remainingTime <= 0f) {
                    val currentUnitCount = world.units.count { it.factionId == b.factionId && it.isAlive }
                    if (currentUnitCount < world.config.unitCapPerFaction) {
                        b.productionQueue.removeAt(0)
                        spawnUnitFromBuilding(b, current.unitType)
                    } else {
                        current.remainingTime = 0.25f // Wait until pop cap frees up
                    }
                }
            }
        }
    }

    private fun spawnUnitFromBuilding(factory: BuildingEntity, unitType: UnitType): UnitEntity {
        val def = BalanceData.unitDef(unitType)
        val angleToRally = atan2(factory.rallyY - factory.y, factory.rallyX - factory.x)
        val spawnDist = factory.def.radius + def.radius + 8f
        val sx = (factory.x + cos(angleToRally) * spawnDist).coerceIn(24f, world.map.worldWidth - 24f)
        val sy = (factory.y + sin(angleToRally) * spawnDist).coerceIn(24f, world.map.worldHeight - 24f)

        val unit = UnitEntity(
            id = world.allocateId(),
            factionId = factory.factionId,
            type = unitType,
            x = sx,
            y = sy,
            angle = angleToRally,
            turretAngle = angleToRally,
            hp = def.maxHp,
            maxHp = def.maxHp
        )
        world.units.add(unit)
        world.faction(factory.factionId)?.stats?.let { it.unitsProduced++ }

        // Automatically move to factory rally point
        val dRally = sqrt((factory.rallyX - sx) * (factory.rallyX - sx) + (factory.rallyY - sy) * (factory.rallyY - sy))
        if (dRally > 20f) {
            issueMoveOrder(unit, factory.rallyX, factory.rallyY, attackMove = !def.isBuilder)
        }
        emit(GameEvent.UnitCompleted(factory.factionId, unitType, sx, sy))
        return unit
    }

    private fun updateUnits(dt: Float) {
        for (i in world.units.indices) {
            val u = world.units[i]
            if (!u.isAlive) continue
            val def = u.def

            // Builder / Repairer autonomous or ordered behavior
            if (def.isBuilder || def.isRepairer) {
                if (handleBuilderOrRepairer(u, dt)) continue
            }

            // Target tracking for ATTACK_TARGET
            if (u.orderType == OrderType.ATTACK_TARGET && u.targetEntityId != null) {
                val enemyUnit = world.units.firstOrNull { it.id == u.targetEntityId && it.isAlive }
                val enemyBuilding = if (enemyUnit == null) {
                    world.buildings.firstOrNull { it.id == u.targetEntityId && it.isAlive }
                } else null

                if (enemyUnit == null && enemyBuilding == null) {
                    u.orderType = OrderType.IDLE
                    u.targetEntityId = null
                } else {
                    val tx = enemyUnit?.x ?: enemyBuilding!!.x
                    val ty = enemyUnit?.y ?: enemyBuilding!!.y
                    val extraRadius = enemyBuilding?.def?.radius ?: (enemyUnit?.def?.radius ?: 0f)
                    val dist = sqrt((tx - u.x) * (tx - u.x) + (ty - u.y) * (ty - u.y))
                    if (dist <= def.attackRange * 0.92f + extraRadius) {
                        u.waypoints.clear()
                    } else {
                        u.pathRecalcTimer -= dt
                        if (u.pathRecalcTimer <= 0f || u.waypoints.isEmpty()) {
                            pathfinder.findPath(u.x, u.y, tx, ty, def.domain, u.waypoints)
                            u.pathRecalcTimer = 0.75f
                        }
                    }
                }
            }

            // Attack-move stops to engage visible enemy in range
            if (u.orderType == OrderType.ATTACK_MOVE && def.attackDamage > 0f) {
                var enemyInSight = false
                spatialGrid.forEachUnitInRange(u.x, u.y, def.attackRange * 0.95f) { other ->
                    if (other.factionId != u.factionId && other.isAlive && CombatSystem.canUnitHitUnit(u, other) &&
                        world.isVisibleTo(u.factionId, other.x, other.y)
                    ) {
                        enemyInSight = true
                    }
                }
                if (!enemyInSight && def.canHitGround) {
                    spatialGrid.forEachBuildingInRange(u.x, u.y, def.attackRange + 24f) { b ->
                        if (b.factionId != u.factionId && b.isAlive && world.isVisibleTo(u.factionId, b.x, b.y)) {
                            enemyInSight = true
                        }
                    }
                }
                if (enemyInSight) continue
            }

            if (u.orderType == OrderType.HOLD_POSITION) continue

            moveUnitAlongWaypoints(u, dt)
        }

        // Soft separation so units don't stack completely on one pixel
        applyUnitSeparation(dt)
    }

    private fun handleBuilderOrRepairer(u: UnitEntity, dt: Float): Boolean {
        val def = u.def
        // 1. Active construction order
        if (def.isBuilder && u.orderType == OrderType.BUILD && u.buildBuildingId != null) {
            val site = world.buildings.firstOrNull { it.id == u.buildBuildingId && it.isAlive }
            if (site == null || site.isConstructed) {
                u.buildBuildingId = null
                u.orderType = OrderType.IDLE
                u.waypoints.clear()
                return false
            }
            val dist = sqrt((site.x - u.x) * (site.x - u.x) + (site.y - u.y) * (site.y - u.y))
            if (dist <= def.buildRange + site.def.radius) {
                u.waypoints.clear()
                u.turretAngle = atan2(site.y - u.y, site.x - u.x)
                val progressStep = (dt * def.buildPower) / site.def.buildTime.coerceAtLeast(1f)
                site.buildProgress = (site.buildProgress + progressStep).coerceAtMost(1f)
                site.hp = (site.hp + site.maxHp * progressStep).coerceAtMost(site.maxHp)
                if (world.tickCount % 5L == 0L) {
                    world.spawnEffect {
                        type = EffectType.BUILD_SPARK
                        x = u.x
                        y = u.y
                        endX = site.x
                        endY = site.y
                        radius = 4f
                        duration = 0.2f
                        colorArgb = 0xFF38BDF8
                    }
                }
                if (site.buildProgress >= 1f) {
                    site.buildProgress = 1f
                    site.hp = site.maxHp
                    recalculateFactionMetrics()
                    world.faction(site.factionId)?.stats?.let { it.buildingsConstructed++ }
                    emit(GameEvent.BuildingCompleted(site.factionId, site.type, site.x, site.y))
                    u.buildBuildingId = null
                    u.orderType = OrderType.IDLE
                }
                return true
            } else {
                if (u.waypoints.isEmpty()) {
                    pathfinder.findPath(u.x, u.y, site.x, site.y, def.domain, u.waypoints)
                }
                moveUnitAlongWaypoints(u, dt)
                return true
            }
        }

        // 2. Auto-assist nearby unconstructed buildings for idle engineers
        if (def.isBuilder && u.orderType == OrderType.IDLE) {
            var nearestSite: BuildingEntity? = null
            var bestDist = def.buildRange + 90f
            spatialGrid.forEachBuildingInRange(u.x, u.y, bestDist) { b ->
                if (b.factionId == u.factionId && b.isAlive && !b.isConstructed) {
                    val d = sqrt((b.x - u.x) * (b.x - u.x) + (b.y - u.y) * (b.y - u.y))
                    if (d < bestDist) {
                        bestDist = d
                        nearestSite = b
                    }
                }
            }
            if (nearestSite != null) {
                u.orderType = OrderType.BUILD
                u.buildBuildingId = nearestSite!!.id
                return true
            }
        }

        // 3. Auto-repair nearby damaged friendly units or structures
        if (def.isRepairer && (u.orderType == OrderType.IDLE || u.orderType == OrderType.REPAIR || u.orderType == OrderType.HOLD_POSITION)) {
            val repairRange = maxOf(def.buildRange, def.attackRange, 130f)
            var repaired = false
            spatialGrid.forEachUnitInRange(u.x, u.y, repairRange) { ally ->
                if (!repaired && ally.factionId == u.factionId && ally.id != u.id && ally.isAlive && ally.hp < ally.maxHp) {
                    ally.hp = (ally.hp + def.repairRate * dt).coerceAtMost(ally.maxHp)
                    u.turretAngle = atan2(ally.y - u.y, ally.x - u.x)
                    if (world.tickCount % 4L == 0L) {
                        world.spawnEffect {
                            type = EffectType.BEAM
                            x = u.x
                            y = u.y
                            endX = ally.x
                            endY = ally.y
                            radius = 3f
                            duration = 0.22f
                            colorArgb = 0xFF22C55E
                        }
                    }
                    repaired = true
                }
            }
            if (!repaired) {
                spatialGrid.forEachBuildingInRange(u.x, u.y, repairRange + 24f) { b ->
                    if (!repaired && b.factionId == u.factionId && b.isAlive && b.isConstructed && b.hp < b.maxHp) {
                        b.hp = (b.hp + def.repairRate * dt).coerceAtMost(b.maxHp)
                        u.turretAngle = atan2(b.y - u.y, b.x - u.x)
                        if (world.tickCount % 4L == 0L) {
                            world.spawnEffect {
                                type = EffectType.BEAM
                                x = u.x
                                y = u.y
                                endX = b.x
                                endY = b.y
                                radius = 3f
                                duration = 0.22f
                                colorArgb = 0xFF22C55E
                            }
                        }
                        repaired = true
                    }
                }
            }
            if (repaired) return true
        }
        return false
    }

    private fun moveUnitAlongWaypoints(u: UnitEntity, dt: Float) {
        if (u.waypoints.isEmpty()) {
            if (u.orderType == OrderType.PATROL) {
                // Swap patrol endpoints
                val nextX = u.patrolOriginX
                val nextY = u.patrolOriginY
                u.patrolOriginX = u.targetX
                u.patrolOriginY = u.targetY
                u.targetX = nextX
                u.targetY = nextY
                pathfinder.findPath(u.x, u.y, u.targetX, u.targetY, u.def.domain, u.waypoints)
            } else if (u.orderType == OrderType.MOVE || u.orderType == OrderType.ATTACK_MOVE || u.orderType == OrderType.RETREAT) {
                u.orderType = OrderType.IDLE
            }
            return
        }

        val wp = u.waypoints[0]
        val dx = wp.x - u.x
        val dy = wp.y - u.y
        val dist = sqrt(dx * dx + dy * dy)
        val def = u.def

        if (dist <= 10f) {
            u.waypoints.removeAt(0)
            u.stuckTimer = 0f
            return
        }

        val desiredAngle = atan2(dy, dx)
        u.angle = rotateTowards(u.angle, desiredAngle, def.turnSpeed * dt)
        val step = def.speed * dt
        val moveX = u.x + (dx / dist) * minOf(step, dist)
        val moveY = u.y + (dy / dist) * minOf(step, dist)

        val nextTx = world.map.worldToTileX(moveX)
        val nextTy = world.map.worldToTileY(moveY)

        if (def.domain == Domain.AIR || pathfinder.isTilePassable(nextTx, nextTy, def.domain)) {
            u.x = moveX.coerceIn(14f, world.map.worldWidth - 14f)
            u.y = moveY.coerceIn(14f, world.map.worldHeight - 14f)
            u.walkCycle += dt * 7f
        } else {
            // Re-route around newly constructed wall/building
            u.stuckTimer += dt
            if (u.stuckTimer >= 0.45f) {
                u.stuckTimer = 0f
                pathfinder.findPath(u.x, u.y, u.targetX, u.targetY, def.domain, u.waypoints)
                if (u.waypoints.isEmpty()) u.orderType = OrderType.IDLE
            }
        }

        // Unstuck detection
        val progressSq = (u.x - u.lastProgressX) * (u.x - u.lastProgressX) +
            (u.y - u.lastProgressY) * (u.y - u.lastProgressY)
        if (progressSq > 16f) {
            u.lastProgressX = u.x
            u.lastProgressY = u.y
            u.stuckTimer = 0f
        } else {
            u.stuckTimer += dt
            if (u.stuckTimer > 2.2f) {
                u.stuckTimer = 0f
                u.waypoints.clear()
                u.orderType = OrderType.IDLE
            }
        }
    }

    private fun applyUnitSeparation(dt: Float) {
        for (i in world.units.indices) {
            val a = world.units[i]
            if (!a.isAlive) continue
            val rA = a.def.radius
            var pushX = 0f
            var pushY = 0f
            spatialGrid.forEachUnitInRange(a.x, a.y, rA * 2.4f) { b ->
                if (b.id != a.id && b.isAlive && (a.def.domain == Domain.AIR) == (b.def.domain == Domain.AIR)) {
                    val dx = a.x - b.x
                    val dy = a.y - b.y
                    val minSep = rA + b.def.radius + 2f
                    val dSq = dx * dx + dy * dy
                    if (dSq > 0.01f && dSq < minSep * minSep) {
                        val d = sqrt(dSq)
                        val overlap = (minSep - d) / minSep
                        pushX += (dx / d) * overlap * 42f * dt
                        pushY += (dy / d) * overlap * 42f * dt
                    }
                }
            }
            if (pushX != 0f || pushY != 0f) {
                val nx = (a.x + pushX).coerceIn(14f, world.map.worldWidth - 14f)
                val ny = (a.y + pushY).coerceIn(14f, world.map.worldHeight - 14f)
                if (a.def.domain == Domain.AIR ||
                    pathfinder.isTilePassable(world.map.worldToTileX(nx), world.map.worldToTileY(ny), a.def.domain)
                ) {
                    a.x = nx
                    a.y = ny
                }
            }
        }
    }

    private fun updateVisualEffects(dt: Float) {
        for (i in world.effectPool.indices) {
            val e = world.effectPool[i]
            if (!e.active) continue
            e.age += dt
            if (e.age >= e.duration) {
                e.active = false
            }
        }
    }

    private fun handleBuildingDestroyed(b: BuildingEntity) {
        pathMaskDirty = true
        // Free resource node if extractor/mine was destroyed
        b.resourceNodeId?.let { nodeId ->
            world.map.resourceNodes.firstOrNull { it.id == nodeId }?.occupiedByBuildingId = null
        }
        b.productionQueue.clear()
    }

    private fun cleanupDeadEntities() {
        world.units.removeAll { !it.isAlive }
        val removedBuilding = world.buildings.removeAll { !it.isAlive }
        if (removedBuilding) {
            pathMaskDirty = true
            recalculateFactionMetrics()
        }
    }

    private fun evaluateVictoryConditions(dt: Float) {
        // Skip standard victory checks when a custom Challenge script handles its own completion
        if (world.config.challengeId != null || world.config.isTutorial) return

        val condition = world.config.victoryCondition

        // Mark defeated factions
        for (faction in world.factions) {
            if (faction.isDefeated) continue
            val hasHq = world.buildings.any { it.factionId == faction.factionId && it.isAlive && it.type == BuildingType.HQ }
            val hasAnyEntity = world.buildings.any { it.factionId == faction.factionId && it.isAlive } ||
                world.units.any { it.factionId == faction.factionId && it.isAlive }

            when (condition) {
                VictoryCondition.ASSASSINATION -> if (!hasHq) faction.isDefeated = true
                VictoryCondition.ELIMINATION, VictoryCondition.ARMS_RACE, VictoryCondition.MEGA_PROJECT -> {
                    if (!hasAnyEntity) faction.isDefeated = true
                }
            }
        }

        // Check special victory conditions
        if (condition == VictoryCondition.ARMS_RACE) {
            for (faction in world.factions) {
                if (faction.isDefeated) continue
                val combatUnits = world.units.count { it.factionId == faction.factionId && it.isAlive && !it.def.isBuilder }
                if (faction.maxUnlockedTier >= 3 && combatUnits >= BalanceData.ARMS_RACE_REQUIRED_UNITS) {
                    finishMatch(faction.factionId, "${faction.name} achieved Tier 3 Arms Race supremacy!")
                    return
                }
            }
        } else if (condition == VictoryCondition.MEGA_PROJECT) {
            for (faction in world.factions) {
                if (faction.isDefeated) continue
                val hasColossus = world.units.any {
                    it.factionId == faction.factionId && it.isAlive && it.type == UnitType.COLOSSUS_WALKER
                }
                if (hasColossus) {
                    faction.megaProjectTimer += dt
                    if (faction.megaProjectTimer >= BalanceData.MEGA_PROJECT_HOLD_SECONDS) {
                        finishMatch(faction.factionId, "${faction.name} sustained the Colossus Mega Project!")
                        return
                    }
                } else {
                    faction.megaProjectTimer = 0f
                }
            }
        }

        val aliveFactions = world.factions.filter { !it.isDefeated }
        if (aliveFactions.size == 1) {
            val winner = aliveFactions[0]
            val reason = when (condition) {
                VictoryCondition.ASSASSINATION -> "Enemy Command HQ neutralized."
                VictoryCondition.ELIMINATION -> "All hostile forces eliminated."
                VictoryCondition.ARMS_RACE -> "All opponents defeated before Arms Race completion."
                VictoryCondition.MEGA_PROJECT -> "All opponents defeated before Mega Project completion."
            }
            finishMatch(winner.factionId, reason)
        } else if (aliveFactions.isEmpty()) {
            finishMatch(-1, "Mutual annihilation.")
        }
    }

    fun finishMatch(winnerFactionId: Int, reason: String) {
        if (world.winnerFactionId != null) return
        world.winnerFactionId = winnerFactionId
        world.victoryReason = reason
        emit(GameEvent.MatchEnded(winnerFactionId, reason))
    }

    // =========================================================================
    // PUBLIC COMMAND API (works even while paused in single-player!)
    // =========================================================================

    fun issueMoveOrder(unit: UnitEntity, targetX: Float, targetY: Float, attackMove: Boolean = false) {
        if (!unit.isAlive) return
        unit.orderType = if (attackMove) OrderType.ATTACK_MOVE else OrderType.MOVE
        unit.targetX = targetX.coerceIn(16f, world.map.worldWidth - 16f)
        unit.targetY = targetY.coerceIn(16f, world.map.worldHeight - 16f)
        unit.targetEntityId = null
        unit.buildBuildingId = null
        pathfinder.findPath(unit.x, unit.y, unit.targetX, unit.targetY, unit.def.domain, unit.waypoints)
    }

    fun issueGroupMoveOrder(units: List<UnitEntity>, targetX: Float, targetY: Float, attackMove: Boolean = false) {
        if (units.isEmpty()) return
        val cols = kotlin.math.ceil(sqrt(units.size.toDouble())).toInt().coerceAtLeast(1)
        val spacing = 28f
        units.forEachIndexed { idx, unit ->
            val col = idx % cols
            val row = idx / cols
            val ox = (col - (cols - 1) / 2f) * spacing
            val oy = (row - ((units.size - 1) / cols) / 2f) * spacing
            issueMoveOrder(unit, targetX + ox, targetY + oy, attackMove)
        }
        world.spawnEffect {
            type = EffectType.ORDER_PING
            x = targetX
            y = targetY
            radius = 22f
            duration = 0.55f
            colorArgb = if (attackMove) 0xFFEF4444 else 0xFF38BDF8
        }
    }

    fun issueAttackOrder(units: List<UnitEntity>, targetEntityId: Int, targetX: Float, targetY: Float) {
        for (u in units) {
            if (!u.isAlive || u.def.attackDamage <= 0f) continue
            u.orderType = OrderType.ATTACK_TARGET
            u.targetEntityId = targetEntityId
            u.targetX = targetX
            u.targetY = targetY
            u.buildBuildingId = null
            pathfinder.findPath(u.x, u.y, targetX, targetY, u.def.domain, u.waypoints)
        }
        world.spawnEffect {
            type = EffectType.ORDER_PING
            x = targetX
            y = targetY
            radius = 24f
            duration = 0.5f
            colorArgb = 0xFFEF4444
        }
    }

    fun issuePatrolOrder(units: List<UnitEntity>, targetX: Float, targetY: Float) {
        for (u in units) {
            if (!u.isAlive) continue
            u.orderType = OrderType.PATROL
            u.patrolOriginX = u.x
            u.patrolOriginY = u.y
            u.targetX = targetX
            u.targetY = targetY
            u.targetEntityId = null
            pathfinder.findPath(u.x, u.y, targetX, targetY, u.def.domain, u.waypoints)
        }
    }

    fun issueStopOrder(units: List<UnitEntity>) {
        for (u in units) {
            u.orderType = OrderType.IDLE
            u.waypoints.clear()
            u.targetEntityId = null
            u.buildBuildingId = null
        }
    }

    fun issueHoldOrder(units: List<UnitEntity>) {
        for (u in units) {
            u.orderType = OrderType.HOLD_POSITION
            u.waypoints.clear()
            u.targetEntityId = null
        }
    }

    fun issueRetreatOrder(units: List<UnitEntity>, factionId: Int) {
        val hq = world.buildings.firstOrNull { it.factionId == factionId && it.isAlive && it.type == BuildingType.HQ }
            ?: world.buildings.firstOrNull { it.factionId == factionId && it.isAlive }
            ?: return
        issueGroupMoveOrder(units, hq.x, hq.y + 44f, attackMove = false)
        units.forEach { it.orderType = OrderType.RETREAT }
    }

    fun setFactoryRallyPoint(buildingId: Int, x: Float, y: Float) {
        val b = world.buildings.firstOrNull { it.id == buildingId && it.isAlive } ?: return
        b.rallyX = x.coerceIn(24f, world.map.worldWidth - 24f)
        b.rallyY = y.coerceIn(24f, world.map.worldHeight - 24f)
        world.spawnEffect {
            type = EffectType.ORDER_PING
            this.x = b.rallyX
            this.y = b.rallyY
            radius = 18f
            duration = 0.6f
            colorArgb = 0xFFF5A623
        }
    }

    /**
     * Validates building placement including terrain, resource pools, tech tier, and anti-turret-spam rules.
     */
    fun validateBuildingPlacement(
        factionId: Int,
        type: BuildingType,
        worldX: Float,
        worldY: Float
    ): PlacementResult {
        val faction = world.faction(factionId) ?: return PlacementResult.Invalid("Faction not found")
        val def = BalanceData.buildingDef(type)

        if (type.tier > faction.maxUnlockedTier && type != BuildingType.AIR_FACTORY && type != BuildingType.RARE_ORE_MINE) {
            return PlacementResult.Invalid("Requires Tech Tier ${type.tier}")
        }
        if (type == BuildingType.AIR_FACTORY && world.config.groundOnly) {
            return PlacementResult.Invalid("Air forces disabled in Ground-Only match")
        }
        if (type == BuildingType.MISSILE_SILO && !world.config.superweaponsEnabled) {
            return PlacementResult.Invalid("Superweapons disabled for this match")
        }
        if (faction.credits < def.creditCost) {
            return PlacementResult.Invalid("Need ${def.creditCost} credits")
        }

        // Anti-turret-spam check
        if (def.isDefense && type != BuildingType.WALL) {
            val totalDef = world.buildings.count {
                it.factionId == factionId && it.isAlive && it.def.isDefense && it.type != BuildingType.WALL
            }
            if (totalDef >= BalanceData.MAX_TOTAL_DEFENSES_PER_FACTION) {
                return PlacementResult.Invalid("Max defense network limit (${BalanceData.MAX_TOTAL_DEFENSES_PER_FACTION}) reached")
            }
            var localDefCount = 0
            val zoneR = BalanceData.DEFENSE_ZONE_CHECK_RADIUS
            for (b in world.buildings) {
                if (b.factionId == factionId && b.isAlive && b.def.isDefense && b.type != BuildingType.WALL) {
                    val dSq = (b.x - worldX) * (b.x - worldX) + (b.y - worldY) * (b.y - worldY)
                    if (dSq <= zoneR * zoneR) localDefCount++
                }
            }
            if (localDefCount >= BalanceData.MAX_DEFENSES_PER_BUILDER_ZONE) {
                return PlacementResult.Invalid("Defense density limit reached in this sector")
            }
        }

        // Resource pool snapping for Extractor & Rare-Ore Mine
        if (def.requiresResourcePool || def.requiresRareOrePool) {
            val node = world.map.resourceNodes.firstOrNull { node ->
                node.occupiedByBuildingId == null &&
                    node.isRareOre == def.requiresRareOrePool &&
                    ((node.worldX - worldX) * (node.worldX - worldX) + (node.worldY - worldY) * (node.worldY - worldY)) <= (BalanceData.TILE_SIZE * 2.5f) * (BalanceData.TILE_SIZE * 2.5f)
            } ?: return PlacementResult.Invalid(
                if (def.requiresRareOrePool) "Place on a glowing Rare-Ore deposit" else "Place on a golden Resource pool"
            )
            val tx = (node.tileX - def.tileSize / 2).coerceIn(0, world.map.widthTiles - def.tileSize)
            val ty = (node.tileY - def.tileSize / 2).coerceIn(0, world.map.heightTiles - def.tileSize)
            return PlacementResult.Valid(tx, ty, node.worldX, node.worldY, node.id)
        }

        val tx = (world.map.worldToTileX(worldX) - def.tileSize / 2).coerceIn(0, world.map.widthTiles - def.tileSize)
        val ty = (world.map.worldToTileY(worldY) - def.tileSize / 2).coerceIn(0, world.map.heightTiles - def.tileSize)
        if (!pathfinder.isAreaBuildable(tx, ty, def.tileSize)) {
            return PlacementResult.Invalid("Blocked terrain or overlapping structure")
        }

        val cx = (tx + def.tileSize * 0.5f) * BalanceData.TILE_SIZE
        val cy = (ty + def.tileSize * 0.5f) * BalanceData.TILE_SIZE
        return PlacementResult.Valid(tx, ty, cx, cy, null)
    }

    /**
     * Places a building blueprint and automatically dispatches the nearest Engineer (or selected Engineers)
     * so players simply tap the build spot rather than manually driving engineers.
     */
    fun placeBuilding(
        factionId: Int,
        type: BuildingType,
        worldX: Float,
        worldY: Float,
        preferredBuilders: List<UnitEntity> = emptyList(),
        instant: Boolean = false
    ): BuildingEntity? {
        val faction = world.faction(factionId) ?: return null
        val def = BalanceData.buildingDef(type)
        val validation = validateBuildingPlacement(factionId, type, worldX, worldY)
        if (validation is PlacementResult.Invalid) {
            if (faction.isHuman) emit(GameEvent.TacticalNotice(validation.reason))
            return null
        }
        val valid = validation as PlacementResult.Valid

        if (!instant) {
            faction.credits -= def.creditCost
            faction.stats.creditsSpent += def.creditCost
        }

        val b = BuildingEntity(
            id = world.allocateId(),
            factionId = factionId,
            type = type,
            tileX = valid.tileX,
            tileY = valid.tileY,
            x = valid.worldX,
            y = valid.worldY,
            hp = if (instant) def.maxHp else def.maxHp * 0.15f,
            maxHp = def.maxHp,
            buildProgress = if (instant) 1f else 0.05f,
            tier = type.tier,
            rallyX = (valid.worldX + 64f).coerceIn(24f, world.map.worldWidth - 24f),
            rallyY = (valid.worldY + 48f).coerceIn(24f, world.map.worldHeight - 24f),
            shieldHp = if (instant) def.maxShield else 0f,
            maxShieldHp = def.maxShield,
            resourceNodeId = valid.resourceNodeId
        )
        world.buildings.add(b)
        valid.resourceNodeId?.let { nodeId ->
            world.map.resourceNodes.firstOrNull { it.id == nodeId }?.occupiedByBuildingId = b.id
        }
        pathMaskDirty = true
        pathfinder.rebuildBuildingMask(world.buildings)

        if (instant) {
            recalculateFactionMetrics()
            faction.stats.buildingsConstructed++
        } else {
            val builders = preferredBuilders.filter { it.isAlive && it.factionId == factionId && it.def.isBuilder }
            val assigned = if (builders.isNotEmpty()) {
                builders
            } else {
                listOfNotNull(
                    world.units
                        .filter { it.factionId == factionId && it.isAlive && it.def.isBuilder }
                        .minByOrNull { (it.x - b.x) * (it.x - b.x) + (it.y - b.y) * (it.y - b.y) }
                )
            }
            for (eng in assigned) {
                eng.orderType = OrderType.BUILD
                eng.buildBuildingId = b.id
                eng.targetX = b.x
                eng.targetY = b.y
                pathfinder.findPath(eng.x, eng.y, b.x, b.y, eng.def.domain, eng.waypoints)
            }
        }
        return b
    }

    fun queueUnitProduction(buildingId: Int, unitType: UnitType): Boolean {
        val factory = world.buildings.firstOrNull { it.id == buildingId && it.isAlive && it.isConstructed } ?: return false
        val faction = world.faction(factory.factionId) ?: return false
        val unitDef = BalanceData.unitDef(unitType)

        if (unitDef.producedBy != factory.type) return false
        if (unitType.tier > factory.tier || unitType.tier > world.config.maxTechTier) return false
        if (world.config.groundOnly && unitDef.domain == Domain.AIR) return false
        if (unitDef.requiresRareOre && !faction.hasRareOreMine) {
            if (faction.isHuman) emit(GameEvent.TacticalNotice("Colossus requires an operational Rare-Ore Mine"))
            return false
        }
        val activeAndQueued = world.units.count { it.factionId == faction.factionId && it.isAlive && it.type == unitType } +
            world.buildings.filter { it.factionId == faction.factionId && it.isAlive }
                .sumOf { b -> b.productionQueue.count { it.unitType == unitType } }
        if (activeAndQueued >= unitDef.maxPerFaction) {
            if (faction.isHuman) emit(GameEvent.TacticalNotice("Limit reached: max ${unitDef.maxPerFaction} ${unitType.displayName}"))
            return false
        }
        if (factory.productionQueue.size >= 8) return false
        if (faction.credits < unitDef.creditCost) {
            if (faction.isHuman) emit(GameEvent.TacticalNotice("Insufficient credits (need ${unitDef.creditCost})"))
            return false
        }

        faction.credits -= unitDef.creditCost
        faction.stats.creditsSpent += unitDef.creditCost
        factory.productionQueue.add(
            ProductionQueueItem(unitType, unitDef.buildTime, unitDef.buildTime)
        )
        return true
    }

    fun cancelQueuedUnit(buildingId: Int, queueIndex: Int): Boolean {
        val factory = world.buildings.firstOrNull { it.id == buildingId && it.isAlive } ?: return false
        if (queueIndex !in factory.productionQueue.indices) return false
        val removed = factory.productionQueue.removeAt(queueIndex)
        val refund = (BalanceData.unitDef(removed.unitType).creditCost * BalanceData.CANCEL_REFUND_RATIO).toInt()
        world.faction(factory.factionId)?.let { it.credits += refund }
        return true
    }

    fun startFactoryUpgrade(buildingId: Int): Boolean {
        val factory = world.buildings.firstOrNull { it.id == buildingId && it.isAlive && it.isConstructed } ?: return false
        val faction = world.faction(factory.factionId) ?: return false
        val def = factory.def
        if (factory.upgradingToTier > 0) return false
        val nextTier = factory.tier + 1
        if (nextTier > def.canUpgradeToTier || nextTier > world.config.maxTechTier) return false

        val cost = if (nextTier == 2) def.tier2UpgradeCost else def.tier3UpgradeCost
        if (faction.credits < cost) {
            if (faction.isHuman) emit(GameEvent.TacticalNotice("Need $cost credits for Tier $nextTier upgrade"))
            return false
        }
        faction.credits -= cost
        faction.stats.creditsSpent += cost
        factory.upgradingToTier = nextTier
        factory.upgradeProgress = 0f
        return true
    }

    fun launchSuperweapon(siloId: Int, targetX: Float, targetY: Float): Boolean {
        if (!world.config.superweaponsEnabled) return false
        val silo = world.buildings.firstOrNull {
            it.id == siloId && it.isAlive && it.isConstructed && it.type == BuildingType.MISSILE_SILO
        } ?: return false
        if (silo.missileCharge < 1f) return false

        silo.missileCharge = 0f
        world.spawnProjectile {
            factionId = silo.factionId
            weaponClass = WeaponClass.ARTILLERY_SHELL
            x = silo.x
            y = silo.y
            startX = silo.x
            startY = silo.y
            this.targetX = targetX.coerceIn(32f, world.map.worldWidth - 32f)
            this.targetY = targetY.coerceIn(32f, world.map.worldHeight - 32f)
            speed = BalanceData.MISSILE_FLIGHT_SPEED
            damage = BalanceData.MISSILE_DAMAGE
            splashRadius = BalanceData.MISSILE_BLAST_RADIUS
            hitsAir = true
            hitsGround = true
            isNuke = true
        }
        emit(GameEvent.SuperweaponLaunched(silo.factionId, targetX, targetY))
        emit(GameEvent.TacticalNotice("WARNING: BALLISTIC MISSILE LAUNCH DETECTED"))
        return true
    }

    private fun rotateTowards(current: Float, target: Float, maxDelta: Float): Float {
        var diff = target - current
        while (diff > PI) diff -= (2.0 * PI).toFloat()
        while (diff < -PI) diff += (2.0 * PI).toFloat()
        return if (kotlin.math.abs(diff) <= maxDelta) target else current + kotlin.math.sign(diff) * maxDelta
    }
}

sealed class PlacementResult {
    data class Valid(
        val tileX: Int,
        val tileY: Int,
        val worldX: Float,
        val worldY: Float,
        val resourceNodeId: Int?
    ) : PlacementResult()

    data class Invalid(val reason: String) : PlacementResult()
}
