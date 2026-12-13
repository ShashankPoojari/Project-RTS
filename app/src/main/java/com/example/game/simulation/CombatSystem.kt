package com.example.game.simulation

import com.example.game.core.ArmorClass
import com.example.game.core.BalanceData
import com.example.game.core.BuildingType
import com.example.game.core.Domain
import com.example.game.core.GameEvent
import com.example.game.core.WeaponClass
import kotlin.math.atan2
import kotlin.math.sqrt

object CombatSystem {

    fun updateUnitCombat(
        world: WorldState,
        grid: SpatialGrid,
        dt: Float,
        emitEvent: (GameEvent) -> Unit
    ) {
        for (i in world.units.indices) {
            val unit = world.units[i]
            if (!unit.isAlive) continue
            if (unit.cooldownTimer > 0f) unit.cooldownTimer = (unit.cooldownTimer - dt).coerceAtLeast(0f)
            if (unit.muzzleFlashTimer > 0f) unit.muzzleFlashTimer = (unit.muzzleFlashTimer - dt).coerceAtLeast(0f)

            val def = unit.def
            if (def.attackDamage <= 0f || def.attackRange <= 0f) continue

            // Check current explicit target first, else acquire best visible enemy in range
            var targetUnit: UnitEntity? = null
            var targetBuilding: BuildingEntity? = null

            val explicitId = unit.targetEntityId
            if (explicitId != null) {
                val u = world.units.firstOrNull { it.id == explicitId && it.isAlive && it.factionId != unit.factionId }
                if (u != null && canUnitHitUnit(unit, u) && distSq(unit.x, unit.y, u.x, u.y) <= def.attackRange * def.attackRange) {
                    if (world.isVisibleTo(unit.factionId, u.x, u.y)) {
                        targetUnit = u
                    }
                } else {
                    val b = world.buildings.firstOrNull { it.id == explicitId && it.isAlive && it.factionId != unit.factionId }
                    if (b != null && def.canHitGround && distSq(unit.x, unit.y, b.x, b.y) <= (def.attackRange + b.def.radius) * (def.attackRange + b.def.radius)) {
                        if (world.isVisibleTo(unit.factionId, b.x, b.y)) {
                            targetBuilding = b
                        }
                    }
                }
            }

            if (targetUnit == null && targetBuilding == null) {
                val acquired = acquireTargetForUnit(world, grid, unit)
                targetUnit = acquired.first
                targetBuilding = acquired.second
            }

            if (targetUnit != null) {
                unit.turretAngle = atan2(targetUnit.y - unit.y, targetUnit.x - unit.x)
                if (unit.cooldownTimer <= 0f) {
                    fireProjectile(
                        world = world,
                        factionId = unit.factionId,
                        weapon = def.weaponClass,
                        fromX = unit.x,
                        fromY = unit.y,
                        toX = targetUnit.x,
                        toY = targetUnit.y,
                        targetId = targetUnit.id,
                        speed = def.projectileSpeed,
                        damage = def.attackDamage,
                        splash = def.splashRadius,
                        hitsAir = def.canHitAir,
                        hitsGround = def.canHitGround
                    )
                    unit.cooldownTimer = def.attackCooldown
                    unit.muzzleFlashTimer = 0.14f
                    emitEvent(GameEvent.WeaponFired(def.weaponClass, unit.x, unit.y))
                }
            } else if (targetBuilding != null) {
                unit.turretAngle = atan2(targetBuilding.y - unit.y, targetBuilding.x - unit.x)
                if (unit.cooldownTimer <= 0f) {
                    fireProjectile(
                        world = world,
                        factionId = unit.factionId,
                        weapon = def.weaponClass,
                        fromX = unit.x,
                        fromY = unit.y,
                        toX = targetBuilding.x,
                        toY = targetBuilding.y,
                        targetId = targetBuilding.id,
                        speed = def.projectileSpeed,
                        damage = def.attackDamage,
                        splash = def.splashRadius,
                        hitsAir = def.canHitAir,
                        hitsGround = def.canHitGround
                    )
                    unit.cooldownTimer = def.attackCooldown
                    unit.muzzleFlashTimer = 0.14f
                    emitEvent(GameEvent.WeaponFired(def.weaponClass, unit.x, unit.y))
                }
            }
        }
    }

    fun updateBuildingCombat(
        world: WorldState,
        grid: SpatialGrid,
        dt: Float,
        emitEvent: (GameEvent) -> Unit
    ) {
        for (i in world.buildings.indices) {
            val b = world.buildings[i]
            if (!b.isAlive || !b.isConstructed) continue
            if (b.muzzleFlashTimer > 0f) b.muzzleFlashTimer = (b.muzzleFlashTimer - dt).coerceAtLeast(0f)

            val def = b.def
            val faction = world.faction(b.factionId)
            val efficiency = faction?.powerEfficiency ?: 1f

            // Regenerate Shield Tower dome
            if (b.type == BuildingType.SHIELD_TOWER && b.maxShieldHp > 0f) {
                val regen = def.shieldRegenPerSec * efficiency * dt
                b.shieldHp = (b.shieldHp + regen).coerceAtMost(b.maxShieldHp)
            }

            if (def.attackDamage <= 0f || def.attackRange <= 0f) continue
            if (b.cooldownTimer > 0f) {
                b.cooldownTimer = (b.cooldownTimer - dt * efficiency).coerceAtLeast(0f)
            }
            if (b.cooldownTimer > 0f) continue

            var bestTarget: UnitEntity? = null
            var bestScore = Float.NEGATIVE_INFINITY
            val range = def.attackRange

            grid.forEachUnitInRange(b.x, b.y, range) { enemy ->
                if (enemy.factionId != b.factionId && enemy.isAlive) {
                    val isAir = enemy.def.domain == Domain.AIR
                    val canHit = (isAir && def.canHitAir) || (!isAir && def.canHitGround)
                    if (canHit && world.isVisibleTo(b.factionId, enemy.x, enemy.y)) {
                        val mult = BalanceData.counterMultiplier(def.weaponClass, enemy.def.armorClass)
                        val dist = sqrt(distSq(b.x, b.y, enemy.x, enemy.y))
                        val score = mult * 100f - dist * 0.25f
                        if (score > bestScore) {
                            bestScore = score
                            bestTarget = enemy
                        }
                    }
                }
            }

            val target = bestTarget ?: continue
            b.turretAngle = atan2(target.y - b.y, target.x - b.x)
            fireProjectile(
                world = world,
                factionId = b.factionId,
                weapon = def.weaponClass,
                fromX = b.x,
                fromY = b.y,
                toX = target.x,
                toY = target.y,
                targetId = target.id,
                speed = def.projectileSpeed,
                damage = def.attackDamage,
                splash = 0f,
                hitsAir = def.canHitAir,
                hitsGround = def.canHitGround
            )
            b.cooldownTimer = def.attackCooldown
            b.muzzleFlashTimer = 0.14f
            emitEvent(GameEvent.WeaponFired(def.weaponClass, b.x, b.y))
        }
    }

    fun updateProjectiles(
        world: WorldState,
        grid: SpatialGrid,
        dt: Float,
        onBuildingDestroyed: (BuildingEntity) -> Unit,
        emitEvent: (GameEvent) -> Unit
    ) {
        for (i in world.projectilePool.indices) {
            val p = world.projectilePool[i]
            if (!p.active) continue

            // Homing update for anti-air / direct unit targets
            if (p.targetEntityId != null && !p.isNuke && p.splashRadius <= 18f) {
                val tracked = world.units.firstOrNull { it.id == p.targetEntityId && it.isAlive }
                if (tracked != null) {
                    p.targetX = tracked.x
                    p.targetY = tracked.y
                }
            }

            val dx = p.targetX - p.x
            val dy = p.targetY - p.y
            val dist = sqrt(dx * dx + dy * dy)
            val step = p.speed * dt

            if (dist <= step || dist < 6f) {
                p.x = p.targetX
                p.y = p.targetY
                detonateProjectile(world, grid, p, onBuildingDestroyed, emitEvent)
                p.active = false
            } else {
                p.x += (dx / dist) * step
                p.y += (dy / dist) * step
                val totalDist = sqrt(distSq(p.startX, p.startY, p.targetX, p.targetY)).coerceAtLeast(1f)
                val traveled = sqrt(distSq(p.startX, p.startY, p.x, p.y))
                p.flightProgress = (traveled / totalDist).coerceIn(0f, 1f)
            }
        }
    }

    private fun detonateProjectile(
        world: WorldState,
        grid: SpatialGrid,
        p: ProjectileEntity,
        onBuildingDestroyed: (BuildingEntity) -> Unit,
        emitEvent: (GameEvent) -> Unit
    ) {
        val attackerFaction = world.faction(p.factionId)
        val impactRadius = if (p.splashRadius > 0f) p.splashRadius else 20f

        if (p.isNuke) {
            world.spawnEffect {
                type = EffectType.NUKE_BLAST
                x = p.x
                y = p.y
                radius = p.splashRadius
                duration = 1.6f
                colorArgb = 0xFFFF6B35
            }
            emitEvent(GameEvent.Explosion(p.splashRadius, p.x, p.y, isNuke = true))
        } else if (p.splashRadius >= 20f || p.weaponClass == WeaponClass.MEGA_BEAM) {
            world.spawnEffect {
                type = EffectType.EXPLOSION
                x = p.x
                y = p.y
                radius = p.splashRadius.coerceAtLeast(18f)
                duration = 0.45f
                colorArgb = if (p.weaponClass == WeaponClass.MEGA_BEAM) 0xFFE879F9 else 0xFFF5A623
            }
            emitEvent(GameEvent.Explosion(impactRadius, p.x, p.y, isNuke = false))
        } else {
            world.spawnEffect {
                type = EffectType.MUZZLE
                x = p.x
                y = p.y
                radius = 10f
                duration = 0.22f
                colorArgb = 0xFFFBBF24
            }
        }

        if (p.splashRadius <= 0f && !p.isNuke) {
            // Single target hit (no friendly fire!)
            val hitUnit = world.units.firstOrNull {
                it.id == p.targetEntityId && it.isAlive && it.factionId != p.factionId
            }
            if (hitUnit != null) {
                applyDamageToUnit(world, hitUnit, p.damage, p.weaponClass, attackerFaction, emitEvent)
                return
            }
            val hitBuilding = world.buildings.firstOrNull {
                it.id == p.targetEntityId && it.isAlive && it.factionId != p.factionId
            }
            if (hitBuilding != null) {
                applyDamageToBuilding(world, hitBuilding, p.damage, p.weaponClass, attackerFaction, onBuildingDestroyed, emitEvent)
                return
            }
        }

        // Splash damage (explicitly avoids friendly fire as specified in GDD!)
        val hitR = impactRadius
        grid.forEachUnitInRange(p.x, p.y, hitR + 18f) { unit ->
            if (unit.factionId != p.factionId && unit.isAlive) {
                val isAir = unit.def.domain == Domain.AIR
                val canHit = p.isNuke || (isAir && p.hitsAir) || (!isAir && p.hitsGround)
                if (canHit) {
                    val d = sqrt(distSq(p.x, p.y, unit.x, unit.y))
                    if (d <= hitR + unit.def.radius) {
                        val falloff = (1f - (d / (hitR + unit.def.radius)) * 0.55f).coerceIn(0.35f, 1f)
                        applyDamageToUnit(world, unit, p.damage * falloff, p.weaponClass, attackerFaction, emitEvent)
                    }
                }
            }
        }

        if (p.hitsGround || p.isNuke) {
            grid.forEachBuildingInRange(p.x, p.y, hitR + 36f) { b ->
                if (b.factionId != p.factionId && b.isAlive) {
                    val d = sqrt(distSq(p.x, p.y, b.x, b.y))
                    if (d <= hitR + b.def.radius) {
                        val falloff = (1f - (d / (hitR + b.def.radius)) * 0.45f).coerceIn(0.45f, 1f)
                        applyDamageToBuilding(world, b, p.damage * falloff, p.weaponClass, attackerFaction, onBuildingDestroyed, emitEvent)
                    }
                }
            }
        }
    }

    private fun absorbWithNearbyShield(world: WorldState, defenderFactionId: Int, x: Float, y: Float, damage: Float): Float {
        var remaining = damage
        for (i in world.buildings.indices) {
            val tower = world.buildings[i]
            if (tower.factionId != defenderFactionId || !tower.isAlive || !tower.isConstructed) continue
            if (tower.type != BuildingType.SHIELD_TOWER || tower.shieldHp <= 0f) continue
            val r = tower.def.shieldRadius
            if (distSq(tower.x, tower.y, x, y) <= r * r) {
                val absorbed = minOf(tower.shieldHp, remaining)
                tower.shieldHp -= absorbed
                remaining -= absorbed
                world.spawnEffect {
                    type = EffectType.SHIELD_HIT
                    this.x = x
                    this.y = y
                    radius = 18f
                    duration = 0.25f
                    colorArgb = 0xFF38BDF8
                }
                if (remaining <= 0.1f) return 0f
            }
        }
        return remaining
    }

    private fun applyDamageToUnit(
        world: WorldState,
        target: UnitEntity,
        rawDamage: Float,
        weapon: WeaponClass,
        attackerFaction: FactionState?,
        emitEvent: (GameEvent) -> Unit
    ) {
        val def = target.def
        val calculated = BalanceData.calculateDamage(rawDamage, weapon, def.armor, def.armorClass)
        val postShield = absorbWithNearbyShield(world, target.factionId, target.x, target.y, calculated)
        if (postShield <= 0f) return

        target.hp -= postShield
        attackerFaction?.stats?.let { it.damageDealt += postShield }

        if (target.hp <= 0f) {
            target.hp = 0f
            attackerFaction?.stats?.let { it.enemyUnitsDestroyed++ }
            world.faction(target.factionId)?.stats?.let { it.unitsLost++ }
            world.spawnEffect {
                type = EffectType.EXPLOSION
                x = target.x
                y = target.y
                radius = def.radius * 2.1f
                duration = 0.55f
                colorArgb = 0xFFEF4444
            }
            emitEvent(GameEvent.Explosion(def.radius * 2f, target.x, target.y, isNuke = false))
        }
    }

    private fun applyDamageToBuilding(
        world: WorldState,
        target: BuildingEntity,
        rawDamage: Float,
        weapon: WeaponClass,
        attackerFaction: FactionState?,
        onBuildingDestroyed: (BuildingEntity) -> Unit,
        emitEvent: (GameEvent) -> Unit
    ) {
        val def = target.def
        val calculated = BalanceData.calculateDamage(rawDamage, weapon, def.armor, ArmorClass.STRUCTURE)
        val postShield = absorbWithNearbyShield(world, target.factionId, target.x, target.y, calculated)
        if (postShield <= 0f) return

        target.hp -= postShield
        attackerFaction?.stats?.let { it.damageDealt += postShield }

        if (target.hp <= 0f) {
            target.hp = 0f
            attackerFaction?.stats?.let { it.buildingsDestroyed++ }
            world.spawnEffect {
                type = EffectType.EXPLOSION
                x = target.x
                y = target.y
                radius = def.radius * 1.9f
                duration = 0.75f
                colorArgb = 0xFFFF7A00
            }
            emitEvent(GameEvent.Explosion(def.radius * 2f, target.x, target.y, isNuke = false))
            onBuildingDestroyed(target)
        }
    }

    private fun acquireTargetForUnit(
        world: WorldState,
        grid: SpatialGrid,
        unit: UnitEntity
    ): Pair<UnitEntity?, BuildingEntity?> {
        val def = unit.def
        val range = def.attackRange
        var bestUnit: UnitEntity? = null
        var bestUnitScore = Float.NEGATIVE_INFINITY

        grid.forEachUnitInRange(unit.x, unit.y, range + 16f) { enemy ->
            if (enemy.factionId != unit.factionId && enemy.isAlive && canUnitHitUnit(unit, enemy)) {
                val dSq = distSq(unit.x, unit.y, enemy.x, enemy.y)
                if (dSq <= (range + enemy.def.radius) * (range + enemy.def.radius) &&
                    world.isVisibleTo(unit.factionId, enemy.x, enemy.y)
                ) {
                    val mult = BalanceData.counterMultiplier(def.weaponClass, enemy.def.armorClass)
                    val score = mult * 100f - sqrt(dSq) * 0.25f
                    if (score > bestUnitScore) {
                        bestUnitScore = score
                        bestUnit = enemy
                    }
                }
            }
        }
        if (bestUnit != null) return bestUnit to null

        if (!def.canHitGround) return null to null

        var bestBuilding: BuildingEntity? = null
        var bestBuildingScore = Float.NEGATIVE_INFINITY
        grid.forEachBuildingInRange(unit.x, unit.y, range + 36f) { b ->
            if (b.factionId != unit.factionId && b.isAlive) {
                val dSq = distSq(unit.x, unit.y, b.x, b.y)
                if (dSq <= (range + b.def.radius) * (range + b.def.radius) &&
                    world.isVisibleTo(unit.factionId, b.x, b.y)
                ) {
                    val priority = when {
                        b.def.isDefense && b.def.attackDamage > 0f -> 140f
                        b.type == BuildingType.HQ -> 125f
                        b.type == BuildingType.LAND_FACTORY || b.type == BuildingType.AIR_FACTORY -> 115f
                        else -> 90f
                    }
                    val score = priority - sqrt(dSq) * 0.2f
                    if (score > bestBuildingScore) {
                        bestBuildingScore = score
                        bestBuilding = b
                    }
                }
            }
        }
        return null to bestBuilding
    }

    fun canUnitHitUnit(attacker: UnitEntity, target: UnitEntity): Boolean {
        val def = attacker.def
        return if (target.def.domain == Domain.AIR) def.canHitAir else def.canHitGround
    }

    private fun fireProjectile(
        world: WorldState,
        factionId: Int,
        weapon: WeaponClass,
        fromX: Float,
        fromY: Float,
        toX: Float,
        toY: Float,
        targetId: Int?,
        speed: Float,
        damage: Float,
        splash: Float,
        hitsAir: Boolean,
        hitsGround: Boolean
    ) {
        if (weapon == WeaponClass.MEGA_BEAM) {
            world.spawnEffect {
                type = EffectType.BEAM
                x = fromX
                y = fromY
                endX = toX
                endY = toY
                radius = 5f
                duration = 0.25f
                colorArgb = 0xFFE879F9
            }
        }
        world.spawnProjectile {
            this.factionId = factionId
            this.weaponClass = weapon
            this.x = fromX
            this.y = fromY
            this.startX = fromX
            this.startY = fromY
            this.targetX = toX
            this.targetY = toY
            this.targetEntityId = targetId
            this.speed = speed.coerceAtLeast(160f)
            this.damage = damage
            this.splashRadius = splash
            this.hitsAir = hitsAir
            this.hitsGround = hitsGround
        }
    }

    private fun distSq(ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax
        val dy = by - ay
        return dx * dx + dy * dy
    }
}
