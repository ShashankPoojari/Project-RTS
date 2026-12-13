package com.example.game.simulation

/**
 * Lightweight uniform spatial hash grid to accelerate targeting, unit separation,
 * and touch selection without per-frame object allocation churn.
 */
class SpatialGrid(
    worldWidth: Float,
    worldHeight: Float,
    @PublishedApi internal val cellSize: Float = 128f
) {
    @PublishedApi internal val cols: Int = kotlin.math.ceil(worldWidth / cellSize).toInt().coerceAtLeast(1)
    @PublishedApi internal val rows: Int = kotlin.math.ceil(worldHeight / cellSize).toInt().coerceAtLeast(1)
    @PublishedApi internal val unitCells: Array<MutableList<UnitEntity>> = Array(cols * rows) { ArrayList(12) }
    @PublishedApi internal val buildingCells: Array<MutableList<BuildingEntity>> = Array(cols * rows) { ArrayList(6) }

    fun rebuild(units: List<UnitEntity>, buildings: List<BuildingEntity>) {
        for (i in unitCells.indices) unitCells[i].clear()
        for (i in buildingCells.indices) buildingCells[i].clear()

        for (i in units.indices) {
            val u = units[i]
            if (!u.isAlive) continue
            val idx = cellIndex(u.x, u.y)
            unitCells[idx].add(u)
        }
        for (i in buildings.indices) {
            val b = buildings[i]
            if (!b.isAlive) continue
            val idx = cellIndex(b.x, b.y)
            buildingCells[idx].add(b)
        }
    }

    private fun cellIndex(x: Float, y: Float): Int {
        val cx = (x / cellSize).toInt().coerceIn(0, cols - 1)
        val cy = (y / cellSize).toInt().coerceIn(0, rows - 1)
        return cy * cols + cx
    }

    inline fun forEachUnitInRange(x: Float, y: Float, radius: Float, action: (UnitEntity) -> Unit) {
        val minCx = ((x - radius) / cellSize).toInt().coerceIn(0, cols - 1)
        val maxCx = ((x + radius) / cellSize).toInt().coerceIn(0, cols - 1)
        val minCy = ((y - radius) / cellSize).toInt().coerceIn(0, rows - 1)
        val maxCy = ((y + radius) / cellSize).toInt().coerceIn(0, rows - 1)
        val rSq = radius * radius

        for (cy in minCy..maxCy) {
            val rowOffset = cy * cols
            for (cx in minCx..maxCx) {
                val list = unitCells[rowOffset + cx]
                for (i in list.indices) {
                    val u = list[i]
                    val dx = u.x - x
                    val dy = u.y - y
                    if (dx * dx + dy * dy <= rSq) {
                        action(u)
                    }
                }
            }
        }
    }

    inline fun forEachBuildingInRange(x: Float, y: Float, radius: Float, action: (BuildingEntity) -> Unit) {
        val minCx = ((x - radius) / cellSize).toInt().coerceIn(0, cols - 1)
        val maxCx = ((x + radius) / cellSize).toInt().coerceIn(0, cols - 1)
        val minCy = ((y - radius) / cellSize).toInt().coerceIn(0, rows - 1)
        val maxCy = ((y + radius) / cellSize).toInt().coerceIn(0, rows - 1)
        val rSq = radius * radius

        for (cy in minCy..maxCy) {
            val rowOffset = cy * cols
            for (cx in minCx..maxCx) {
                val list = buildingCells[rowOffset + cx]
                for (i in list.indices) {
                    val b = list[i]
                    val dx = b.x - x
                    val dy = b.y - y
                    if (dx * dx + dy * dy <= rSq) {
                        action(b)
                    }
                }
            }
        }
    }
}
