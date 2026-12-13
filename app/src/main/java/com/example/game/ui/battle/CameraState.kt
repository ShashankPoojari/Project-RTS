package com.example.game.ui.battle

import androidx.compose.ui.geometry.Offset

data class CameraState(
    val x: Float = 360f,
    val y: Float = 960f,
    val zoom: Float = 0.95f
) {
    val isStrategicZoom: Boolean get() = zoom <= 0.58f

    fun screenToWorld(screenPos: Offset, viewportW: Float, viewportH: Float): Offset {
        val wx = (screenPos.x - viewportW * 0.5f) / zoom + x
        val wy = (screenPos.y - viewportH * 0.5f) / zoom + y
        return Offset(wx, wy)
    }

    fun worldToScreen(worldX: Float, worldY: Float, viewportW: Float, viewportH: Float): Offset {
        val sx = (worldX - x) * zoom + viewportW * 0.5f
        val sy = (worldY - y) * zoom + viewportH * 0.5f
        return Offset(sx, sy)
    }

    fun clamped(worldW: Float, worldH: Float, viewportW: Float, viewportH: Float): CameraState {
        val clampedZoom = zoom.coerceIn(0.32f, 1.85f)
        val halfW = (viewportW * 0.5f) / clampedZoom
        val halfH = (viewportH * 0.5f) / clampedZoom
        val cx = if (halfW * 2f >= worldW) worldW * 0.5f else x.coerceIn(halfW, worldW - halfW)
        val cy = if (halfH * 2f >= worldH) worldH * 0.5f else y.coerceIn(halfH, worldH - halfH)
        return copy(x = cx, y = cy, zoom = clampedZoom)
    }
}
