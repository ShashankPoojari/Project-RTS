package com.example.game.world

import com.example.game.core.BalanceData
import com.example.game.core.BuildingType
import com.example.game.core.MatchConfig
import com.example.game.core.PlayerSkin
import com.example.game.core.UnitType
import com.example.game.simulation.FactionState
import com.example.game.simulation.SimulationEngine
import com.example.game.simulation.UnitEntity
import com.example.game.simulation.WorldState

object MatchFactory {
    private val aiColors = listOf(0xFFEF4444L, 0xFFC084FCL, 0xFFFB923CL)
    private val aiCallsigns = listOf("IRON SYNDICATE", "COBALT LEGION", "VANGUARD CORE")

    fun createSkirmish(
        config: MatchConfig,
        playerSkin: PlayerSkin = PlayerSkin.COBALT_COMMAND
    ): SimulationEngine {
        val totalFactions = (1 + config.aiCount).coerceIn(2, 4)
        val map = MapGenerator.generate(
            layout = config.mapLayout,
            seed = config.mapSeed,
            widthTiles = config.mapWidthTiles,
            heightTiles = config.mapHeightTiles,
            factionCount = totalFactions
        )

        val factions = mutableListOf<FactionState>()
        factions.add(
            FactionState(
                factionId = 0,
                name = "COMMANDER (YOU)",
                isHuman = true,
                colorArgb = playerSkin.colorHex,
                credits = config.startingCredits.toFloat()
            )
        )
        for (i in 0 until config.aiCount.coerceIn(1, 3)) {
            factions.add(
                FactionState(
                    factionId = i + 1,
                    name = "${aiCallsigns[i]} (${config.aiDifficulty.displayName})",
                    isHuman = false,
                    colorArgb = aiColors[i],
                    credits = config.startingCredits.toFloat()
                )
            )
        }

        val world = WorldState(config = config, map = map, factions = factions)
        val engine = SimulationEngine(world)

        // Place initial HQ, 1 starting Extractor on nearest home node, 1 Engineer Truck, 1 Scout Buggy per faction
        factions.forEachIndexed { idx, faction ->
            val (sx, sy) = map.spawnPoints[idx]
            val hqX = map.tileCenterX(sx)
            val hqY = map.tileCenterY(sy)
            engine.placeBuilding(faction.factionId, BuildingType.HQ, hqX, hqY, instant = true)

            // Nearest resource node gets a starting extractor for brisk 10-20 min match pacing
            val nearestNode = map.resourceNodes
                .filter { !it.isRareOre && it.occupiedByBuildingId == null }
                .minByOrNull { (it.worldX - hqX) * (it.worldX - hqX) + (it.worldY - hqY) * (it.worldY - hqY) }
            if (nearestNode != null) {
                engine.placeBuilding(
                    faction.factionId,
                    BuildingType.EXTRACTOR,
                    nearestNode.worldX,
                    nearestNode.worldY,
                    instant = true
                )
            }

            // Starting Engineer Truck & Scout Buggy
            spawnUnitDirect(world, faction.factionId, UnitType.ENGINEER_TRUCK, hqX + 44f, hqY + 38f)
            spawnUnitDirect(world, faction.factionId, UnitType.SCOUT_BUGGY, hqX - 42f, hqY + 42f)
        }

        engine.recalculateFactionMetrics()
        return engine
    }

    fun spawnUnitDirect(
        world: WorldState,
        factionId: Int,
        type: UnitType,
        x: Float,
        y: Float
    ): UnitEntity {
        val def = BalanceData.unitDef(type)
        val unit = UnitEntity(
            id = world.allocateId(),
            factionId = factionId,
            type = type,
            x = x.coerceIn(24f, world.map.worldWidth - 24f),
            y = y.coerceIn(24f, world.map.worldHeight - 24f),
            hp = def.maxHp,
            maxHp = def.maxHp
        )
        world.units.add(unit)
        return unit
    }
}
