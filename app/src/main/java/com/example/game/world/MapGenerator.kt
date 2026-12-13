package com.example.game.world

import com.example.game.core.BalanceData
import com.example.game.core.MapLayout
import com.example.game.core.TerrainType
import com.example.game.simulation.BattlefieldMap
import com.example.game.simulation.ResourceNode
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

object MapGenerator {

    fun generate(
        layout: MapLayout,
        seed: Long,
        widthTiles: Int = 64,
        heightTiles: Int = 44,
        factionCount: Int = 2
    ): BattlefieldMap {
        val rng = Random(seed)
        val terrain = Array(widthTiles * heightTiles) { TerrainType.PLAINS }

        fun setTile(tx: Int, ty: Int, type: TerrainType) {
            if (tx in 0 until widthTiles && ty in 0 until heightTiles) {
                terrain[ty * widthTiles + tx] = type
            }
        }

        fun paintBlob(cx: Int, cy: Int, rx: Float, ry: Float, type: TerrainType) {
            val minX = (cx - rx - 1).toInt().coerceAtLeast(1)
            val maxX = (cx + rx + 1).toInt().coerceAtMost(widthTiles - 2)
            val minY = (cy - ry - 1).toInt().coerceAtLeast(1)
            val maxY = (cy + ry + 1).toInt().coerceAtMost(heightTiles - 2)
            for (y in minY..maxY) {
                for (x in minX..maxX) {
                    val nx = (x - cx) / rx.coerceAtLeast(1f)
                    val ny = (y - cy) / ry.coerceAtLeast(1f)
                    val noise = (rng.nextFloat() - 0.5f) * 0.25f
                    if (nx * nx + ny * ny + noise <= 1.0f) {
                        setTile(x, y, type)
                    }
                }
            }
        }

        // Border cliffs for clean map containment
        for (x in 0 until widthTiles) {
            setTile(x, 0, TerrainType.CLIFF)
            setTile(x, heightTiles - 1, TerrainType.CLIFF)
        }
        for (y in 0 until heightTiles) {
            setTile(0, y, TerrainType.CLIFF)
            setTile(widthTiles - 1, y, TerrainType.CLIFF)
        }

        // Subtle highland patches for visual and tactical texture
        repeat(10) {
            paintBlob(
                rng.nextInt(8, widthTiles - 8),
                rng.nextInt(6, heightTiles - 6),
                rng.nextFloat() * 5f + 3f,
                rng.nextFloat() * 4f + 2.5f,
                TerrainType.HIGHLAND
            )
        }

        val midX = widthTiles / 2
        val midY = heightTiles / 2

        when (layout) {
            MapLayout.MAINLAND -> {
                // Balanced central mesas creating 3 tactical lanes (north, mid, south)
                paintBlob(midX, midY - 10, 4.5f, 3.0f, TerrainType.CLIFF)
                paintBlob(midX, midY + 10, 4.5f, 3.0f, TerrainType.CLIFF)
                // Small tactical lake in center-north & center-south (hover tanks can cross!)
                paintBlob(midX - 11, midY + 4, 3.5f, 2.8f, TerrainType.WATER)
                paintBlob(midX + 11, midY - 4, 3.5f, 2.8f, TerrainType.WATER)
                // Tactical road across the central corridor
                for (x in 8 until widthTiles - 8) {
                    setTile(x, midY, TerrainType.ROAD)
                    setTile(x, midY - 1, TerrainType.ROAD)
                }
            }
            MapLayout.CHOKE_POINT -> {
                // Wide north-south river dividing battlefield with two fortified land bridges
                for (y in 2 until heightTiles - 2) {
                    val meander = ((kotlin.math.sin(y * 0.18) * 2.5)).toInt()
                    for (dx in -2..2) {
                        setTile(midX + meander + dx, y, TerrainType.WATER)
                    }
                }
                // Carve two wide crossing bridges (upper and lower choke points)
                val bridge1Y = heightTiles / 3
                val bridge2Y = (heightTiles * 2) / 3
                for (by in listOf(bridge1Y, bridge2Y)) {
                    for (y in (by - 2)..(by + 2)) {
                        for (x in (midX - 6)..(midX + 6)) {
                            setTile(x, y, TerrainType.ROAD)
                        }
                    }
                }
                // Flanking cliffs guarding the center island
                paintBlob(midX, midY, 3.5f, 3.0f, TerrainType.CLIFF)
            }
            MapLayout.CENTER_POINT -> {
                // Elevated ring around a contested central ore basin with 4 entrances
                for (y in 4 until heightTiles - 4) {
                    for (x in 6 until widthTiles - 6) {
                        val dx = (x - midX).toFloat()
                        val dy = (y - midY).toFloat()
                        val dist = sqrt(dx * dx + dy * dy)
                        if (dist in 9.5f..12.2f) {
                            val nearEntry = abs(dx) < 3.5f || abs(dy) < 3.5f
                            if (!nearEntry) {
                                setTile(x, y, TerrainType.CLIFF)
                            }
                        } else if (dist < 9.5f) {
                            setTile(x, y, TerrainType.HIGHLAND)
                        }
                    }
                }
                // Shallow moat arcs in outer corners
                paintBlob(midX - 15, midY - 11, 4f, 2.5f, TerrainType.WATER)
                paintBlob(midX + 15, midY + 11, 4f, 2.5f, TerrainType.WATER)
            }
            MapLayout.OUTLANDS -> {
                // Scattered rocky plateaus and oasis pools
                repeat(8) {
                    val rx = rng.nextInt(12, widthTiles - 12)
                    val ry = rng.nextInt(8, heightTiles - 8)
                    val symX = widthTiles - 1 - rx
                    val symY = heightTiles - 1 - ry
                    val isWater = it % 3 == 0
                    val t = if (isWater) TerrainType.WATER else TerrainType.CLIFF
                    paintBlob(rx, ry, 3.2f, 2.4f, t)
                    paintBlob(symX, symY, 3.2f, 2.4f, t)
                }
            }
        }

        // Balanced symmetric corner spawns for up to 4 factions
        val allSpawns = listOf(
            7 to (heightTiles - 9),            // Bottom-Left (Human Player)
            (widthTiles - 9) to 7,             // Top-Right (AI 1)
            (widthTiles - 9) to (heightTiles - 9), // Bottom-Right (AI 2)
            7 to 7                             // Top-Left (AI 3)
        )
        val activeSpawns = allSpawns.take(factionCount.coerceIn(2, 4))

        // Guarantee clear buildable plateaus around every spawn
        for ((sx, sy) in activeSpawns) {
            for (dy in -6..6) {
                for (dx in -6..6) {
                    if (sx + dx in 2 until widthTiles - 2 && sy + dy in 2 until heightTiles - 2) {
                        setTile(sx + dx, sy + dy, TerrainType.PLAINS)
                    }
                }
            }
        }

        // Place symmetric resource deposits (home pools, expansion pools, and contested Rare-Ore pools)
        val nodes = mutableListOf<ResourceNode>()
        var nextNodeId = 1

        fun addResourceNode(tx: Int, ty: Int, rare: Boolean) {
            val clampedX = tx.coerceIn(3, widthTiles - 4)
            val clampedY = ty.coerceIn(3, heightTiles - 4)
            // Make sure node & 2x2 around it is buildable plains
            for (dy in -1..1) {
                for (dx in -1..1) {
                    setTile(clampedX + dx, clampedY + dy, TerrainType.PLAINS)
                }
            }
            nodes.add(
                ResourceNode(
                    id = nextNodeId++,
                    tileX = clampedX,
                    tileY = clampedY,
                    worldX = (clampedX + 0.5f) * BalanceData.TILE_SIZE,
                    worldY = (clampedY + 0.5f) * BalanceData.TILE_SIZE,
                    isRareOre = rare
                )
            )
        }

        // 2 safe home credit deposits per faction
        for ((sx, sy) in activeSpawns) {
            val dirX = if (sx < midX) 1 else -1
            val dirY = if (sy < midY) 1 else -1
            addResourceNode(sx + dirX * 5, sy, rare = false)
            addResourceNode(sx, sy + dirY * 5, rare = false)
            // Natural forward expansion deposit
            addResourceNode(sx + dirX * 13, sy + dirY * 4, rare = false)
        }

        // Contested neutral expansion pools & Rare-Ore deposits (for Colossus Walker!)
        when (layout) {
            MapLayout.CENTER_POINT -> {
                addResourceNode(midX - 2, midY, rare = true)
                addResourceNode(midX + 2, midY, rare = true)
                addResourceNode(midX, midY - 4, rare = false)
                addResourceNode(midX, midY + 4, rare = false)
            }
            MapLayout.CHOKE_POINT -> {
                addResourceNode(midX - 9, midY, rare = true)
                addResourceNode(midX + 9, midY, rare = true)
                addResourceNode(midX - 8, heightTiles / 3, rare = false)
                addResourceNode(midX + 8, (heightTiles * 2) / 3, rare = false)
            }
            else -> {
                addResourceNode(midX, midY, rare = true)
                addResourceNode(midX - 10, midY - 9, rare = false)
                addResourceNode(midX + 10, midY + 9, rare = false)
                addResourceNode(midX + 10, midY - 9, rare = true)
                addResourceNode(midX - 10, midY + 9, rare = true)
            }
        }

        return BattlefieldMap(
            widthTiles = widthTiles,
            heightTiles = heightTiles,
            terrain = terrain,
            resourceNodes = nodes,
            spawnPoints = activeSpawns
        )
    }
}
