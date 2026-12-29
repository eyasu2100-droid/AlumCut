package com.alumcut.app.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import com.alumcut.app.model.DoubleDoorStyle
import com.alumcut.app.model.PartitionWall
import com.alumcut.app.model.UnitSystem
import com.alumcut.app.model.formatLength
import com.alumcut.app.ui.theme.AlumAmber
import com.alumcut.app.ui.theme.AlumKickBlue
import com.alumcut.app.ui.theme.AlumTealDark
import kotlin.math.abs

private data class GridGeometry(
    val xCoords: List<Float>, // size cols + 1, left to right
    val yCoords: List<Float>, // size rows + 1, BOTTOM (index 0) to TOP (index rows)
)

/**
 * Interactive LTZ partition wall grid canvas.
 * - Single-tap any grid line segment to toggle highlight / de-highlight (shape the wall).
 * - Double-tap any cell to mark or unmark a door.
 * - Does NOT display x1/y1 designations on screen (per spec).
 */
@Composable
fun PartitionGridCanvas(
    wall: PartitionWall,
    unit: UnitSystem,
    onToggleHorizontal: (hLine: Int, col: Int) -> Unit,
    onToggleVertical: (row: Int, vLine: Int) -> Unit,
    onDoubleTapCell: (row: Int, col: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var geom by remember { mutableStateOf<GridGeometry?>(null) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(wall.columns, wall.rows, wall.totalWidthMm, wall.rowHeightsMm, wall.doorCells, wall.doorWidthMm) {
                detectTapGestures(
                    onTap = { offset ->
                        val g = geom ?: return@detectTapGestures
                        val hitThreshold = 26f
                        var bestDist = hitThreshold
                        var hitAction: (() -> Unit)? = null

                        // Check horizontal segments
                        for (r in 0..wall.rows) {
                            val y = g.yCoords.getOrNull(r) ?: continue
                            for (c in 0 until wall.columns) {
                                val x1 = g.xCoords.getOrNull(c) ?: continue
                                val x2 = g.xCoords.getOrNull(c + 1) ?: continue
                                if (offset.x in (x1 + 10f)..(x2 - 10f)) {
                                    val d = abs(offset.y - y)
                                    if (d < bestDist) {
                                        bestDist = d
                                        hitAction = { onToggleHorizontal(r, c) }
                                    }
                                }
                            }
                        }

                        // Check vertical segments
                        for (c in 0..wall.columns) {
                            val x = g.xCoords.getOrNull(c) ?: continue
                            for (r in 0 until wall.rows) {
                                val yBot = g.yCoords.getOrNull(r) ?: continue
                                val yTop = g.yCoords.getOrNull(r + 1) ?: continue
                                if (offset.y in (yTop + 10f)..(yBot - 10f)) {
                                    val d = abs(offset.x - x)
                                    if (d < bestDist) {
                                        bestDist = d
                                        hitAction = { onToggleVertical(r, c) }
                                    }
                                }
                            }
                        }

                        hitAction?.invoke()
                    },
                    onDoubleTap = { offset ->
                        val g = geom ?: return@detectTapGestures
                        for (r in 0 until wall.rows) {
                            val yBot = g.yCoords.getOrNull(r) ?: continue
                            val yTop = g.yCoords.getOrNull(r + 1) ?: continue
                            if (offset.y in yTop..yBot) {
                                for (c in 0 until wall.columns) {
                                    val x1 = g.xCoords.getOrNull(c) ?: continue
                                    val x2 = g.xCoords.getOrNull(c + 1) ?: continue
                                    if (offset.x in x1..x2) {
                                        onDoubleTapCell(r, c)
                                        return@detectTapGestures
                                    }
                                }
                            }
                        }
                    },
                )
            },
    ) {
        val padLeft = 18f
        val padRight = 18f
        val padTop = 26f
        val padBottom = 38f

        val availW = (size.width - padLeft - padRight).coerceAtLeast(40f)
        val availH = (size.height - padTop - padBottom).coerceAtLeast(40f)

        val bayWidths = wall.computedBayWidthsMm()
        val rowHeights = wall.rowHeightsMm.take(wall.rows).map { it.coerceAtLeast(100) }
        val totalW = bayWidths.sum().coerceAtLeast(1).toFloat()
        val totalH = rowHeights.sum().coerceAtLeast(1).toFloat()

        // Build proportional x coords left -> right
        val xs = mutableListOf(padLeft)
        var accX = 0f
        for (bw in bayWidths) {
            accX += bw
            xs.add(padLeft + (accX / totalW) * availW)
        }

        // Build proportional y coords BOTTOM (index 0) -> TOP (index rows)
        val ys = mutableListOf(padTop + availH)
        var accY = 0f
        for (rh in rowHeights) {
            accY += rh
            ys.add(padTop + availH - (accY / totalH) * availH)
        }

        geom = GridGeometry(xs, ys)

        val inactiveDash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        val swingDash = PathEffect.dashPathEffect(floatArrayOf(7f, 6f), 0f)

        val bayLabelPaint = Paint().apply {
            isAntiAlias = true
            color = 0xFF334155.toInt()
            textSize = 21f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // 1. Cell fills (light glazing tint for active cells, amber tint for doors)
        for (r in 0 until wall.rows) {
            val yBot = ys[r]
            val yTop = ys[r + 1]
            for (c in 0 until wall.columns) {
                val x1 = xs[c]
                val x2 = xs[c + 1]
                val cellRect = Rect(x1, yTop, x2, yBot)
                val isDoor = wall.hasDoorCell(r, c)
                val enclosed = wall.isCellEnclosed(r, c)

                if (isDoor) {
                    drawRect(
                        color = AlumAmber.copy(alpha = 0.16f),
                        topLeft = cellRect.topLeft,
                        size = cellRect.size,
                    )
                    // Draw 10 mm inset door Z-frame outline + mid-rail + leaf swing
                    val insetX = 6f
                    val insetTop = 6f
                    val doorRect = Rect(x1 + insetX, yTop + insetTop, x2 - insetX, yBot)
                    drawRect(
                        color = AlumAmber,
                        topLeft = doorRect.topLeft,
                        size = doorRect.size,
                        style = Stroke(width = 3.2f),
                    )
                    // Mid-rail inside door (around lock height ratio)
                    val midY = doorRect.bottom - doorRect.height * 0.43f
                    drawLine(
                        color = AlumAmber,
                        start = Offset(doorRect.left, midY),
                        end = Offset(doorRect.right, midY),
                        strokeWidth = 3f,
                    )
                    // Swing indicator(s)
                    if (wall.doorWidthMm > 900) {
                        val splitRatio = when (wall.doubleDoorStyle) {
                            DoubleDoorStyle.SYMMETRIC -> 0.5f
                            DoubleDoorStyle.ASYMMETRIC -> (900f / wall.doorWidthMm.coerceAtLeast(901)).coerceIn(0.25f, 0.85f)
                        }
                        val splitX = doorRect.left + doorRect.width * splitRatio
                        drawLine(AlumAmber, Offset(splitX, doorRect.top), Offset(splitX, doorRect.bottom), 2.5f)
                        drawLine(AlumAmber.copy(alpha = 0.75f), Offset(doorRect.left, doorRect.top), Offset(splitX, doorRect.center.y), 1.6f, pathEffect = swingDash)
                        drawLine(AlumAmber.copy(alpha = 0.75f), Offset(splitX, doorRect.center.y), Offset(doorRect.left, doorRect.bottom), 1.6f, pathEffect = swingDash)
                        drawLine(AlumAmber.copy(alpha = 0.75f), Offset(doorRect.right, doorRect.top), Offset(splitX, doorRect.center.y), 1.6f, pathEffect = swingDash)
                        drawLine(AlumAmber.copy(alpha = 0.75f), Offset(splitX, doorRect.center.y), Offset(doorRect.right, doorRect.bottom), 1.6f, pathEffect = swingDash)
                    } else {
                        drawLine(AlumAmber.copy(alpha = 0.75f), Offset(doorRect.right, doorRect.top), Offset(doorRect.left, doorRect.center.y), 1.8f, pathEffect = swingDash)
                        drawLine(AlumAmber.copy(alpha = 0.75f), Offset(doorRect.left, doorRect.center.y), Offset(doorRect.right, doorRect.bottom), 1.8f, pathEffect = swingDash)
                    }
                    if (cellRect.width > 56f && cellRect.height > 44f) {
                        val tag = if (wall.doorWidthMm > 900) "2×DOOR" else "DOOR"
                        val dp = Paint(bayLabelPaint).apply {
                            color = 0xFF92400E.toInt()
                            textSize = 18f
                        }
                        drawContext.canvas.nativeCanvas.drawText(tag, cellRect.center.x, midY - 10f, dp)
                    }
                } else if (enclosed) {
                    drawRect(
                        color = Color(0xFFDCEEF5).copy(alpha = 0.55f),
                        topLeft = cellRect.topLeft,
                        size = cellRect.size,
                    )
                }
            }
        }

        // 2. Horizontal grid lines (bottom row = Kick-plate, top = L-profile, middle = T-profile)
        for (r in 0..wall.rows) {
            val y = ys[r]
            for (c in 0 until wall.columns) {
                val x1 = xs[c]
                val x2 = xs[c + 1]
                val active = wall.isHorizontalActive(r, c)
                val color = when {
                    !active -> Color(0x5594A3B8)
                    r == 0 -> AlumKickBlue
                    r == wall.rows -> AlumTealDark
                    else -> Color(0xFF0E7490)
                }
                val strokeW = when {
                    !active -> 2.4f
                    r == 0 || r == wall.rows -> 7.5f
                    else -> 5.2f
                }
                drawLine(
                    color = color,
                    start = Offset(x1, y),
                    end = Offset(x2, y),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round,
                    pathEffect = if (active) null else inactiveDash,
                )
            }
        }

        // 3. Vertical grid lines (outer = L-profile, internal = T-profile)
        for (c in 0..wall.columns) {
            val x = xs[c]
            for (r in 0 until wall.rows) {
                val yBot = ys[r]
                val yTop = ys[r + 1]
                val active = wall.isVerticalActive(r, c)
                val isOuter = (c == 0 || c == wall.columns)
                val color = when {
                    !active -> Color(0x5594A3B8)
                    isOuter -> AlumTealDark
                    else -> Color(0xFF0E7490)
                }
                val strokeW = when {
                    !active -> 2.4f
                    isOuter -> 7.5f
                    else -> 5.2f
                }
                drawLine(
                    color = color,
                    start = Offset(x, yBot),
                    end = Offset(x, yTop),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round,
                    pathEffect = if (active) null else inactiveDash,
                )
            }
        }

        // 4. Node circles (visual joints)
        for (r in 0..wall.rows) {
            for (c in 0..wall.columns) {
                val up = r < wall.rows && wall.isVerticalActive(r, c)
                val down = r > 0 && wall.isVerticalActive(r - 1, c)
                val right = c < wall.columns && wall.isHorizontalActive(r, c)
                val left = c > 0 && wall.isHorizontalActive(r, c - 1)
                if (up || down || left || right) {
                    drawCircle(
                        color = AlumTealDark,
                        radius = 4.5f,
                        center = Offset(xs[c], ys[r]),
                    )
                }
            }
        }

        // 5. Computed bay widths underneath grid (no x1/y1 labels!)
        val dimY = padTop + availH + 24f
        for (c in 0 until wall.columns) {
            val cx = (xs[c] + xs[c + 1]) / 2f
            val bayW = bayWidths[c]
            val label = if (unit == UnitSystem.METRIC) "$bayW" else formatLength(bayW, unit)
            if (xs[c + 1] - xs[c] > 38f) {
                drawContext.canvas.nativeCanvas.drawText(label, cx, dimY, bayLabelPaint)
            }
        }
    }
}
