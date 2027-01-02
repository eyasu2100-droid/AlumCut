package com.alumcut.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.alumcut.app.model.PartitionWall
import com.alumcut.app.model.TrimCorner
import com.alumcut.app.model.TrimCutout
import com.alumcut.app.model.UnitSystem
import com.alumcut.app.model.formatEditableLength
import com.alumcut.app.model.parseLengthToMm
import com.alumcut.app.ui.theme.AlumAmber
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Full-screen distraction-free Trim Mode.
 * Removes all other icons/controls except the highlighted Trim icon.
 * User drags directly on the partition wall to draw trim cutouts;
 * an editable L × H dimension box appears right around each trimmed part.
 */
@Composable
fun TrimFocusOverlay(
    wall: PartitionWall,
    unit: UnitSystem,
    onAddTrim: (TrimCutout) -> Unit,
    onUpdateTrim: (TrimCutout) -> Unit,
    onDeleteTrim: (String) -> Unit,
    onExitTrimMode: () -> Unit,
) {
    val density = LocalDensity.current
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragCurrent by remember { mutableStateOf<Offset?>(null) }

    val totalW = wall.computedBayWidthsMm().sum().coerceAtLeast(100).toFloat()
    val totalH = wall.computedHeightMm.coerceAtLeast(100).toFloat()
    val unitSuffix = if (unit == UnitSystem.METRIC) "mm" else "ft"

    BackHandler(onBack = onExitTrimMode)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
    ) {
        // Clear full-screen partition wall drawing area with direct drag-to-trim gesture
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 16.dp, top = 66.dp, bottom = 20.dp),
        ) {
            val boxW = with(density) { maxWidth.toPx() }
            val boxH = with(density) { maxHeight.toPx() }

            val padLeft = 10f
            val padRight = 10f
            val padTop = 14f
            val padBottom = 30f
            val availW = (boxW - padLeft - padRight).coerceAtLeast(40f)
            val availH = (boxH - padTop - padBottom).coerceAtLeast(40f)
            val scale = min(availW / totalW, availH / totalH)
            val drawW = totalW * scale
            val drawH = totalH * scale
            val originX = padLeft + (availW - drawW) / 2f
            val originY = padTop + (availH - drawH) / 2f

            // Base partition wall rendered cleanly across full screen
            PartitionGridCanvas(
                wall = wall,
                unit = unit,
                onToggleHorizontal = { _, _ -> },
                onToggleVertical = { _, _ -> },
                onDoubleTapCell = { _, _ -> },
                modifier = Modifier.fillMaxSize(),
            )

            // Drag-to-draw trim overlay canvas
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(wall.id, drawW, drawH, originX, originY, totalW, totalH) {
                        detectDragGestures(
                            onDragStart = { start ->
                                dragStart = start
                                dragCurrent = start
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                dragCurrent = change.position
                            },
                            onDragCancel = {
                                dragStart = null
                                dragCurrent = null
                            },
                            onDragEnd = {
                                val s = dragStart
                                val e = dragCurrent
                                dragStart = null
                                dragCurrent = null
                                if (s != null && e != null) {
                                    val lPx = min(s.x, e.x).coerceIn(originX, originX + drawW)
                                    val rPx = max(s.x, e.x).coerceIn(originX, originX + drawW)
                                    val tPx = min(s.y, e.y).coerceIn(originY, originY + drawH)
                                    val bPx = max(s.y, e.y).coerceIn(originY, originY + drawH)
                                    val rw = rPx - lPx
                                    val rh = bPx - tPx
                                    if (rw >= 18f && rh >= 18f) {
                                        val snapMargin = with(density) { 16.dp.toPx() }
                                        val nearL = (lPx - originX) < snapMargin
                                        val nearR = (originX + drawW - rPx) < snapMargin
                                        val nearT = (tPx - originY) < snapMargin
                                        val nearB = (originY + drawH - bPx) < snapMargin

                                        val corner = when {
                                            nearT && nearL -> TrimCorner.TOP_LEFT
                                            nearT && nearR -> TrimCorner.TOP_RIGHT
                                            nearB && nearL -> TrimCorner.BOTTOM_LEFT
                                            nearB && nearR -> TrimCorner.BOTTOM_RIGHT
                                            else -> TrimCorner.INTERIOR
                                        }

                                        val lenMm = (((rw / drawW) * totalW) / 10f).roundToInt().coerceAtLeast(5) * 10
                                        val hMm = (((rh / drawH) * totalH) / 10f).roundToInt().coerceAtLeast(5) * 10

                                        onAddTrim(
                                            TrimCutout(
                                                id = UUID.randomUUID().toString(),
                                                lengthMm = lenMm.coerceAtMost(totalW.toInt()),
                                                heightMm = hMm.coerceAtMost(totalH.toInt()),
                                                normLeft = ((lPx - originX) / drawW).coerceIn(0f, 0.9f),
                                                normTop = ((tPx - originY) / drawH).coerceIn(0f, 0.9f),
                                                corner = corner,
                                            )
                                        )
                                    }
                                }
                            },
                        )
                    },
            ) {
                val s = dragStart
                val e = dragCurrent
                if (s != null && e != null) {
                    val l = min(s.x, e.x)
                    val t = min(s.y, e.y)
                    val rect = Rect(l, t, max(s.x, e.x), max(s.y, e.y))
                    drawRect(
                        color = AlumAmber.copy(alpha = 0.25f),
                        topLeft = rect.topLeft,
                        size = rect.size,
                    )
                    drawRect(
                        color = Color(0xFFDC2626),
                        topLeft = rect.topLeft,
                        size = rect.size,
                        style = Stroke(width = 3.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)),
                    )
                }
            }

            // Floating editable L × H dimension box anchored right around each trimmed part
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                focusedLabelColor = Color(0xFFDC2626),
                unfocusedLabelColor = Color(0xFFDC2626),
                focusedBorderColor = Color(0xFFDC2626),
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            )

            val cardWidthPx = with(density) { 200.dp.toPx() }
            val cardHeightPx = with(density) { 98.dp.toPx() }
            val gapPx = with(density) { 8.dp.toPx() }

            wall.trimCutouts.forEach { trim ->
                val tw = (trim.lengthMm / totalW * drawW).coerceIn(10f, drawW)
                val th = (trim.heightMm / totalH * drawH).coerceIn(10f, drawH)
                val anchorX = when (trim.corner) {
                    TrimCorner.TOP_LEFT, TrimCorner.BOTTOM_LEFT -> originX + tw * 0.5f
                    TrimCorner.TOP_RIGHT, TrimCorner.BOTTOM_RIGHT -> originX + drawW - tw * 0.5f
                    TrimCorner.INTERIOR -> originX + trim.normLeft * drawW + tw * 0.5f
                }
                val anchorY = when (trim.corner) {
                    TrimCorner.TOP_LEFT, TrimCorner.TOP_RIGHT -> originY + th + gapPx
                    TrimCorner.BOTTOM_LEFT, TrimCorner.BOTTOM_RIGHT -> originY + drawH - th - cardHeightPx - gapPx
                    TrimCorner.INTERIOR -> originY + trim.normTop * drawH + th + gapPx
                }

                val clampedX = (anchorX - cardWidthPx / 2f).coerceIn(4f, (boxW - cardWidthPx - 4f).coerceAtLeast(4f))
                val clampedY = anchorY.coerceIn(4f, (boxH - cardHeightPx - 4f).coerceAtLeast(4f))

                var lText by remember(trim.id, unit, trim.lengthMm) {
                    mutableStateOf(formatEditableLength(trim.lengthMm, unit))
                }
                var hText by remember(trim.id, unit, trim.heightMm) {
                    mutableStateOf(formatEditableLength(trim.heightMm, unit))
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    border = BorderStroke(1.5.dp, Color(0xFFDC2626)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .width(200.dp)
                        .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) },
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        ) {
                            Text(
                                text = trim.corner.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFDC2626),
                                fontWeight = FontWeight.Bold,
                            )
                            IconButton(
                                onClick = { onDeleteTrim(trim.id) },
                                modifier = Modifier.size(20.dp),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove trim", modifier = Modifier.size(14.dp), tint = Color(0xFFDC2626))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = lText,
                                onValueChange = { txt ->
                                    lText = txt
                                    parseLengthToMm(txt, unit)?.let { mm ->
                                        onUpdateTrim(trim.copy(lengthMm = mm.coerceAtLeast(10)))
                                    }
                                },
                                label = { Text("L ($unitSuffix)", style = MaterialTheme.typography.labelSmall) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.labelMedium,
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = hText,
                                onValueChange = { txt ->
                                    hText = txt
                                    parseLengthToMm(txt, unit)?.let { mm ->
                                        onUpdateTrim(trim.copy(heightMm = mm.coerceAtLeast(10)))
                                    }
                                },
                                label = { Text("H ($unitSuffix)", style = MaterialTheme.typography.labelSmall) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.labelMedium,
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // ONLY the highlighted Trim icon remains on screen (top-right)
        Surface(
            onClick = onExitTrimMode,
            shape = CircleShape,
            color = AlumAmber,
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 14.dp, end = 14.dp)
                .size(48.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.ContentCut,
                    contentDescription = "Exit Trim Mode",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}
