package com.example.game.ui.battle

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.game.core.BalanceData
import com.example.game.core.BuildingType
import com.example.game.core.Domain
import com.example.game.core.GraphicsQuality
import com.example.game.core.TerrainType
import com.example.game.core.UnitType
import com.example.game.simulation.BuildingEntity
import com.example.game.simulation.EffectType
import com.example.game.simulation.UnitEntity
import com.example.game.simulation.WorldState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object BattlefieldRenderer {

    private val colorPlains = Color(0xFF1F2B24)
    private val colorPlainsAlt = Color(0xFF223028)
    private val colorHighland = Color(0xFF2F3B31)
    private val colorWater = Color(0xFF13334C)
    private val colorWaterHighlight = Color(0xFF1C4A6B)
    private val colorCliff = Color(0xFF393632)
    private val colorCliffEdge = Color(0xFF524D47)
    private val colorRoad = Color(0xFF363D45)
    private val colorGridLine = Color(0x16FFFFFF)

    private val fogUnexplored = Color(0xFF070A0E)
    private val fogExplored = Color(0x8A080C12)
    private val goldResource = Color(0xFFF5B723)
    private val rareOreResource = Color(0xFFE879F9)

    private val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

    fun DrawScope.renderBattlefield(
        world: WorldState,
        camera: CameraState,
        selectedUnitIds: Set<Int>,
        selectedBuildingId: Int?,
        placingBuildingType: BuildingType?,
        placementPreviewWorld: Offset?,
        placementValid: Boolean,
        selectionBoxStart: Offset?,
        selectionBoxEnd: Offset?,
        graphicsQuality: GraphicsQuality,
        humanFactionId: Int = 0
    ) {
        val vw = size.width
        val vh = size.height
        val map = world.map
        val tileSize = BalanceData.TILE_SIZE
        val zoom = camera.zoom
        val fog = world.fogByFaction[humanFactionId]

        // Visible world rectangle for strict viewport culling
        val minWorldX = camera.x - (vw * 0.5f) / zoom - tileSize * 2
        val maxWorldX = camera.x + (vw * 0.5f) / zoom + tileSize * 2
        val minWorldY = camera.y - (vh * 0.5f) / zoom - tileSize * 2
        val maxWorldY = camera.y + (vh * 0.5f) / zoom + tileSize * 2

        val minTx = (minWorldX / tileSize).toInt().coerceIn(0, map.widthTiles - 1)
        val maxTx = (maxWorldX / tileSize).toInt().coerceIn(0, map.widthTiles - 1)
        val minTy = (minWorldY / tileSize).toInt().coerceIn(0, map.heightTiles - 1)
        val maxTy = (maxWorldY / tileSize).toInt().coerceIn(0, map.heightTiles - 1)

        val tileScreenSize = tileSize * zoom
        val strategicMode = camera.isStrategicZoom

        // Background void
        drawRect(color = Color(0xFF080C11), size = size)

        // 1. Render Terrain Tiles (culled to viewport)
        for (ty in minTy..maxTy) {
            val rowOffset = ty * map.widthTiles
            val sy = (ty * tileSize - camera.y) * zoom + vh * 0.5f
            for (tx in minTx..maxTx) {
                val idx = rowOffset + tx
                val fogVal = fog?.get(idx)?.toInt() ?: 2
                val sx = (tx * tileSize - camera.x) * zoom + vw * 0.5f

                if (fogVal == 0) {
                    drawRect(
                        color = fogUnexplored,
                        topLeft = Offset(sx, sy),
                        size = Size(tileScreenSize + 0.8f, tileScreenSize + 0.8f)
                    )
                    continue
                }

                val terrain = map.terrain[idx]
                val baseColor = when (terrain) {
                    TerrainType.PLAINS -> if ((tx + ty) % 2 == 0) colorPlains else colorPlainsAlt
                    TerrainType.HIGHLAND -> colorHighland
                    TerrainType.WATER -> if ((tx + ty + (world.tickCount / 14).toInt()) % 4 == 0) colorWaterHighlight else colorWater
                    TerrainType.CLIFF -> colorCliff
                    TerrainType.ROAD -> colorRoad
                }
                drawRect(
                    color = baseColor,
                    topLeft = Offset(sx, sy),
                    size = Size(tileScreenSize + 0.8f, tileScreenSize + 0.8f)
                )

                if (!strategicMode && graphicsQuality != GraphicsQuality.LOW) {
                    if (terrain == TerrainType.CLIFF) {
                        drawRect(
                            color = colorCliffEdge,
                            topLeft = Offset(sx + 2f * zoom, sy + 2f * zoom),
                            size = Size((tileSize - 4f) * zoom, (tileSize - 4f) * zoom),
                            style = Stroke(width = 1.4f * zoom)
                        )
                    } else if (terrain == TerrainType.PLAINS && (tx % 4 == 0 && ty % 4 == 0)) {
                        drawLine(
                            color = colorGridLine,
                            start = Offset(sx, sy),
                            end = Offset(sx + tileScreenSize, sy),
                            strokeWidth = 1f
                        )
                    }
                }
            }
        }

        // 2. Render Resource Deposits (visible whenever tile is explored)
        val pulse = 0.85f + 0.15f * sin(world.matchTimeSeconds * 3.5f)
        for (node in map.resourceNodes) {
            if (node.worldX < minWorldX || node.worldX > maxWorldX || node.worldY < minWorldY || node.worldY > maxWorldY) continue
            if (!world.isExploredBy(humanFactionId, node.tileX, node.tileY)) continue
            val pos = camera.worldToScreen(node.worldX, node.worldY, vw, vh)
            val r = (if (node.isRareOre) 20f else 17f) * zoom
            val nodeColor = if (node.isRareOre) rareOreResource else goldResource
            drawCircle(color = nodeColor.copy(alpha = 0.22f * pulse), radius = r * 1.45f, center = pos)
            drawCircle(color = nodeColor.copy(alpha = 0.55f), radius = r, center = pos)
            drawCircle(color = Color.White.copy(alpha = 0.7f), radius = r * 0.35f, center = pos)
            drawCircle(color = nodeColor, radius = r, center = pos, style = Stroke(width = 2f * zoom))
        }

        // 3. Render Shield Domes & Range Indicators under buildings
        for (b in world.buildings) {
            if (!b.isAlive || !b.isConstructed) continue
            if (b.x < minWorldX - 180f || b.x > maxWorldX + 180f || b.y < minWorldY - 180f || b.y > maxWorldY + 180f) continue
            if (b.factionId != humanFactionId && !world.isVisibleTo(humanFactionId, b.x, b.y)) continue

            val pos = camera.worldToScreen(b.x, b.y, vw, vh)
            if (b.type == BuildingType.SHIELD_TOWER && b.shieldHp > 1f) {
                val domeR = b.def.shieldRadius * zoom
                val ratio = (b.shieldHp / b.maxShieldHp).coerceIn(0f, 1f)
                drawCircle(color = Color(0xFF38BDF8).copy(alpha = 0.08f + 0.08f * ratio), radius = domeR, center = pos)
                drawCircle(
                    color = Color(0xFF38BDF8).copy(alpha = 0.45f * ratio + 0.15f),
                    radius = domeR,
                    center = pos,
                    style = Stroke(width = 2f)
                )
            }
            if (b.id == selectedBuildingId) {
                if (b.def.attackRange > 0f) {
                    drawCircle(
                        color = Color(0xFFF5A623).copy(alpha = 0.35f),
                        radius = b.def.attackRange * zoom,
                        center = pos,
                        style = Stroke(width = 1.6f, pathEffect = dashEffect)
                    )
                }
                if (b.type == BuildingType.LAND_FACTORY || b.type == BuildingType.AIR_FACTORY || b.type == BuildingType.HQ) {
                    val rallyPos = camera.worldToScreen(b.rallyX, b.rallyY, vw, vh)
                    drawLine(
                        color = Color(0xFFF5A623).copy(alpha = 0.8f),
                        start = pos,
                        end = rallyPos,
                        strokeWidth = 2f,
                        pathEffect = dashEffect
                    )
                    drawCircle(color = Color(0xFFF5A623), radius = 5f, center = rallyPos)
                }
            }
        }

        // 4. Render Buildings
        for (b in world.buildings) {
            if (!b.isAlive) continue
            if (b.x < minWorldX || b.x > maxWorldX || b.y < minWorldY || b.y > maxWorldY) continue
            if (b.factionId != humanFactionId && !world.isVisibleTo(humanFactionId, b.x, b.y)) continue

            val pos = camera.worldToScreen(b.x, b.y, vw, vh)
            val factionColor = Color(world.faction(b.factionId)?.colorArgb ?: 0xFFFFFFFF)
            drawBuilding(b, pos, zoom, factionColor, b.id == selectedBuildingId, strategicMode, world.matchTimeSeconds)
        }

        // 5. Render Ground & Hover Units, then Air Units on top
        for (pass in 0..1) {
            val drawAir = pass == 1
            for (u in world.units) {
                if (!u.isAlive) continue
                if ((u.def.domain == Domain.AIR) != drawAir) continue
                if (u.x < minWorldX || u.x > maxWorldX || u.y < minWorldY || u.y > maxWorldY) continue
                if (u.factionId != humanFactionId && !world.isVisibleTo(humanFactionId, u.x, u.y)) continue

                val pos = camera.worldToScreen(u.x, u.y, vw, vh)
                val factionColor = Color(world.faction(u.factionId)?.colorArgb ?: 0xFFFFFFFF)
                val isSelected = selectedUnitIds.contains(u.id)

                if (isSelected) {
                    // Selection circle intentionally larger than unit artwork for mobile legibility
                    val selRadius = (u.def.radius + 9f) * zoom
                    drawCircle(
                        color = Color(0xFF38BDF8).copy(alpha = 0.2f),
                        radius = selRadius,
                        center = pos
                    )
                    drawCircle(
                        color = Color(0xFF38BDF8),
                        radius = selRadius,
                        center = pos,
                        style = Stroke(width = 2.2f)
                    )
                    if (selectedUnitIds.size <= 6 && u.def.attackRange > 0f && !strategicMode) {
                        drawCircle(
                            color = factionColor.copy(alpha = 0.16f),
                            radius = u.def.attackRange * zoom,
                            center = pos,
                            style = Stroke(width = 1.2f, pathEffect = dashEffect)
                        )
                    }
                    if (u.def.isBuilder && !strategicMode) {
                        drawCircle(
                            color = Color(0xFF22C55E).copy(alpha = 0.25f),
                            radius = u.def.buildRange * zoom,
                            center = pos,
                            style = Stroke(width = 1.4f, pathEffect = dashEffect)
                        )
                    }
                }

                if (strategicMode) {
                    drawStrategicUnitIcon(u, pos, factionColor, zoom)
                } else {
                    drawDetailedUnit(u, pos, zoom, factionColor)
                }

                // Health bar when damaged or selected
                if (isSelected || u.hp < u.maxHp * 0.99f) {
                    drawHealthBar(pos, u.def.radius * zoom, u.hp / u.maxHp)
                }
            }
        }

        // 6. Render Projectiles
        for (p in world.projectilePool) {
            if (!p.active) continue
            if (p.x < minWorldX || p.x > maxWorldX || p.y < minWorldY || p.y > maxWorldY) continue
            val pos = camera.worldToScreen(p.x, p.y, vw, vh)
            if (p.isNuke) {
                drawCircle(color = Color(0xFFFF4500), radius = 10f * zoom.coerceAtLeast(0.6f), center = pos)
                drawCircle(color = Color.White, radius = 4.5f * zoom.coerceAtLeast(0.6f), center = pos)
            } else {
                val pColor = when (p.weaponClass) {
                    com.example.game.core.WeaponClass.ANTI_AIR -> Color(0xFF38BDF8)
                    com.example.game.core.WeaponClass.ARTILLERY_SHELL -> Color(0xFFFF7A00)
                    com.example.game.core.WeaponClass.MEGA_BEAM -> Color(0xFFE879F9)
                    com.example.game.core.WeaponClass.AIR_STRIKE -> Color(0xFFF43F5E)
                    else -> Color(0xFFFDE047)
                }
                val r = (if (p.splashRadius > 20f) 4.2f else 2.8f) * zoom.coerceAtLeast(0.65f)
                drawCircle(color = pColor, radius = r, center = pos)
            }
        }

        // 7. Render Pooled Visual Effects
        for (e in world.effectPool) {
            if (!e.active) continue
            val progress = (e.age / e.duration).coerceIn(0f, 1f)
            val alpha = (1f - progress).coerceIn(0f, 1f)
            val pos = camera.worldToScreen(e.x, e.y, vw, vh)
            val c = Color(e.colorArgb)

            when (e.type) {
                EffectType.EXPLOSION -> {
                    val r = e.radius * (0.35f + 0.75f * progress) * zoom
                    drawCircle(color = c.copy(alpha = alpha * 0.45f), radius = r, center = pos)
                    drawCircle(color = Color.White.copy(alpha = alpha * 0.7f), radius = r * 0.45f, center = pos)
                }
                EffectType.NUKE_BLAST -> {
                    val r = e.radius * (0.25f + 0.95f * progress) * zoom
                    drawCircle(color = Color(0xFFFF6B35).copy(alpha = alpha * 0.55f), radius = r, center = pos)
                    drawCircle(color = Color(0xFFFFE066).copy(alpha = alpha * 0.85f), radius = r * 0.6f, center = pos)
                    drawCircle(
                        color = Color.White.copy(alpha = alpha),
                        radius = r,
                        center = pos,
                        style = Stroke(width = 4f)
                    )
                }
                EffectType.MUZZLE -> {
                    drawCircle(color = c.copy(alpha = alpha), radius = e.radius * zoom, center = pos)
                }
                EffectType.BEAM, EffectType.BUILD_SPARK -> {
                    val endPos = camera.worldToScreen(e.endX, e.endY, vw, vh)
                    drawLine(
                        color = c.copy(alpha = alpha),
                        start = pos,
                        end = endPos,
                        strokeWidth = (e.radius * zoom).coerceAtLeast(1.8f)
                    )
                }
                EffectType.SHIELD_HIT -> {
                    drawCircle(
                        color = c.copy(alpha = alpha),
                        radius = e.radius * (0.6f + progress * 0.6f) * zoom,
                        center = pos,
                        style = Stroke(width = 2.5f)
                    )
                }
                EffectType.ORDER_PING -> {
                    drawCircle(
                        color = c.copy(alpha = alpha),
                        radius = e.radius * (0.4f + progress * 0.9f) * zoom,
                        center = pos,
                        style = Stroke(width = 2.2f)
                    )
                }
            }
        }

        // 8. Fog of War Dimming Pass over Explored-Not-Visible Tiles
        if (fog != null) {
            for (ty in minTy..maxTy) {
                val rowOffset = ty * map.widthTiles
                val sy = (ty * tileSize - camera.y) * zoom + vh * 0.5f
                for (tx in minTx..maxTx) {
                    if (fog[rowOffset + tx].toInt() == 1) {
                        val sx = (tx * tileSize - camera.x) * zoom + vw * 0.5f
                        drawRect(
                            color = fogExplored,
                            topLeft = Offset(sx, sy),
                            size = Size(tileScreenSize + 0.8f, tileScreenSize + 0.8f)
                        )
                    }
                }
            }
        }

        // 9. Building Placement Blueprint Ghost
        if (placingBuildingType != null && placementPreviewWorld != null) {
            val def = BalanceData.buildingDef(placingBuildingType)
            val screenPos = camera.worldToScreen(placementPreviewWorld.x, placementPreviewWorld.y, vw, vh)
            val half = def.tileSize * tileSize * 0.5f * zoom
            val ghostColor = if (placementValid) Color(0xFF22C55E) else Color(0xFFEF4444)
            drawRect(
                color = ghostColor.copy(alpha = 0.25f),
                topLeft = Offset(screenPos.x - half, screenPos.y - half),
                size = Size(half * 2f, half * 2f)
            )
            drawRect(
                color = ghostColor,
                topLeft = Offset(screenPos.x - half, screenPos.y - half),
                size = Size(half * 2f, half * 2f),
                style = Stroke(width = 2.5f)
            )
            if (def.attackRange > 0f) {
                drawCircle(
                    color = ghostColor.copy(alpha = 0.3f),
                    radius = def.attackRange * zoom,
                    center = screenPos,
                    style = Stroke(width = 1.5f, pathEffect = dashEffect)
                )
            }
        }

        // 10. Two-Finger Drag Selection Box Overlay
        if (selectionBoxStart != null && selectionBoxEnd != null) {
            val left = minOf(selectionBoxStart.x, selectionBoxEnd.x)
            val top = minOf(selectionBoxStart.y, selectionBoxEnd.y)
            val width = kotlin.math.abs(selectionBoxEnd.x - selectionBoxStart.x)
            val height = kotlin.math.abs(selectionBoxEnd.y - selectionBoxStart.y)
            drawRect(
                color = Color(0xFF38BDF8).copy(alpha = 0.18f),
                topLeft = Offset(left, top),
                size = Size(width, height)
            )
            drawRect(
                color = Color(0xFF38BDF8),
                topLeft = Offset(left, top),
                size = Size(width, height),
                style = Stroke(width = 2.2f)
            )
        }
    }

    private fun DrawScope.drawBuilding(
        b: BuildingEntity,
        pos: Offset,
        zoom: Float,
        factionColor: Color,
        isSelected: Boolean,
        strategicMode: Boolean,
        matchTime: Float
    ) {
        val half = b.def.tileSize * BalanceData.TILE_SIZE * 0.44f * zoom
        val alpha = if (b.isConstructed) 1f else 0.45f + 0.45f * b.buildProgress

        if (isSelected) {
            drawRoundRect(
                color = Color(0xFFF5A623),
                topLeft = Offset(pos.x - half - 4f, pos.y - half - 4f),
                size = Size((half + 4f) * 2f, (half + 4f) * 2f),
                cornerRadius = CornerRadius(6f, 6f),
                style = Stroke(width = 2.5f)
            )
        }

        // Base armored pad
        drawRoundRect(
            color = Color(0xFF1A2430).copy(alpha = alpha),
            topLeft = Offset(pos.x - half, pos.y - half),
            size = Size(half * 2f, half * 2f),
            cornerRadius = CornerRadius(4f * zoom, 4f * zoom)
        )
        drawRoundRect(
            color = factionColor.copy(alpha = alpha),
            topLeft = Offset(pos.x - half, pos.y - half),
            size = Size(half * 2f, half * 2f),
            cornerRadius = CornerRadius(4f * zoom, 4f * zoom),
            style = Stroke(width = (2.2f * zoom).coerceAtLeast(1.4f))
        )

        if (strategicMode) {
            drawCircle(color = factionColor.copy(alpha = alpha), radius = half * 0.55f, center = pos)
            return
        }

        // Unique architectural silhouette per building type
        when (b.type) {
            BuildingType.HQ -> {
                drawCircle(color = factionColor.copy(alpha = 0.28f * alpha), radius = half * 0.72f, center = pos)
                drawCircle(color = factionColor.copy(alpha = alpha), radius = half * 0.36f, center = pos)
                // Command cross struts
                drawLine(factionColor, Offset(pos.x - half * 0.75f, pos.y), Offset(pos.x + half * 0.75f, pos.y), 2.5f * zoom)
                drawLine(factionColor, Offset(pos.x, pos.y - half * 0.75f), Offset(pos.x, pos.y + half * 0.75f), 2.5f * zoom)
            }
            BuildingType.EXTRACTOR, BuildingType.RARE_ORE_MINE -> {
                val coreColor = if (b.type == BuildingType.RARE_ORE_MINE) rareOreResource else goldResource
                val spin = matchTime * 2.2f
                drawCircle(color = coreColor.copy(alpha = alpha), radius = half * 0.45f, center = pos)
                drawLine(
                    color = Color.White.copy(alpha = alpha),
                    start = Offset(pos.x - cos(spin) * half * 0.55f, pos.y - sin(spin) * half * 0.55f),
                    end = Offset(pos.x + cos(spin) * half * 0.55f, pos.y + sin(spin) * half * 0.55f),
                    strokeWidth = 2.4f * zoom
                )
            }
            BuildingType.GENERATOR -> {
                drawCircle(color = Color(0xFF22C55E).copy(alpha = 0.85f * alpha), radius = half * 0.45f, center = pos)
                drawCircle(color = Color.White.copy(alpha = 0.7f * alpha), radius = half * 0.18f, center = pos)
            }
            BuildingType.LAND_FACTORY -> {
                // Factory bay doors + tier pips
                drawRect(
                    color = Color(0xFF0E151E),
                    topLeft = Offset(pos.x - half * 0.65f, pos.y - half * 0.45f),
                    size = Size(half * 1.3f, half * 0.9f)
                )
                drawTierPips(pos, half, b.tier, zoom)
            }
            BuildingType.AIR_FACTORY -> {
                // Helipad H / Runway cross
                drawCircle(
                    color = Color(0xFFF5A623).copy(alpha = 0.7f * alpha),
                    radius = half * 0.6f,
                    center = pos,
                    style = Stroke(width = 2f * zoom)
                )
                drawLine(Color(0xFFF5A623), Offset(pos.x - half * 0.35f, pos.y), Offset(pos.x + half * 0.35f, pos.y), 2.2f * zoom)
                drawTierPips(pos, half, b.tier, zoom)
            }
            BuildingType.GUN_TURRET -> {
                drawCircle(color = Color(0xFF334155), radius = half * 0.58f, center = pos)
                val barrelLen = half * 0.95f
                drawLine(
                    color = factionColor,
                    start = pos,
                    end = Offset(pos.x + cos(b.turretAngle) * barrelLen, pos.y + sin(b.turretAngle) * barrelLen),
                    strokeWidth = 3.6f * zoom
                )
            }
            BuildingType.AA_TURRET -> {
                drawCircle(color = Color(0xFF1E3A5F), radius = half * 0.55f, center = pos)
                val barrelLen = half * 0.9f
                val perpX = -sin(b.turretAngle) * 3f * zoom
                val perpY = cos(b.turretAngle) * 3f * zoom
                drawLine(
                    color = Color(0xFF38BDF8),
                    start = Offset(pos.x + perpX, pos.y + perpY),
                    end = Offset(pos.x + perpX + cos(b.turretAngle) * barrelLen, pos.y + perpY + sin(b.turretAngle) * barrelLen),
                    strokeWidth = 2.4f * zoom
                )
                drawLine(
                    color = Color(0xFF38BDF8),
                    start = Offset(pos.x - perpX, pos.y - perpY),
                    end = Offset(pos.x - perpX + cos(b.turretAngle) * barrelLen, pos.y - perpY + sin(b.turretAngle) * barrelLen),
                    strokeWidth = 2.4f * zoom
                )
            }
            BuildingType.WALL -> {
                drawRect(
                    color = Color(0xFF64748B).copy(alpha = alpha),
                    topLeft = Offset(pos.x - half * 0.8f, pos.y - half * 0.8f),
                    size = Size(half * 1.6f, half * 1.6f)
                )
            }
            BuildingType.RADAR -> {
                val sweep = matchTime * 2.6f
                drawCircle(color = Color(0xFF2DD4BF).copy(alpha = 0.25f), radius = half * 0.72f, center = pos)
                drawLine(
                    color = Color(0xFF2DD4BF),
                    start = pos,
                    end = Offset(pos.x + cos(sweep) * half * 0.75f, pos.y + sin(sweep) * half * 0.75f),
                    strokeWidth = 2.4f * zoom
                )
            }
            BuildingType.SHIELD_TOWER -> {
                drawCircle(color = Color(0xFF38BDF8).copy(alpha = 0.85f * alpha), radius = half * 0.48f, center = pos)
                drawCircle(color = Color.White, radius = half * 0.2f, center = pos)
            }
            BuildingType.MISSILE_SILO -> {
                drawCircle(color = Color(0xFF0F172A), radius = half * 0.62f, center = pos)
                val readyColor = if (b.missileCharge >= 1f) Color(0xFFEF4444) else Color(0xFFF5A623)
                drawCircle(color = readyColor, radius = half * (0.22f + 0.3f * b.missileCharge), center = pos)
            }
        }

        // Construction / Upgrade / Health bars
        if (!b.isConstructed) {
            drawProgressBar(pos, half, b.buildProgress, Color(0xFF38BDF8))
        } else if (b.upgradingToTier > 0) {
            drawProgressBar(pos, half, b.upgradeProgress, Color(0xFFF5A623))
        } else if (isSelected || b.hp < b.maxHp * 0.99f) {
            drawHealthBar(pos, half, b.hp / b.maxHp)
        }
    }

    private fun DrawScope.drawTierPips(pos: Offset, half: Float, tier: Int, zoom: Float) {
        val pipColor = when (tier) {
            1 -> Color(0xFF22C55E)
            2 -> Color(0xFF38BDF8)
            else -> Color(0xFFF5A623)
        }
        for (i in 0 until tier) {
            drawCircle(
                color = pipColor,
                radius = 3.2f * zoom,
                center = Offset(pos.x - half * 0.45f + i * 8f * zoom, pos.y + half * 0.65f)
            )
        }
    }

    private fun DrawScope.drawDetailedUnit(
        u: UnitEntity,
        pos: Offset,
        zoom: Float,
        factionColor: Color
    ) {
        val r = u.def.radius * zoom
        val deg = (u.angle * 180f / PI).toFloat()
        val turretDeg = (u.turretAngle * 180f / PI).toFloat()
        val isAir = u.def.domain == Domain.AIR

        if (isAir) {
            // Altitude ground shadow
            drawCircle(
                color = Color(0x55000000),
                radius = r * 0.85f,
                center = Offset(pos.x + 8f * zoom, pos.y + 10f * zoom)
            )
        }

        rotate(degrees = deg, pivot = pos) {
            when (u.type) {
                UnitType.ENGINEER_TRUCK, UnitType.HEAVY_ENGINEER -> {
                    drawRoundRect(
                        color = factionColor,
                        topLeft = Offset(pos.x - r * 0.9f, pos.y - r * 0.65f),
                        size = Size(r * 1.8f, r * 1.3f),
                        cornerRadius = CornerRadius(3f * zoom, 3f * zoom)
                    )
                    // Construction boom
                    drawRect(
                        color = Color(0xFFF5A623),
                        topLeft = Offset(pos.x - r * 0.2f, pos.y - r * 0.25f),
                        size = Size(r * 1.25f, r * 0.5f)
                    )
                }
                UnitType.SCOUT_BUGGY -> {
                    val path = Path().apply {
                        moveTo(pos.x + r * 1.1f, pos.y)
                        lineTo(pos.x - r * 0.85f, pos.y - r * 0.72f)
                        lineTo(pos.x - r * 0.55f, pos.y)
                        lineTo(pos.x - r * 0.85f, pos.y + r * 0.72f)
                        close()
                    }
                    drawPath(path, color = factionColor)
                }
                UnitType.SCOUT_PLANE -> {
                    val path = Path().apply {
                        moveTo(pos.x + r * 1.3f, pos.y)
                        lineTo(pos.x - r * 0.8f, pos.y - r * 1.05f)
                        lineTo(pos.x - r * 0.35f, pos.y)
                        lineTo(pos.x - r * 0.8f, pos.y + r * 1.05f)
                        close()
                    }
                    drawPath(path, color = factionColor)
                    drawPath(path, color = Color.White.copy(alpha = 0.7f), style = Stroke(width = 1.2f * zoom))
                }
                UnitType.LIGHT_TANK, UnitType.HEAVY_TANK -> {
                    // Treads
                    drawRect(Color(0xFF1E293B), Offset(pos.x - r, pos.y - r * 0.85f), Size(r * 2f, r * 0.35f))
                    drawRect(Color(0xFF1E293B), Offset(pos.x - r, pos.y + r * 0.5f), Size(r * 2f, r * 0.35f))
                    // Hull
                    drawRoundRect(
                        color = factionColor,
                        topLeft = Offset(pos.x - r * 0.85f, pos.y - r * 0.62f),
                        size = Size(r * 1.7f, r * 1.24f),
                        cornerRadius = CornerRadius(2.5f * zoom, 2.5f * zoom)
                    )
                }
                UnitType.HOVER_TANK -> {
                    drawCircle(color = Color(0xFF38BDF8).copy(alpha = 0.32f), radius = r * 1.15f, center = pos)
                    drawRoundRect(
                        color = factionColor,
                        topLeft = Offset(pos.x - r * 0.9f, pos.y - r * 0.68f),
                        size = Size(r * 1.8f, r * 1.36f),
                        cornerRadius = CornerRadius(r * 0.5f, r * 0.5f)
                    )
                }
                UnitType.FLAK_TRUCK, UnitType.MISSILE_LAUNCHER -> {
                    drawRect(factionColor, Offset(pos.x - r * 0.9f, pos.y - r * 0.62f), Size(r * 1.8f, r * 1.24f))
                    drawRect(Color(0xFF0F172A), Offset(pos.x - r * 0.55f, pos.y - r * 0.42f), Size(r * 0.9f, r * 0.84f))
                }
                UnitType.MOBILE_ARTILLERY, UnitType.ROCKET_BATTERY -> {
                    drawRect(Color(0xFF1E293B), Offset(pos.x - r, pos.y - r * 0.78f), Size(r * 2f, r * 1.56f))
                    drawRect(factionColor, Offset(pos.x - r * 0.85f, pos.y - r * 0.58f), Size(r * 1.7f, r * 1.16f))
                    drawRect(Color(0xFFF5A623), Offset(pos.x - r * 0.6f, pos.y - r * 0.35f), Size(r * 0.8f, r * 0.7f))
                }
                UnitType.GUNSHIP -> {
                    drawRoundRect(
                        color = factionColor,
                        topLeft = Offset(pos.x - r * 0.95f, pos.y - r * 0.42f),
                        size = Size(r * 1.9f, r * 0.84f),
                        cornerRadius = CornerRadius(4f * zoom, 4f * zoom)
                    )
                    // Rotor disc
                    drawCircle(Color.White.copy(alpha = 0.35f), radius = r * 0.95f, center = pos, style = Stroke(1.6f * zoom))
                }
                UnitType.BOMBER, UnitType.HEAVY_BOMBER -> {
                    val wingSpan = if (u.type == UnitType.HEAVY_BOMBER) r * 1.35f else r * 1.1f
                    val path = Path().apply {
                        moveTo(pos.x + r * 1.15f, pos.y)
                        lineTo(pos.x + r * 0.1f, pos.y - wingSpan)
                        lineTo(pos.x - r * 0.65f, pos.y - wingSpan * 0.75f)
                        lineTo(pos.x - r * 0.85f, pos.y)
                        lineTo(pos.x - r * 0.65f, pos.y + wingSpan * 0.75f)
                        lineTo(pos.x + r * 0.1f, pos.y + wingSpan)
                        close()
                    }
                    drawPath(path, color = factionColor)
                    drawCircle(Color(0xFF0F172A), radius = r * 0.26f, center = Offset(pos.x + r * 0.4f, pos.y))
                }
                UnitType.REPAIR_VEHICLE -> {
                    drawRoundRect(
                        color = factionColor,
                        topLeft = Offset(pos.x - r * 0.85f, pos.y - r * 0.65f),
                        size = Size(r * 1.7f, r * 1.3f),
                        cornerRadius = CornerRadius(3f * zoom, 3f * zoom)
                    )
                    drawLine(Color(0xFF22C55E), Offset(pos.x - r * 0.4f, pos.y), Offset(pos.x + r * 0.4f, pos.y), 3f * zoom)
                    drawLine(Color(0xFF22C55E), Offset(pos.x, pos.y - r * 0.4f), Offset(pos.x, pos.y + r * 0.4f), 3f * zoom)
                }
                UnitType.SIEGE_WALKER -> {
                    val stride = sin(u.walkCycle) * r * 0.25f
                    drawRect(Color(0xFF334155), Offset(pos.x - r * 0.35f + stride, pos.y - r * 0.95f), Size(r * 0.7f, r * 0.42f))
                    drawRect(Color(0xFF334155), Offset(pos.x - r * 0.35f - stride, pos.y + r * 0.53f), Size(r * 0.7f, r * 0.42f))
                    drawCircle(color = factionColor, radius = r * 0.75f, center = pos)
                    drawCircle(color = Color(0xFF0F172A), radius = r * 0.38f, center = pos)
                }
                UnitType.COLOSSUS_WALKER -> {
                    // Experimental Mega Unit — unmistakable giant armored hex titan + pulsing core
                    drawCircle(color = Color(0xFFE879F9).copy(alpha = 0.22f), radius = r * 1.35f, center = pos)
                    val hex = Path().apply {
                        for (i in 0 until 6) {
                            val a = (i * 60.0) * PI / 180.0
                            val px = pos.x + cos(a).toFloat() * r
                            val py = pos.y + sin(a).toFloat() * r
                            if (i == 0) moveTo(px, py) else lineTo(px, py)
                        }
                        close()
                    }
                    drawPath(hex, color = factionColor)
                    drawPath(hex, color = Color(0xFFE879F9), style = Stroke(width = 2.6f * zoom))
                    drawCircle(color = Color(0xFFE879F9), radius = r * 0.36f, center = pos)
                }
            }
        }

        // Rotating turret barrel for armed ground/hover/walker units
        if (!isAir && u.def.attackDamage > 0f) {
            rotate(degrees = turretDeg, pivot = pos) {
                val barrelLen = when (u.type) {
                    UnitType.MOBILE_ARTILLERY, UnitType.ROCKET_BATTERY -> r * 1.45f
                    UnitType.COLOSSUS_WALKER, UnitType.SIEGE_WALKER -> r * 1.25f
                    else -> r * 1.15f
                }
                val barrelWidth = when (u.type) {
                    UnitType.COLOSSUS_WALKER -> 4.6f * zoom
                    UnitType.HEAVY_TANK, UnitType.SIEGE_WALKER -> 3.4f * zoom
                    else -> 2.3f * zoom
                }
                drawLine(
                    color = Color(0xFFE2E8F0),
                    start = pos,
                    end = Offset(pos.x + barrelLen, pos.y),
                    strokeWidth = barrelWidth
                )
                drawCircle(color = Color(0xFF0F172A), radius = r * 0.32f, center = pos)
            }
        }
    }

    /**
     * Strategic zoom-out icons (Rusted Warfare style) so armies of hundreds of units
     * remain crisp and instantly scannable even when zoomed all the way out.
     */
    private fun DrawScope.drawStrategicUnitIcon(
        u: UnitEntity,
        pos: Offset,
        factionColor: Color,
        zoom: Float
    ) {
        val iconR = when {
            u.type == UnitType.COLOSSUS_WALKER -> 10.5f
            u.type.tier == 3 -> 7.5f
            else -> 5.5f
        }
        when {
            u.type == UnitType.COLOSSUS_WALKER -> {
                drawCircle(color = Color(0xFFE879F9), radius = iconR, center = pos)
                drawCircle(color = factionColor, radius = iconR * 0.65f, center = pos)
            }
            u.def.domain == Domain.AIR -> {
                // Upward delta triangle for aircraft
                val tri = Path().apply {
                    moveTo(pos.x, pos.y - iconR)
                    lineTo(pos.x + iconR, pos.y + iconR * 0.8f)
                    lineTo(pos.x - iconR, pos.y + iconR * 0.8f)
                    close()
                }
                drawPath(tri, color = factionColor)
            }
            u.def.isBuilder -> {
                // Diamond icon for builders
                val dia = Path().apply {
                    moveTo(pos.x, pos.y - iconR)
                    lineTo(pos.x + iconR, pos.y)
                    lineTo(pos.x, pos.y + iconR)
                    lineTo(pos.x - iconR, pos.y)
                    close()
                }
                drawPath(dia, color = Color(0xFFF5A623))
            }
            else -> {
                drawRect(
                    color = factionColor,
                    topLeft = Offset(pos.x - iconR * 0.8f, pos.y - iconR * 0.8f),
                    size = Size(iconR * 1.6f, iconR * 1.6f)
                )
            }
        }
    }

    private fun DrawScope.drawHealthBar(pos: Offset, entityScreenRadius: Float, hpRatio: Float) {
        val w = (entityScreenRadius * 2.1f).coerceIn(18f, 54f)
        val h = 3.5f
        val left = pos.x - w * 0.5f
        val top = pos.y - entityScreenRadius - 8f
        val clamped = hpRatio.coerceIn(0f, 1f)
        val barColor = when {
            clamped > 0.55f -> Color(0xFF22C55E)
            clamped > 0.25f -> Color(0xFFF59E0B)
            else -> Color(0xFFEF4444)
        }
        drawRect(color = Color(0xCC000000), topLeft = Offset(left, top), size = Size(w, h))
        drawRect(color = barColor, topLeft = Offset(left, top), size = Size(w * clamped, h))
    }

    private fun DrawScope.drawProgressBar(pos: Offset, entityScreenRadius: Float, progress: Float, color: Color) {
        val w = (entityScreenRadius * 2.1f).coerceIn(22f, 56f)
        val h = 4f
        val left = pos.x - w * 0.5f
        val top = pos.y + entityScreenRadius + 4f
        drawRect(color = Color(0xCC000000), topLeft = Offset(left, top), size = Size(w, h))
        drawRect(color = color, topLeft = Offset(left, top), size = Size(w * progress.coerceIn(0f, 1f), h))
    }
}
