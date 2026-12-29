package com.alumcut.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.alumcut.app.model.AlumProject
import com.alumcut.app.model.DoubleDoorStyle
import com.alumcut.app.model.PartitionWall
import com.alumcut.app.model.UnitSystem
import com.alumcut.app.model.formatEditableLength
import com.alumcut.app.model.formatLength
import com.alumcut.app.model.parseLengthToMm
import com.alumcut.app.ui.components.PartitionGridCanvas
import com.alumcut.app.ui.theme.AlumAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkingScreen(
    project: AlumProject,
    wall: PartitionWall,
    savedPartitions: List<PartitionWall>,
    onBack: () -> Unit,
    onChangeUnit: (UnitSystem) -> Unit,
    onSaveWall: () -> Unit,
    onCalculate: () -> Unit,
    onUpdateWall: ((PartitionWall) -> PartitionWall) -> Unit,
    onToggleHorizontal: (Int, Int) -> Unit,
    onToggleVertical: (Int, Int) -> Unit,
    onDoubleTapCell: (Int, Int) -> Unit,
    onToggleDoubleDoorStyle: () -> Unit,
    onEditSavedWall: (PartitionWall) -> Unit,
    onDeleteSavedWall: (PartitionWall) -> Unit,
) {
    val unit = project.unitSystem
    var unitsExpanded by remember { mutableStateOf(false) }
    var baysExpanded by remember { mutableStateOf(false) }
    var rowsExpanded by remember { mutableStateOf(false) }

    var widthText by remember(wall.id, unit) { mutableStateOf(formatEditableLength(wall.totalWidthMm, unit)) }
    var doorWidthText by remember(wall.id, unit) { mutableStateOf(formatEditableLength(wall.doorWidthMm, unit)) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(project.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${wall.name} • ${savedPartitions.size} saved",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Box {
                        OutlinedButton(
                            onClick = { unitsExpanded = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Text(unit.shortLabel, style = MaterialTheme.typography.labelMedium)
                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        DropdownMenu(expanded = unitsExpanded, onDismissRequest = { unitsExpanded = false }) {
                            UnitSystem.entries.forEach { u ->
                                DropdownMenuItem(
                                    text = { Text(u.label) },
                                    onClick = {
                                        onChangeUnit(u)
                                        unitsExpanded = false
                                    },
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(onClick = onSaveWall) {
                        Icon(Icons.Rounded.Save, contentDescription = "Save partition")
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onSaveWall,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(46.dp),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save & Next")
                    }
                    Button(
                        onClick = onCalculate,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AlumAmber,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.2f).height(46.dp),
                    ) {
                        Icon(Icons.Rounded.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Calculate")
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Saved partition chips strip
            if (savedPartitions.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(savedPartitions, key = { it.id }) { p ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (p.id == wall.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.clickable { onEditSavedWall(p) },
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${p.name} (${formatLength(p.totalWidthMm, unit)})",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                                IconButton(
                                    onClick = { onDeleteSavedWall(p) },
                                    modifier = Modifier.size(20.dp),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Top controls row: Bays dropdown (1..15) + computed H & HD chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    FilterChip(
                        selected = true,
                        onClick = { baysExpanded = true },
                        label = { Text("Bays: ${wall.columns}") },
                        trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null) },
                    )
                    DropdownMenu(expanded = baysExpanded, onDismissRequest = { baysExpanded = false }) {
                        (1..15).forEach { count ->
                            DropdownMenuItem(
                                text = { Text("$count bay${if (count == 1) "" else "s"}") },
                                onClick = {
                                    onUpdateWall { it.withGridSize(count, it.rows) }
                                    baysExpanded = false
                                },
                            )
                        }
                    }
                }

                // Auto-computed H and HD chips (never typed manually)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoPill("H", formatLength(wall.computedHeightMm, unit))
                    if (wall.doorGroups().isNotEmpty()) {
                        InfoPill("HD", formatLength(wall.computedDoorHeightMm(), unit), highlight = true)
                    }
                }
            }

            // Main gridded working area: Left=Rows dropdown, Center=Auto-fit Canvas, Right=Row height boxes
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val gridHeight = when {
                    wall.rows >= 5 -> 420.dp
                    wall.rows == 4 -> 360.dp
                    else -> 310.dp
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(gridHeight)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Left side: Rows dropdown (1..6)
                    Box(modifier = Modifier.width(60.dp)) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { rowsExpanded = true },
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text("Rows", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${wall.rows}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            }
                        }
                        DropdownMenu(expanded = rowsExpanded, onDismissRequest = { rowsExpanded = false }) {
                            (1..6).forEach { count ->
                                DropdownMenuItem(
                                    text = { Text("$count row${if (count == 1) "" else "s"}") },
                                    onClick = {
                                        onUpdateWall { it.withGridSize(it.columns, count) }
                                        rowsExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    // Center: Auto-fitted interactive grid canvas (always fits cleanly on screen)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 2.dp),
                    ) {
                        PartitionGridCanvas(
                            wall = wall,
                            unit = unit,
                            onToggleHorizontal = onToggleHorizontal,
                            onToggleVertical = onToggleVertical,
                            onDoubleTapCell = onDoubleTapCell,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    // Right side: Editable row height input box per row (TOP row -> BOTTOM row)
                    Column(
                        modifier = Modifier
                            .width(80.dp)
                            .fillMaxHeight()
                            .padding(start = 2.dp, top = 8.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        val rowFieldColors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedLabelColor = MaterialTheme.colorScheme.primary,
                            unfocusedLabelColor = MaterialTheme.colorScheme.primary,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            cursorColor = MaterialTheme.colorScheme.primary,
                        )
                        for (r in (wall.rows - 1) downTo 0) {
                            val currentVal = wall.rowHeightsMm.getOrElse(r) { 690 }
                            var rowText by remember(wall.id, wall.rows, r, unit, currentVal) {
                                mutableStateOf(formatEditableLength(currentVal, unit))
                            }
                            OutlinedTextField(
                                value = rowText,
                                onValueChange = { txt ->
                                    rowText = txt
                                    parseLengthToMm(txt, unit)?.let { mm ->
                                        onUpdateWall { w ->
                                            val list = w.rowHeightsMm.toMutableList()
                                            while (list.size < w.rows) list.add(690)
                                            list[r] = mm
                                            w.copy(rowHeightsMm = list)
                                        }
                                    }
                                },
                                label = {
                                    Text(
                                        "R${r + 1}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.labelMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontFeatureSettings = "tnum",
                                ),
                                colors = rowFieldColors,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            Text(
                "Tap any grid line to remove/restore it • Double-tap a cell to toggle a door",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Bottom input boxes: W and Door Width (WD)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = widthText,
                    onValueChange = { txt ->
                        widthText = txt
                        parseLengthToMm(txt, unit)?.let { mm ->
                            onUpdateWall { it.copy(totalWidthMm = mm) }
                        }
                    },
                    label = { Text("W (${if (unit == UnitSystem.METRIC) "mm" else "ft"})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = doorWidthText,
                    onValueChange = { txt ->
                        doorWidthText = txt
                        parseLengthToMm(txt, unit)?.let { mm ->
                            onUpdateWall { it.copy(doorWidthMm = mm) }
                        }
                    },
                    label = { Text("Door width (${if (unit == UnitSystem.METRIC) "mm" else "ft"})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
            }

            // Double door style toggle when WD > 900 mm
            if (wall.doorGroups().isNotEmpty() && wall.doorWidthMm > 900) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AlumAmber.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AlumAmber.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Double Door Detected (WD > 900 mm)", style = MaterialTheme.typography.labelLarge, color = AlumAmber)
                            Text(
                                if (wall.doubleDoorStyle == DoubleDoorStyle.SYMMETRIC) {
                                    "Symmetric: 2 leaves of ${wall.doorWidthMm / 2} mm"
                                } else {
                                    "Asymmetric: 900 mm + ${wall.doorWidthMm - 900} mm leaves"
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        FilterChip(
                            selected = true,
                            onClick = onToggleDoubleDoorStyle,
                            label = { Text(wall.doubleDoorStyle.shortLabel) },
                        )
                    }
                }
            }

            // Bay width readout strip
            val bays = wall.computedBayWidthsMm()
            Text(
                "Bay widths: ${bays.joinToString(" | ") { formatLength(it, unit) }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InfoPill(label: String, value: String, highlight: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (highlight) AlumAmber.copy(alpha = 0.15f) else MaterialTheme.colorScheme.primaryContainer,
    ) {
        Text(
            text = "$label = $value",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.Bold),
            color = if (highlight) AlumAmber else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}
