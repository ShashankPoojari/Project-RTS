package com.example.game.ui.battle

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.game.core.TerrainType
import com.example.game.simulation.WorldState
import com.example.ui.theme.TacticalBorder

@Composable
fun MinimapCanvas(
    world: WorldState,
    camera: CameraState,
    viewportWidth: Float,
    viewportHeight: Float,
    hasUnitsSelected: Boolean,
    renderTick: Long,
    onJumpCamera: (worldX: Float, worldY: Float) -> Unit,
    onMinimapOrder: (worldX: Float, worldY: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val map = world.map
    val humanFactionId = 0

    Canvas(
        modifier = modifier
            .size(width = 148.dp, height = 102.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF070A0F))
            .border(1.5.dp, TacticalBorder, RoundedCornerShape(6.dp))
            .testTag("tactical_minimap")
            .semantics { contentDescription = "Tactical minimap" }
            .pointerInput(map.worldWidth, map.worldHeight, hasUnitsSelected) {
                detectTapGestures { offset ->
                    val wx = (offset.x / size.width).coerceIn(0f, 1f) * map.worldWidth
                    val wy = (offset.y / size.height).coerceIn(0f, 1f) * map.worldHeight
                    onJumpCamera(wx, wy)
                }
            }
            .pointerInput(map.worldWidth, map.worldHeight, hasUnitsSelected) {
                detectDragGestures(
                    onDragEnd = {},
                    onDrag = { change, _ ->
                        change.consume()
                        val wx = (change.position.x / size.width).coerceIn(0f, 1f) * map.worldWidth
                        val wy = (change.position.y / size.height).coerceIn(0f, 1f) * map.worldHeight
                        if (hasUnitsSelected) {
                            onMinimapOrder(wx, wy)
                        } else {
                            onJumpCamera(wx, wy)
                        }
                    }
                )
            }
    ) {
        // Trigger redraw when renderTick increments
        val tick = renderTick
        if (tick < 0L) return@Canvas

        val cellW = size.width / map.widthTiles
        val cellH = size.height / map.heightTiles
        val fog = world.fogByFaction[humanFactionId]

        // Sampled terrain + fog pass (step 2 for fast low-end mobile minimap rendering)
        val step = 2
        for (ty in 0 until map.heightTiles step step) {
            for (tx in 0 until map.widthTiles step step) {
                val idx = map.index(tx, ty)
                val fogVal = fog?.get(idx)?.toInt() ?: 2
                if (fogVal == 0) continue

                val base = when (map.terrain[idx]) {
                    TerrainType.PLAINS -> Color(0xFF24332A)
                    TerrainType.HIGHLAND -> Color(0xFF334237)
                    TerrainType.WATER -> Color(0xFF153E5C)
                    TerrainType.CLIFF -> Color(0xFF47433E)
                    TerrainType.ROAD -> Color(0xFF454E59)
                }
                val c = if (fogVal == 1) base.copy(alpha = 0.55f) else base
                drawRect(
                    color = c,
                    topLeft = Offset(tx * cellW, ty * cellH),
                    size = Size(cellW * step + 0.5f, cellH * step + 0.5f)
                )
            }
        }

        // Resource deposits
        for (node in map.resourceNodes) {
            if (!world.isExploredBy(humanFactionId, node.tileX, node.tileY)) continue
            val mx = (node.worldX / map.worldWidth) * size.width
            val my = (node.worldY / map.worldHeight) * size.height
            drawCircle(
                color = if (node.isRareOre) Color(0xFFE879F9) else Color(0xFFF5B723),
                radius = 2.4f,
                center = Offset(mx, my)
            )
        }

        // Buildings
        for (b in world.buildings) {
            if (!b.isAlive) continue
            if (b.factionId != humanFactionId && !world.isVisibleTo(humanFactionId, b.x, b.y)) continue
            val mx = (b.x / map.worldWidth) * size.width
            val my = (b.y / map.worldHeight) * size.height
            val color = Color(world.faction(b.factionId)?.colorArgb ?: 0xFFFFFFFF)
            drawRect(color = color, topLeft = Offset(mx - 2.5f, my - 2.5f), size = Size(5f, 5f))
        }

        // Units
        for (u in world.units) {
            if (!u.isAlive) continue
            if (u.factionId != humanFactionId && !world.isVisibleTo(humanFactionId, u.x, u.y)) continue
            val mx = (u.x / map.worldWidth) * size.width
            val my = (u.y / map.worldHeight) * size.height
            val color = Color(world.faction(u.factionId)?.colorArgb ?: 0xFFFFFFFF)
            drawCircle(color = color, radius = 1.9f, center = Offset(mx, my))
        }

        // Live Camera Viewport indicator
        if (viewportWidth > 0f && viewportHeight > 0f) {
            val viewWorldW = viewportWidth / camera.zoom
            val viewWorldH = viewportHeight / camera.zoom
            val left = ((camera.x - viewWorldW * 0.5f) / map.worldWidth) * size.width
            val top = ((camera.y - viewWorldH * 0.5f) / map.worldHeight) * size.height
            val rw = (viewWorldW / map.worldWidth) * size.width
            val rh = (viewWorldH / map.worldHeight) * size.height
            drawRect(
                color = Color.White.copy(alpha = 0.85f),
                topLeft = Offset(left.coerceIn(0f, size.width), top.coerceIn(0f, size.height)),
                size = Size(rw.coerceAtMost(size.width), rh.coerceAtMost(size.height)),
                style = Stroke(width = 1.4f)
            )
        }
    }
}
