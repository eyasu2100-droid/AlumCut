package com.alumcut.app.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import com.alumcut.app.model.DoubleDoorStyle
import com.alumcut.app.model.PartitionWall
import com.alumcut.app.model.UnitSystem
import com.alumcut.app.model.formatLength
import com.alumcut.app.ui.theme.AlumAmber
import com.alumcut.app.ui.theme.AlumKickBlue
import kotlin.math.abs
import kotlin.math.min

private data class GridGeometry(
    val xCoords: List<Float>, // size cols + 1, left to right
    val yCoords: List<Float>, // size rows + 1, BOTTOM (index 0) to TOP (index rows)
)

/**
 * Auto-fitted interactive LTZ partition wall grid canvas.
 * - Uniformly scales and centers the full partition diagram inside available screen bounds.
 * - Adapts colors cleanly to both Light Mode and Dark Mode.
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

    val outerFrameColor = MaterialTheme.colorScheme.primary
    val innerDividerColor = MaterialTheme.colorScheme.secondary
    val labelArgb = MaterialTheme.colorScheme.onSurface.toArgb()
    val doorTagArgb = MaterialTheme.colorScheme.tertiary.toArgb()
    val glassFillColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(wall.columns, wall.rows, wall.totalWidthMm, wall.rowHeightsMm, wall.doorCells, wall.doorWidthMm, wall.doorSpecs, wall.doubleDoorStyle) {
                detectTapGestures(
                    onTap = { offset ->
                        val g = geom ?: return@detectTapGestures
                        val hitThreshold = 24f
                        var bestDist = hitThreshold
                        var hitAction: (() -> Unit)? = null

                        // Check horizontal segments
                        for (r in 0..wall.rows) {
                            val y = g.yCoords.getOrNull(r) ?: continue
                            for (c in 0 until wall.columns) {
                                val x1 = g.xCoords.getOrNull(c) ?: continue
                                val x2 = g.xCoords.getOrNull(c + 1) ?: continue
                                if (offset.x in (x1 + 6f)..(x2 - 6f)) {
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
                                if (offset.y in (yTop + 6f)..(yBot - 6f)) {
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
        val padLeft = 10f
        val padRight = 10f
        val padTop = 14f
        val padBottom = 30f

        val availW = (size.width - padLeft - padRight).coerceAtLeast(32f)
        val availH = (size.height - padTop - padBottom).coerceAtLeast(32f)

        val bayWidths = wall.computedBayWidthsMm()
        val rowHeights = wall.rowHeightsMm.take(wall.rows).map { it.coerceAtLeast(100) }
        val totalW = bayWidths.sum().coerceAtLeast(1).toFloat()
        val totalH = rowHeights.sum().coerceAtLeast(1).toFloat()

        // Uniform aspect-preserving auto-fit centered inside available bounds
        val scale = min(availW / totalW, availH / totalH)
        val drawW = totalW * scale
        val drawH = totalH * scale
        val originX = padLeft + (availW - drawW) / 2f
        val originY = padTop + (availH - drawH) / 2f

        val xs = mutableListOf(originX)
        var accX = 0f
        for (bw in bayWidths) {
            accX += bw
            xs.add(originX + accX * scale)
        }

        // BOTTOM (index 0) -> TOP (index rows)
        val bottomY = originY + drawH
        val ys = mutableListOf(bottomY)
        var accY = 0f
        for (rh in rowHeights) {
            accY += rh
            ys.add(bottomY - accY * scale)
        }

        geom = GridGeometry(xs, ys)

        val inactiveDash = PathEffect.dashPathEffect(floatArrayOf(7f, 7f), 0f)
        val swingDash = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
        val outerStroke = (if (wall.columns > 8) 4.5f else 6.8f)
        val innerStroke = (if (wall.columns > 8) 3.0f else 4.6f)

        val bayLabelPaint = Paint().apply {
            isAntiAlias = true
            color = labelArgb
            textSize = if (wall.columns > 6) 14f else 18f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // 1. Cell glass fills for non-door enclosed cells
        for (r in 0 until wall.rows) {
            val yBot = ys[r]
            val yTop = ys[r + 1]
            for (c in 0 until wall.columns) {
                val x1 = xs[c]
                val x2 = xs[c + 1]
                val cellRect = Rect(x1, yTop, x2, yBot)
                if (!wall.hasDoorCell(r, c) && wall.isCellEnclosed(r, c)) {
                    drawRect(
                        color = glassFillColor,
                        topLeft = cellRect.topLeft,
                        size = cellRect.size,
                    )
                }
            }
        }

        // 1b. Door openings (merged across adjacent door cells/rows so vertical divider follows D1/D2, never grid lines)
        val doorGroups = wall.doorGroups()
        val doorRows = wall.doorRows()
        if (doorGroups.isNotEmpty() && doorRows.isNotEmpty()) {
            val rMin = doorRows.first()
            val rMax = doorRows.last()
            val yBot = ys[rMin]
            val yTop = ys[rMax + 1]
            doorGroups.forEachIndexed { dIdx, group ->
                val x1 = xs[group.first()]
                val x2 = xs[group.last() + 1]
                val openRect = Rect(x1, yTop, x2, yBot)
                drawRect(
                    color = AlumAmber.copy(alpha = 0.18f),
                    topLeft = openRect.topLeft,
                    size = openRect.size,
                )
                val inset = min(5f, min(openRect.width, openRect.height) * 0.08f)
                val doorRect = Rect(x1 + inset, yTop + inset, x2 - inset, yBot)
                drawRect(
                    color = AlumAmber,
                    topLeft = doorRect.topLeft,
                    size = doorRect.size,
                    style = Stroke(width = 2.8f),
                )
                val midY = doorRect.bottom - doorRect.height * 0.43f
                drawLine(AlumAmber, Offset(doorRect.left, midY), Offset(doorRect.right, midY), strokeWidth = 2.5f)
                val dSpec = wall.doorSpecFor(dIdx)
                if (dSpec.isDoubleDoor) {
                    val splitRatio = when (dSpec.doubleDoorStyle) {
                        DoubleDoorStyle.SYMMETRIC -> 0.5f
                        DoubleDoorStyle.ASYMMETRIC -> {
                            val sum = (dSpec.resolvedLeaf1Mm + dSpec.resolvedLeaf2Mm).coerceAtLeast(1)
                            (dSpec.resolvedLeaf1Mm.toFloat() / sum).coerceIn(0.18f, 0.85f)
                        }
                    }
                    val splitX = doorRect.left + doorRect.width * splitRatio
                    drawLine(AlumAmber, Offset(splitX, doorRect.top), Offset(splitX, doorRect.bottom), 2.8f)
                    drawLine(AlumAmber.copy(alpha = 0.8f), Offset(doorRect.left, doorRect.top), Offset(splitX, doorRect.center.y), 1.4f, pathEffect = swingDash)
                    drawLine(AlumAmber.copy(alpha = 0.8f), Offset(splitX, doorRect.center.y), Offset(doorRect.left, doorRect.bottom), 1.4f, pathEffect = swingDash)
                    drawLine(AlumAmber.copy(alpha = 0.8f), Offset(doorRect.right, doorRect.top), Offset(splitX, doorRect.center.y), 1.4f, pathEffect = swingDash)
                    drawLine(AlumAmber.copy(alpha = 0.8f), Offset(splitX, doorRect.center.y), Offset(doorRect.right, doorRect.bottom), 1.4f, pathEffect = swingDash)
                    if (openRect.width > 56f && openRect.height > 40f && dSpec.doubleDoorStyle == DoubleDoorStyle.ASYMMETRIC) {
                        val leafPaint = Paint(bayLabelPaint).apply {
                            color = doorTagArgb
                            textSize = min(13f, openRect.width * 0.14f)
                        }
                        drawContext.canvas.nativeCanvas.drawText("D1", (doorRect.left + splitX) / 2f, midY + 18f, leafPaint)
                        drawContext.canvas.nativeCanvas.drawText("D2", (splitX + doorRect.right) / 2f, midY + 18f, leafPaint)
                    }
                } else {
                    drawLine(AlumAmber.copy(alpha = 0.8f), Offset(doorRect.right, doorRect.top), Offset(doorRect.left, doorRect.center.y), 1.6f, pathEffect = swingDash)
                    drawLine(AlumAmber.copy(alpha = 0.8f), Offset(doorRect.left, doorRect.center.y), Offset(doorRect.right, doorRect.bottom), 1.6f, pathEffect = swingDash)
                }
                if (openRect.width > 48f && openRect.height > 36f) {
                    val tag = if (dSpec.isDoubleDoor) "2×D${dIdx + 1}" else "D${dIdx + 1}"
                    val dp = Paint(bayLabelPaint).apply {
                        color = doorTagArgb
                        textSize = min(15f, openRect.width * 0.2f)
                    }
                    drawContext.canvas.nativeCanvas.drawText(tag, openRect.center.x, midY - 8f, dp)
                }
            }
        }

        // 2. Horizontal grid lines (skip strictly interior horizontal lines inside a multi-row door)
        for (r in 0..wall.rows) {
            val y = ys[r]
            for (c in 0 until wall.columns) {
                if (r in 1 until wall.rows && wall.hasDoorCell(r - 1, c) && wall.hasDoorCell(r, c)) continue
                val x1 = xs[c]
                val x2 = xs[c + 1]
                val active = wall.isHorizontalActive(r, c)
                val color = when {
                    !active -> Color(0x6694A3B8)
                    r == 0 -> AlumKickBlue
                    r == wall.rows -> outerFrameColor
                    else -> innerDividerColor
                }
                val strokeW = when {
                    !active -> 2.0f
                    r == 0 || r == wall.rows -> outerStroke
                    else -> innerStroke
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

        // 3. Vertical grid lines (skip internal vertical line between adjacent door cells so asymmetric door divider is independent)
        for (c in 0..wall.columns) {
            val x = xs[c]
            for (r in 0 until wall.rows) {
                if (c in 1 until wall.columns && wall.hasDoorCell(r, c - 1) && wall.hasDoorCell(r, c)) continue
                val yBot = ys[r]
                val yTop = ys[r + 1]
                val active = wall.isVerticalActive(r, c)
                val isOuter = (c == 0 || c == wall.columns)
                val color = when {
                    !active -> Color(0x6694A3B8)
                    isOuter -> outerFrameColor
                    else -> innerDividerColor
                }
                val strokeW = when {
                    !active -> 2.0f
                    isOuter -> outerStroke
                    else -> innerStroke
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

        // 4. Joint node circles
        val nodeR = if (wall.columns > 8) 3f else 4.2f
        for (r in 0..wall.rows) {
            for (c in 0..wall.columns) {
                val up = r < wall.rows && wall.isVerticalActive(r, c)
                val down = r > 0 && wall.isVerticalActive(r - 1, c)
                val right = c < wall.columns && wall.isHorizontalActive(r, c)
                val left = c > 0 && wall.isHorizontalActive(r, c - 1)
                if (up || down || left || right) {
                    drawCircle(color = outerFrameColor, radius = nodeR, center = Offset(xs[c], ys[r]))
                }
            }
        }

        // 5. Saved trim cutouts (hatched outline + L × H dimension label)
        val totalWallMmW = totalW.coerceAtLeast(1f)
        val totalWallMmH = totalH.coerceAtLeast(1f)
        val trimRed = Color(0xFFDC2626)
        val trimDash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        wall.trimCutouts.forEach { trim ->
            val tw = (trim.lengthMm / totalWallMmW * drawW).coerceIn(10f, drawW)
            val th = (trim.heightMm / totalWallMmH * drawH).coerceIn(10f, drawH)
            val rect = when (trim.corner) {
                com.alumcut.app.model.TrimCorner.TOP_LEFT -> Rect(originX, originY, originX + tw, originY + th)
                com.alumcut.app.model.TrimCorner.TOP_RIGHT -> Rect(originX + drawW - tw, originY, originX + drawW, originY + th)
                com.alumcut.app.model.TrimCorner.BOTTOM_LEFT -> Rect(originX, originY + drawH - th, originX + tw, originY + drawH)
                com.alumcut.app.model.TrimCorner.BOTTOM_RIGHT -> Rect(originX + drawW - tw, originY + drawH - th, originX + drawW, originY + drawH)
                com.alumcut.app.model.TrimCorner.INTERIOR -> {
                    val tlx = originX + (trim.normLeft.coerceIn(0f, 0.9f) * drawW)
                    val tly = originY + (trim.normTop.coerceIn(0f, 0.9f) * drawH)
                    Rect(tlx, tly, (tlx + tw).coerceAtMost(originX + drawW), (tly + th).coerceAtMost(originY + drawH))
                }
            }
            drawRect(color = trimRed.copy(alpha = 0.16f), topLeft = rect.topLeft, size = rect.size)
            // Hatch lines
            var hx = rect.left + 8f
            while (hx < rect.right + rect.height) {
                drawLine(
                    color = trimRed.copy(alpha = 0.35f),
                    start = Offset(hx.coerceAtMost(rect.right), rect.top + (hx - rect.right).coerceAtLeast(0f)),
                    end = Offset((hx - rect.height).coerceAtLeast(rect.left), (rect.top + (hx - rect.left)).coerceAtMost(rect.bottom)),
                    strokeWidth = 1.4f,
                )
                hx += 11f
            }
            drawRect(color = trimRed, topLeft = rect.topLeft, size = rect.size, style = Stroke(width = 2.6f, pathEffect = trimDash))
            val tPaint = Paint(bayLabelPaint).apply {
                color = 0xFFDC2626.toInt()
                textSize = min(15f, (rect.width * 0.24f).coerceAtLeast(10f))
            }
            drawContext.canvas.nativeCanvas.drawText(
                "${trim.lengthMm}×${trim.heightMm}",
                rect.center.x,
                rect.center.y + 5f,
                tPaint,
            )
        }

        // 6. Computed bay widths cleanly tucked below the auto-fitted grid (no x1/y1 labels!)
        val dimY = bottomY + 20f
        for (c in 0 until wall.columns) {
            val bayPx = xs[c + 1] - xs[c]
            if (bayPx > 26f) {
                val cx = (xs[c] + xs[c + 1]) / 2f
                val label = if (unit == UnitSystem.METRIC) "${bayWidths[c]}" else formatLength(bayWidths[c], unit)
                drawContext.canvas.nativeCanvas.drawText(label, cx, dimY, bayLabelPaint)
            }
        }
    }
}
