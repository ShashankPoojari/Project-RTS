package com.example.game.simulation

import com.example.game.core.BalanceData
import com.example.game.core.BuildingType
import com.example.game.core.FactionStats
import com.example.game.core.MatchConfig
import com.example.game.core.OrderType
import com.example.game.core.TerrainType
import com.example.game.core.UnitType
import com.example.game.core.WeaponClass

data class Vec2(var x: Float = 0f, var y: Float = 0f) {
    fun distSqTo(ox: Float, oy: Float): Float {
        val dx = ox - x
        val dy = oy - y
        return dx * dx + dy * dy
    }

    fun distTo(ox: Float, oy: Float): Float = kotlin.math.sqrt(distSqTo(ox, oy))
}

data class ResourceNode(
    val id: Int,
    val tileX: Int,
    val tileY: Int,
    val worldX: Float,
    val worldY: Float,
    val isRareOre: Boolean,
    var occupiedByBuildingId: Int? = null
)

data class ProductionQueueItem(
    val unitType: UnitType,
    var remainingTime: Float,
    val totalTime: Float
)

data class UnitEntity(
    val id: Int,
    val factionId: Int,
    val type: UnitType,
    var x: Float,
    var y: Float,
    var angle: Float = 0f,
    var turretAngle: Float = 0f,
    var hp: Float,
    val maxHp: Float,
    var cooldownTimer: Float = 0f,
    var orderType: OrderType = OrderType.IDLE,
    var targetX: Float = x,
    var targetY: Float = y,
    var patrolOriginX: Float = x,
    var patrolOriginY: Float = y,
    var targetEntityId: Int? = null,
    var buildBuildingId: Int? = null,
    val waypoints: MutableList<Vec2> = mutableListOf(),
    var pathRecalcTimer: Float = 0f,
    var stuckTimer: Float = 0f,
    var lastProgressX: Float = x,
    var lastProgressY: Float = y,
    var customGroupAssigned: Boolean = false,
    var muzzleFlashTimer: Float = 0f,
    var walkCycle: Float = 0f
) {
    val def get() = BalanceData.unitDef(type)
    val isAlive get() = hp > 0f
}

data class BuildingEntity(
    val id: Int,
    val factionId: Int,
    val type: BuildingType,
    val tileX: Int,
    val tileY: Int,
    val x: Float,
    val y: Float,
    var hp: Float,
    val maxHp: Float,
    var buildProgress: Float = 1f, // 0..1; 1 = operational
    var tier: Int = type.tier,
    var upgradeProgress: Float = 0f, // 0..1 when upgrading
    var upgradingToTier: Int = 0,
    var rallyX: Float = x + 64f,
    var rallyY: Float = y + 48f,
    val productionQueue: MutableList<ProductionQueueItem> = mutableListOf(),
    var cooldownTimer: Float = 0f,
    var turretAngle: Float = 0f,
    var shieldHp: Float = 0f,
    val maxShieldHp: Float = 0f,
    var missileCharge: Float = 0f, // 0..1 for Missile Silo
    var muzzleFlashTimer: Float = 0f,
    var resourceNodeId: Int? = null
) {
    val def get() = BalanceData.buildingDef(type)
    val isAlive get() = hp > 0f
    val isConstructed get() = buildProgress >= 1f
}

// Object-pooled projectile entity
data class ProjectileEntity(
    var active: Boolean = false,
    var factionId: Int = 0,
    var weaponClass: WeaponClass = WeaponClass.CANNON,
    var x: Float = 0f,
    var y: Float = 0f,
    var startX: Float = 0f,
    var startY: Float = 0f,
    var targetX: Float = 0f,
    var targetY: Float = 0f,
    var targetEntityId: Int? = null,
    var speed: Float = 250f,
    var damage: Float = 20f,
    var splashRadius: Float = 0f,
    var hitsAir: Boolean = false,
    var hitsGround: Boolean = true,
    var isNuke: Boolean = false,
    var flightProgress: Float = 0f
)

enum class EffectType {
    EXPLOSION,
    NUKE_BLAST,
    MUZZLE,
    BEAM,
    BUILD_SPARK,
    SHIELD_HIT,
    ORDER_PING
}

// Object-pooled visual effect
data class VisualEffect(
    var active: Boolean = false,
    var type: EffectType = EffectType.EXPLOSION,
    var x: Float = 0f,
    var y: Float = 0f,
    var endX: Float = 0f,
    var endY: Float = 0f,
    var radius: Float = 16f,
    var age: Float = 0f,
    var duration: Float = 0.4f,
    var colorArgb: Long = 0xFFF5A623
)

data class FactionState(
    val factionId: Int,
    val name: String,
    val isHuman: Boolean,
    val colorArgb: Long,
    var credits: Float,
    var powerGenerated: Int = 0,
    var powerConsumed: Int = 0,
    var powerEfficiency: Float = 1f,
    var maxUnlockedTier: Int = 1,
    var hasRareOreMine: Boolean = false,
    var megaProjectTimer: Float = 0f,
    var isDefeated: Boolean = false,
    var lowPowerWarningCooldown: Float = 0f,
    val stats: FactionStats = FactionStats(factionId)
)

class BattlefieldMap(
    val widthTiles: Int,
    val heightTiles: Int,
    val terrain: Array<TerrainType>,
    val resourceNodes: MutableList<ResourceNode>,
    val spawnPoints: List<Pair<Int, Int>>
) {
    val worldWidth: Float = widthTiles * BalanceData.TILE_SIZE
    val worldHeight: Float = heightTiles * BalanceData.TILE_SIZE

    fun index(tx: Int, ty: Int): Int = ty * widthTiles + tx

    fun inBounds(tx: Int, ty: Int): Boolean = tx in 0 until widthTiles && ty in 0 until heightTiles

    fun terrainAt(tx: Int, ty: Int): TerrainType {
        if (!inBounds(tx, ty)) return TerrainType.CLIFF
        return terrain[index(tx, ty)]
    }

    fun worldToTileX(wx: Float): Int = (wx / BalanceData.TILE_SIZE).toInt().coerceIn(0, widthTiles - 1)
    fun worldToTileY(wy: Float): Int = (wy / BalanceData.TILE_SIZE).toInt().coerceIn(0, heightTiles - 1)
    fun tileCenterX(tx: Int): Float = (tx + 0.5f) * BalanceData.TILE_SIZE
    fun tileCenterY(ty: Int): Float = (ty + 0.5f) * BalanceData.TILE_SIZE
}

class WorldState(
    val config: MatchConfig,
    val map: BattlefieldMap,
    val factions: MutableList<FactionState>,
    val units: MutableList<UnitEntity> = mutableListOf(),
    val buildings: MutableList<BuildingEntity> = mutableListOf(),
    val projectilePool: Array<ProjectileEntity> = Array(256) { ProjectileEntity() },
    val effectPool: Array<VisualEffect> = Array(192) { VisualEffect() },
    var nextEntityId: Int = 1,
    var matchTimeSeconds: Float = 0f,
    var tickCount: Long = 0L,
    var isPaused: Boolean = false,
    var speedMultiplier: Int = 1,
    var winnerFactionId: Int? = null,
    var victoryReason: String = "",
    // Fog of war per faction: 0 = unexplored, 1 = explored, 2 = visible
    val fogByFaction: MutableMap<Int, ByteArray> = mutableMapOf()
) {
    init {
        val totalTiles = map.widthTiles * map.heightTiles
        factions.forEach { faction ->
            if (!fogByFaction.containsKey(faction.factionId)) {
                fogByFaction[faction.factionId] = ByteArray(totalTiles)
            }
        }
    }

    fun allocateId(): Int = nextEntityId++

    fun faction(id: Int): FactionState? = factions.firstOrNull { it.factionId == id }

    fun spawnProjectile(configure: ProjectileEntity.() -> Unit) {
        val slot = projectilePool.firstOrNull { !it.active } ?: projectilePool[0]
        slot.active = true
        slot.isNuke = false
        slot.flightProgress = 0f
        slot.targetEntityId = null
        slot.configure()
    }

    fun spawnEffect(configure: VisualEffect.() -> Unit) {
        val slot = effectPool.firstOrNull { !it.active } ?: effectPool[0]
        slot.active = true
        slot.age = 0f
        slot.configure()
    }

    fun isVisibleTo(factionId: Int, worldX: Float, worldY: Float): Boolean {
        val fog = fogByFaction[factionId] ?: return true
        val tx = map.worldToTileX(worldX)
        val ty = map.worldToTileY(worldY)
        return fog[map.index(tx, ty)].toInt() == 2
    }

    fun isExploredBy(factionId: Int, tileX: Int, tileY: Int): Boolean {
        val fog = fogByFaction[factionId] ?: return true
        if (!map.inBounds(tileX, tileY)) return false
        return fog[map.index(tileX, tileY)].toInt() >= 1
    }
}
