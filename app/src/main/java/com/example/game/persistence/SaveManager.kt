package com.example.game.persistence

import com.example.game.core.AiDifficulty
import com.example.game.core.BalanceData
import com.example.game.core.BuildingType
import com.example.game.core.FactionStats
import com.example.game.core.MapLayout
import com.example.game.core.MatchConfig
import com.example.game.core.OrderType
import com.example.game.core.UnitType
import com.example.game.core.VictoryCondition
import com.example.game.simulation.BuildingEntity
import com.example.game.simulation.FactionState
import com.example.game.simulation.ProductionQueueItem
import com.example.game.simulation.SimulationEngine
import com.example.game.simulation.UnitEntity
import com.example.game.simulation.WorldState
import com.example.game.world.MapGenerator
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SaveSlotMetadata(
    val slotId: String,
    val label: String,
    val mapLayout: String,
    val matchTimeSeconds: Float,
    val savedAtEpochMs: Long,
    val schemaVersion: Int,
    val isCorrupted: Boolean = false
)

sealed class SaveLoadResult {
    data class Success(val engine: SimulationEngine) : SaveLoadResult()
    data class Corrupted(val reason: String) : SaveLoadResult()
    data object NotFound : SaveLoadResult()
}

/**
 * Versioned local save/load system with multiple slots, automatic recovery save,
 * schema validation, and corrupted-save protection.
 */
class SaveManager(private val savesDir: File) {
    companion object {
        const val SAVE_SCHEMA_VERSION = 1
        const val RECOVERY_SLOT_ID = "autosave_recovery"
        val MANUAL_SLOTS = listOf("slot_1", "slot_2", "slot_3", "slot_4")
    }

    init {
        if (!savesDir.exists()) savesDir.mkdirs()
    }

    fun saveWorld(slotId: String, label: String, world: WorldState): Boolean {
        return try {
            val json = serializeWorld(world, label)
            val tmp = File(savesDir, "$slotId.json.tmp")
            val target = File(savesDir, "$slotId.json")
            tmp.writeText(json)
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        } catch (_: Exception) {
            false
        }
    }

    fun loadWorld(slotId: String): SaveLoadResult {
        val file = File(savesDir, "$slotId.json")
        if (!file.exists()) return SaveLoadResult.NotFound
        return try {
            val raw = file.readText()
            deserializeWorld(raw)
        } catch (e: Exception) {
            SaveLoadResult.Corrupted("Failed to read save file: ${e.message}")
        }
    }

    fun deleteSlot(slotId: String): Boolean {
        val file = File(savesDir, "$slotId.json")
        return !file.exists() || file.delete()
    }

    fun hasRecoverySave(): Boolean = File(savesDir, "$RECOVERY_SLOT_ID.json").exists()

    fun listSlotMetadata(): List<SaveSlotMetadata> {
        val allIds = listOf(RECOVERY_SLOT_ID) + MANUAL_SLOTS
        return allIds.mapNotNull { id ->
            val file = File(savesDir, "$id.json")
            if (!file.exists()) return@mapNotNull null
            try {
                val obj = JSONObject(file.readText())
                val version = obj.optInt("schemaVersion", -1)
                val cfg = obj.getJSONObject("config")
                SaveSlotMetadata(
                    slotId = id,
                    label = obj.optString("label", id),
                    mapLayout = cfg.optString("mapLayout", "MAINLAND"),
                    matchTimeSeconds = obj.optDouble("matchTimeSeconds", 0.0).toFloat(),
                    savedAtEpochMs = obj.optLong("savedAtEpochMs", file.lastModified()),
                    schemaVersion = version,
                    isCorrupted = version < 1 || version > SAVE_SCHEMA_VERSION
                )
            } catch (_: Exception) {
                SaveSlotMetadata(
                    slotId = id,
                    label = "$id (Corrupted)",
                    mapLayout = "UNKNOWN",
                    matchTimeSeconds = 0f,
                    savedAtEpochMs = file.lastModified(),
                    schemaVersion = 0,
                    isCorrupted = true
                )
            }
        }
    }

    fun serializeWorld(world: WorldState, label: String): String {
        val root = JSONObject()
        root.put("schemaVersion", SAVE_SCHEMA_VERSION)
        root.put("appVersion", "0.001-alpha")
        root.put("label", label)
        root.put("savedAtEpochMs", System.currentTimeMillis())
        root.put("matchTimeSeconds", world.matchTimeSeconds.toDouble())
        root.put("tickCount", world.tickCount)
        root.put("nextEntityId", world.nextEntityId)
        root.put("speedMultiplier", world.speedMultiplier)

        val cfg = JSONObject().apply {
            put("mapLayout", world.config.mapLayout.name)
            put("mapSeed", world.config.mapSeed)
            put("aiCount", world.config.aiCount)
            put("aiDifficulty", world.config.aiDifficulty.name)
            put("startingCredits", world.config.startingCredits)
            put("maxTechTier", world.config.maxTechTier)
            put("groundOnly", world.config.groundOnly)
            put("superweaponsEnabled", world.config.superweaponsEnabled)
            put("victoryCondition", world.config.victoryCondition.name)
            put("unitCapPerFaction", world.config.unitCapPerFaction)
            put("challengeId", world.config.challengeId ?: JSONObject.NULL)
            put("isTutorial", world.config.isTutorial)
            put("mapWidthTiles", world.config.mapWidthTiles)
            put("mapHeightTiles", world.config.mapHeightTiles)
        }
        root.put("config", cfg)

        val factionsArr = JSONArray()
        for (f in world.factions) {
            factionsArr.put(JSONObject().apply {
                put("factionId", f.factionId)
                put("name", f.name)
                put("isHuman", f.isHuman)
                put("colorArgb", f.colorArgb)
                put("credits", f.credits.toDouble())
                put("megaProjectTimer", f.megaProjectTimer.toDouble())
                put("isDefeated", f.isDefeated)
                put("creditsEarned", f.stats.creditsEarned)
                put("creditsSpent", f.stats.creditsSpent)
                put("unitsProduced", f.stats.unitsProduced)
                put("unitsLost", f.stats.unitsLost)
                put("enemyUnitsDestroyed", f.stats.enemyUnitsDestroyed)
                put("buildingsConstructed", f.stats.buildingsConstructed)
                put("buildingsDestroyed", f.stats.buildingsDestroyed)
                put("damageDealt", f.stats.damageDealt.toDouble())
                put("peakPowerGenerated", f.stats.peakPowerGenerated)
            })
        }
        root.put("factions", factionsArr)

        val unitsArr = JSONArray()
        for (u in world.units) {
            if (!u.isAlive) continue
            unitsArr.put(JSONObject().apply {
                put("id", u.id)
                put("factionId", u.factionId)
                put("type", u.type.name)
                put("x", u.x.toDouble())
                put("y", u.y.toDouble())
                put("angle", u.angle.toDouble())
                put("hp", u.hp.toDouble())
                put("orderType", u.orderType.name)
                put("targetX", u.targetX.toDouble())
                put("targetY", u.targetY.toDouble())
                put("customGroup", u.customGroupAssigned)
            })
        }
        root.put("units", unitsArr)

        val buildingsArr = JSONArray()
        for (b in world.buildings) {
            if (!b.isAlive) continue
            val qArr = JSONArray()
            for (q in b.productionQueue) {
                qArr.put(JSONObject().apply {
                    put("unitType", q.unitType.name)
                    put("remainingTime", q.remainingTime.toDouble())
                    put("totalTime", q.totalTime.toDouble())
                })
            }
            buildingsArr.put(JSONObject().apply {
                put("id", b.id)
                put("factionId", b.factionId)
                put("type", b.type.name)
                put("tileX", b.tileX)
                put("tileY", b.tileY)
                put("x", b.x.toDouble())
                put("y", b.y.toDouble())
                put("hp", b.hp.toDouble())
                put("buildProgress", b.buildProgress.toDouble())
                put("tier", b.tier)
                put("upgradingToTier", b.upgradingToTier)
                put("upgradeProgress", b.upgradeProgress.toDouble())
                put("rallyX", b.rallyX.toDouble())
                put("rallyY", b.rallyY.toDouble())
                put("shieldHp", b.shieldHp.toDouble())
                put("missileCharge", b.missileCharge.toDouble())
                put("resourceNodeId", b.resourceNodeId ?: JSONObject.NULL)
                put("queue", qArr)
            })
        }
        root.put("buildings", buildingsArr)

        val fogObj = JSONObject()
        for ((fId, bytes) in world.fogByFaction) {
            val sb = StringBuilder(bytes.size)
            for (b in bytes) sb.append(b.toInt().coerceIn(0, 2))
            fogObj.put(fId.toString(), sb.toString())
        }
        root.put("fog", fogObj)

        return root.toString()
    }

    fun deserializeWorld(rawJson: String): SaveLoadResult {
        return try {
            val root = JSONObject(rawJson)
            val version = root.optInt("schemaVersion", -1)
            if (version < 1 || version > SAVE_SCHEMA_VERSION) {
                return SaveLoadResult.Corrupted("Unsupported save schema version: $version")
            }

            val cfgObj = root.getJSONObject("config")
            val challengeIdVal = if (cfgObj.isNull("challengeId")) null else cfgObj.getInt("challengeId")
            val config = MatchConfig(
                mapLayout = MapLayout.valueOf(cfgObj.getString("mapLayout")),
                mapSeed = cfgObj.getLong("mapSeed"),
                aiCount = cfgObj.getInt("aiCount"),
                aiDifficulty = AiDifficulty.valueOf(cfgObj.getString("aiDifficulty")),
                startingCredits = cfgObj.getInt("startingCredits"),
                maxTechTier = cfgObj.getInt("maxTechTier"),
                groundOnly = cfgObj.getBoolean("groundOnly"),
                superweaponsEnabled = cfgObj.getBoolean("superweaponsEnabled"),
                victoryCondition = VictoryCondition.valueOf(cfgObj.getString("victoryCondition")),
                unitCapPerFaction = cfgObj.optInt("unitCapPerFaction", 120),
                challengeId = challengeIdVal,
                isTutorial = cfgObj.optBoolean("isTutorial", false),
                mapWidthTiles = cfgObj.optInt("mapWidthTiles", 64),
                mapHeightTiles = cfgObj.optInt("mapHeightTiles", 44)
            )

            val map = MapGenerator.generate(
                layout = config.mapLayout,
                seed = config.mapSeed,
                widthTiles = config.mapWidthTiles,
                heightTiles = config.mapHeightTiles,
                factionCount = (1 + config.aiCount).coerceIn(2, 4)
            )

            val factions = mutableListOf<FactionState>()
            val fArr = root.getJSONArray("factions")
            for (i in 0 until fArr.length()) {
                val fo = fArr.getJSONObject(i)
                val fId = fo.getInt("factionId")
                factions.add(
                    FactionState(
                        factionId = fId,
                        name = fo.getString("name"),
                        isHuman = fo.getBoolean("isHuman"),
                        colorArgb = fo.getLong("colorArgb"),
                        credits = fo.getDouble("credits").toFloat(),
                        megaProjectTimer = fo.optDouble("megaProjectTimer", 0.0).toFloat(),
                        isDefeated = fo.optBoolean("isDefeated", false),
                        stats = FactionStats(
                            factionId = fId,
                            creditsEarned = fo.optInt("creditsEarned", 0),
                            creditsSpent = fo.optInt("creditsSpent", 0),
                            unitsProduced = fo.optInt("unitsProduced", 0),
                            unitsLost = fo.optInt("unitsLost", 0),
                            enemyUnitsDestroyed = fo.optInt("enemyUnitsDestroyed", 0),
                            buildingsConstructed = fo.optInt("buildingsConstructed", 0),
                            buildingsDestroyed = fo.optInt("buildingsDestroyed", 0),
                            damageDealt = fo.optDouble("damageDealt", 0.0).toFloat(),
                            peakPowerGenerated = fo.optInt("peakPowerGenerated", 0)
                        )
                    )
                )
            }
            if (factions.isEmpty()) return SaveLoadResult.Corrupted("Save contains no factions")

            val units = mutableListOf<UnitEntity>()
            val uArr = root.getJSONArray("units")
            for (i in 0 until uArr.length()) {
                val uo = uArr.getJSONObject(i)
                val uType = UnitType.valueOf(uo.getString("type"))
                val def = BalanceData.unitDef(uType)
                units.add(
                    UnitEntity(
                        id = uo.getInt("id"),
                        factionId = uo.getInt("factionId"),
                        type = uType,
                        x = uo.getDouble("x").toFloat(),
                        y = uo.getDouble("y").toFloat(),
                        angle = uo.optDouble("angle", 0.0).toFloat(),
                        hp = uo.getDouble("hp").toFloat().coerceIn(1f, def.maxHp),
                        maxHp = def.maxHp,
                        orderType = OrderType.valueOf(uo.optString("orderType", "IDLE")),
                        targetX = uo.optDouble("targetX", uo.getDouble("x")).toFloat(),
                        targetY = uo.optDouble("targetY", uo.getDouble("y")).toFloat(),
                        customGroupAssigned = uo.optBoolean("customGroup", false)
                    )
                )
            }

            val buildings = mutableListOf<BuildingEntity>()
            val bArr = root.getJSONArray("buildings")
            for (i in 0 until bArr.length()) {
                val bo = bArr.getJSONObject(i)
                val bType = BuildingType.valueOf(bo.getString("type"))
                val def = BalanceData.buildingDef(bType)
                val nodeId = if (bo.isNull("resourceNodeId")) null else bo.getInt("resourceNodeId")
                val queue = mutableListOf<ProductionQueueItem>()
                val qArr = bo.optJSONArray("queue")
                if (qArr != null) {
                    for (qi in 0 until qArr.length()) {
                        val qo = qArr.getJSONObject(qi)
                        queue.add(
                            ProductionQueueItem(
                                unitType = UnitType.valueOf(qo.getString("unitType")),
                                remainingTime = qo.getDouble("remainingTime").toFloat(),
                                totalTime = qo.getDouble("totalTime").toFloat()
                            )
                        )
                    }
                }
                val b = BuildingEntity(
                    id = bo.getInt("id"),
                    factionId = bo.getInt("factionId"),
                    type = bType,
                    tileX = bo.getInt("tileX"),
                    tileY = bo.getInt("tileY"),
                    x = bo.getDouble("x").toFloat(),
                    y = bo.getDouble("y").toFloat(),
                    hp = bo.getDouble("hp").toFloat().coerceIn(1f, def.maxHp),
                    maxHp = def.maxHp,
                    buildProgress = bo.optDouble("buildProgress", 1.0).toFloat(),
                    tier = bo.optInt("tier", bType.tier),
                    upgradingToTier = bo.optInt("upgradingToTier", 0),
                    upgradeProgress = bo.optDouble("upgradeProgress", 0.0).toFloat(),
                    rallyX = bo.optDouble("rallyX", bo.getDouble("x") + 48.0).toFloat(),
                    rallyY = bo.optDouble("rallyY", bo.getDouble("y") + 48.0).toFloat(),
                    productionQueue = queue,
                    shieldHp = bo.optDouble("shieldHp", 0.0).toFloat(),
                    maxShieldHp = def.maxShield,
                    missileCharge = bo.optDouble("missileCharge", 0.0).toFloat(),
                    resourceNodeId = nodeId
                )
                buildings.add(b)
                if (nodeId != null) {
                    map.resourceNodes.firstOrNull { it.id == nodeId }?.occupiedByBuildingId = b.id
                }
            }

            val world = WorldState(
                config = config,
                map = map,
                factions = factions,
                units = units,
                buildings = buildings,
                nextEntityId = root.optInt("nextEntityId", 1000),
                matchTimeSeconds = root.optDouble("matchTimeSeconds", 0.0).toFloat(),
                tickCount = root.optLong("tickCount", 0L),
                speedMultiplier = root.optInt("speedMultiplier", 1).coerceIn(1, 2)
            )

            // Restore fog of war
            val fogObj = root.optJSONObject("fog")
            if (fogObj != null) {
                val totalTiles = map.widthTiles * map.heightTiles
                for (f in factions) {
                    val encoded = fogObj.optString(f.factionId.toString(), "")
                    if (encoded.length == totalTiles) {
                        val arr = ByteArray(totalTiles)
                        for (idx in 0 until totalTiles) {
                            arr[idx] = (encoded[idx] - '0').coerceIn(0, 2).toByte()
                        }
                        world.fogByFaction[f.factionId] = arr
                    }
                }
            }

            val engine = SimulationEngine(world)
            SaveLoadResult.Success(engine)
        } catch (e: Exception) {
            SaveLoadResult.Corrupted("Corrupted save data: ${e.message}")
        }
    }
}
