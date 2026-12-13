package com.example.game.simulation

import com.example.game.core.BalanceData

/**
 * Computes per-faction fog of war:
 *   0 = Unexplored
 *   1 = Explored (terrain & static resource nodes visible, enemy units hidden)
 *   2 = Currently visible (live vision from units, buildings, and Radar arrays)
 */
object FogOfWarSystem {
    fun updateFog(world: WorldState) {
        val map = world.map
        val w = map.widthTiles
        val h = map.heightTiles

        for (faction in world.factions) {
            val fog = world.fogByFaction[faction.factionId] ?: continue
            // Downgrade currently visible (2) -> explored (1)
            for (i in fog.indices) {
                if (fog[i].toInt() == 2) {
                    fog[i] = 1
                }
            }
        }

        // Reveal around alive units
        for (i in world.units.indices) {
            val u = world.units[i]
            if (!u.isAlive) continue
            val fog = world.fogByFaction[u.factionId] ?: continue
            revealCircle(fog, map, w, h, u.x, u.y, u.def.sightRange)
        }

        // Reveal around alive buildings (Radar provides massive vision when powered)
        for (i in world.buildings.indices) {
            val b = world.buildings[i]
            if (!b.isAlive) continue
            val fog = world.fogByFaction[b.factionId] ?: continue
            val faction = world.faction(b.factionId)
            val baseSight = b.def.sightRange
            val effectiveSight = if (b.isConstructed && b.def.powerDelta < 0 && (faction?.powerEfficiency ?: 1f) < 0.7f) {
                baseSight * 0.65f
            } else {
                baseSight
            }
            revealCircle(fog, map, w, h, b.x, b.y, effectiveSight)
        }
    }

    private fun revealCircle(
        fog: ByteArray,
        map: BattlefieldMap,
        w: Int,
        h: Int,
        worldX: Float,
        worldY: Float,
        radiusWorld: Float
    ) {
        val tileSize = BalanceData.TILE_SIZE
        val cx = (worldX / tileSize).toInt()
        val cy = (worldY / tileSize).toInt()
        val rTiles = (radiusWorld / tileSize).toInt() + 1
        val rSq = (radiusWorld / tileSize) * (radiusWorld / tileSize)

        val minY = (cy - rTiles).coerceAtLeast(0)
        val maxY = (cy + rTiles).coerceAtMost(h - 1)
        val minX = (cx - rTiles).coerceAtLeast(0)
        val maxX = (cx + rTiles).coerceAtMost(w - 1)

        for (ty in minY..maxY) {
            val dy = ty - cy
            val dySq = dy * dy
            val rowOffset = ty * w
            for (tx in minX..maxX) {
                val dx = tx - cx
                if (dx * dx + dySq <= rSq) {
                    fog[rowOffset + tx] = 2
                }
            }
        }
    }
}
