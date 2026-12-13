package com.example.game.simulation

import com.example.game.core.BalanceData
import com.example.game.core.Domain
import java.util.PriorityQueue
import kotlin.math.abs

/**
 * Grid A* pathfinder with domain-specific traversability (Ground, Hover, Air)
 * and obstacle blocking map updated whenever buildings are placed or destroyed.
 */
class Pathfinder(private val map: BattlefieldMap) {
    private val totalTiles = map.widthTiles * map.heightTiles
    private val blockedByBuilding = BooleanArray(totalTiles)
    private val gScore = FloatArray(totalTiles)
    private val cameFrom = IntArray(totalTiles)
    private val closed = BooleanArray(totalTiles)

    fun rebuildBuildingMask(buildings: List<BuildingEntity>) {
        blockedByBuilding.fill(false)
        for (i in buildings.indices) {
            val b = buildings[i]
            if (!b.isAlive) continue
            val size = b.def.tileSize
            for (dy in 0 until size) {
                for (dx in 0 until size) {
                    val tx = b.tileX + dx
                    val ty = b.tileY + dy
                    if (map.inBounds(tx, ty)) {
                        blockedByBuilding[map.index(tx, ty)] = true
                    }
                }
            }
        }
    }

    fun isTilePassable(tx: Int, ty: Int, domain: Domain, ignoreBuildings: Boolean = false): Boolean {
        if (!map.inBounds(tx, ty)) return false
        if (domain == Domain.AIR) return true
        val terrain = map.terrainAt(tx, ty)
        val terrainOk = if (domain == Domain.HOVER) terrain.hoverPassable else terrain.groundPassable
        if (!terrainOk) return false
        if (!ignoreBuildings && blockedByBuilding[map.index(tx, ty)]) return false
        return true
    }

    fun findPath(
        startWorldX: Float,
        startWorldY: Float,
        goalWorldX: Float,
        goalWorldY: Float,
        domain: Domain,
        outWaypoints: MutableList<Vec2>
    ) {
        outWaypoints.clear()
        val clampedGoalX = goalWorldX.coerceIn(16f, map.worldWidth - 16f)
        val clampedGoalY = goalWorldY.coerceIn(16f, map.worldHeight - 16f)

        if (domain == Domain.AIR) {
            outWaypoints.add(Vec2(clampedGoalX, clampedGoalY))
            return
        }

        val startTx = map.worldToTileX(startWorldX)
        val startTy = map.worldToTileY(startWorldY)
        var goalTx = map.worldToTileX(clampedGoalX)
        var goalTy = map.worldToTileY(clampedGoalY)

        // If goal tile is blocked (e.g., clicking on a building or cliff), pick nearest passable tile
        if (!isTilePassable(goalTx, goalTy, domain)) {
            val nearest = findNearestPassableTile(goalTx, goalTy, domain)
            if (nearest != null) {
                goalTx = nearest.first
                goalTy = nearest.second
            } else {
                outWaypoints.add(Vec2(clampedGoalX, clampedGoalY))
                return
            }
        }

        val startIdx = map.index(startTx, startTy)
        val goalIdx = map.index(goalTx, goalTy)
        if (startIdx == goalIdx) {
            outWaypoints.add(Vec2(clampedGoalX, clampedGoalY))
            return
        }

        gScore.fill(Float.POSITIVE_INFINITY)
        cameFrom.fill(-1)
        closed.fill(false)

        val open = PriorityQueue<Long>(64) { a, b ->
            val fa = (a ushr 20).toInt()
            val fb = (b ushr 20).toInt()
            fa.compareTo(fb)
        }

        gScore[startIdx] = 0f
        open.add(packNode(heuristic(startTx, startTy, goalTx, goalTy), startIdx))

        var expanded = 0
        val maxExpansions = 450
        var bestFallbackIdx = startIdx
        var bestFallbackH = heuristic(startTx, startTy, goalTx, goalTy)

        while (open.isNotEmpty() && expanded < maxExpansions) {
            val currentIdx = (open.poll() and 0xFFFFFL).toInt()
            if (closed[currentIdx]) continue
            closed[currentIdx] = true
            expanded++

            if (currentIdx == goalIdx) {
                reconstructPath(goalIdx, clampedGoalX, clampedGoalY, outWaypoints)
                return
            }

            val cx = currentIdx % map.widthTiles
            val cy = currentIdx / map.widthTiles
            val curH = heuristic(cx, cy, goalTx, goalTy)
            if (curH < bestFallbackH) {
                bestFallbackH = curH
                bestFallbackIdx = currentIdx
            }

            val currentG = gScore[currentIdx]
            for (d in 0 until 8) {
                val nx = cx + DIRS_X[d]
                val ny = cy + DIRS_Y[d]
                if (!map.inBounds(nx, ny)) continue
                val nIdx = map.index(nx, ny)
                if (closed[nIdx]) continue

                val isStartOrGoal = nIdx == goalIdx
                if (!isStartOrGoal && !isTilePassable(nx, ny, domain)) continue

                // Prevent corner cutting diagonally through cliffs/walls
                if (d >= 4) {
                    if (!isTilePassable(cx + DIRS_X[d], cy, domain) ||
                        !isTilePassable(cx, cy + DIRS_Y[d], domain)
                    ) continue
                }

                val stepCost = if (d < 4) 1.0f else 1.414f
                val tentativeG = currentG + stepCost
                if (tentativeG < gScore[nIdx]) {
                    cameFrom[nIdx] = currentIdx
                    gScore[nIdx] = tentativeG
                    val f = tentativeG + heuristic(nx, ny, goalTx, goalTy)
                    open.add(packNode(f, nIdx))
                }
            }
        }

        // Fallback to closest reachable tile if blocked or cap hit
        if (bestFallbackIdx != startIdx) {
            val fx = map.tileCenterX(bestFallbackIdx % map.widthTiles)
            val fy = map.tileCenterY(bestFallbackIdx / map.widthTiles)
            reconstructPath(bestFallbackIdx, fx, fy, outWaypoints)
        } else {
            outWaypoints.add(Vec2(clampedGoalX, clampedGoalY))
        }
    }

    private fun reconstructPath(endIdx: Int, exactEndX: Float, exactEndY: Float, outWaypoints: MutableList<Vec2>) {
        val raw = ArrayList<Int>(32)
        var cur = endIdx
        while (cur != -1) {
            raw.add(cur)
            cur = cameFrom[cur]
        }
        raw.reverse()

        // Waypoint thinning: keep direction changes and endpoints
        var prevDx = 0
        var prevDy = 0
        for (i in 1 until raw.size) {
            val prev = raw[i - 1]
            val curr = raw[i]
            val dx = (curr % map.widthTiles) - (prev % map.widthTiles)
            val dy = (curr / map.widthTiles) - (prev / map.widthTiles)
            val isLast = i == raw.lastIndex
            if (isLast) {
                outWaypoints.add(Vec2(exactEndX, exactEndY))
            } else if (dx != prevDx || dy != prevDy) {
                val tx = prev % map.widthTiles
                val ty = prev / map.widthTiles
                outWaypoints.add(Vec2(map.tileCenterX(tx), map.tileCenterY(ty)))
                prevDx = dx
                prevDy = dy
            }
        }
        if (outWaypoints.isEmpty()) {
            outWaypoints.add(Vec2(exactEndX, exactEndY))
        }
    }

    private fun findNearestPassableTile(tx: Int, ty: Int, domain: Domain): Pair<Int, Int>? {
        for (radius in 1..6) {
            for (dy in -radius..radius) {
                for (dx in -radius..radius) {
                    if (abs(dx) != radius && abs(dy) != radius) continue
                    val nx = tx + dx
                    val ny = ty + dy
                    if (isTilePassable(nx, ny, domain)) {
                        return nx to ny
                    }
                }
            }
        }
        return null
    }

    private fun heuristic(ax: Int, ay: Int, bx: Int, by: Int): Float {
        val dx = abs(ax - bx)
        val dy = abs(ay - by)
        return (dx + dy) + (1.414f - 2f) * minOf(dx, dy)
    }

    private fun packNode(fScore: Float, index: Int): Long {
        val fFixed = (fScore * 100f).toInt().coerceAtMost(0xFFFFFF)
        return (fFixed.toLong() shl 20) or (index.toLong() and 0xFFFFFL)
    }

    fun isAreaBuildable(tileX: Int, tileY: Int, tileSize: Int): Boolean {
        for (dy in 0 until tileSize) {
            for (dx in 0 until tileSize) {
                val tx = tileX + dx
                val ty = tileY + dy
                if (!map.inBounds(tx, ty)) return false
                if (!map.terrainAt(tx, ty).buildable) return false
                if (blockedByBuilding[map.index(tx, ty)]) return false
            }
        }
        return true
    }

    companion object {
        private val DIRS_X = intArrayOf(1, -1, 0, 0, 1, 1, -1, -1)
        private val DIRS_Y = intArrayOf(0, 0, 1, -1, 1, -1, 1, -1)
    }
}
