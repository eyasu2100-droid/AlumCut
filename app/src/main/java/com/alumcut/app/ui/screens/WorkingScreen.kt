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
import androidx.compose.material.icons.rounded.ContentCut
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
import com.alumcut.app.model.DoorSpec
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
    var trimMode by remember { mutableStateOf(false) }

    var widthText by remember(wall.id, unit) { mutableStateOf(formatEditableLength(wall.totalWidthMm, unit)) }
    val door0Width = wall.doorSpecFor(0).widthMm
    var doorWidthText by remember(wall.id, unit, door0Width) { mutableStateOf(formatEditableLength(door0Width, unit)) }

    if (trimMode) {
        com.alumcut.app.ui.components.TrimFocusOverlay(
            wall = wall,
            unit = unit,
            onAddTrim = { trim ->
                onUpdateWall { w -> w.copy(trimCutouts = w.trimCutouts + trim) }
            },
            onUpdateTrim = { updated ->
                onUpdateWall { w ->
                    w.copy(trimCutouts = w.trimCutouts.map { if (it.id == updated.id) updated else it })
                }
            },
            onDeleteTrim = { trimId ->
                onUpdateWall { w ->
                    w.copy(trimCutouts = w.trimCutouts.filterNot { it.id == trimId })
                }
            },
            onExitTrimMode = { trimMode = false },
        )
        return
    }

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
                    // Trim icon (tap to enter full-screen Trim Focus Mode)
                    IconButton(onClick = { trimMode = true }) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Rounded.ContentCut,
                            contentDescription = "Trim partition",
                            tint = if (wall.trimCutouts.isNotEmpty()) AlumAmber else MaterialTheme.colorScheme.onSurface,
                        )
                    }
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

            // Line 1: Bays dropdown (1..15) next to Rows dropdown (1..6)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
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

                Box {
                    FilterChip(
                        selected = true,
                        onClick = { rowsExpanded = true },
                        label = { Text("Rows: ${wall.rows}") },
                        trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null) },
                    )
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
            }

            // Line 2: Auto-computed H and HD pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfoPill("H", formatLength(wall.computedHeightMm, unit))
                if (wall.doorGroups().isNotEmpty()) {
                    InfoPill("HD", formatLength(wall.computedDoorHeightMm(), unit), highlight = true)
                }
            }

            val unitSuffix = if (unit == UnitSystem.METRIC) "mm" else "ft"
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

            // Main gridded working area: Auto-fit Canvas + Right R1/R2 boxes + Bottom inside W box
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(gridHeight),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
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

                    // Bottom inside diagram: Editable W (total width) box matching R1/R2 style
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 82.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        OutlinedTextField(
                            value = widthText,
                            onValueChange = { txt ->
                                widthText = txt
                                parseLengthToMm(txt, unit)?.let { mm ->
                                    onUpdateWall { it.copy(totalWidthMm = mm) }
                                }
                            },
                            label = {
                                Text(
                                    "W ($unitSuffix)",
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
                            modifier = Modifier.width(136.dp),
                        )
                    }
                }
            }

            Text(
                "Tap any grid line to remove/restore it • Double-tap a cell to toggle a door",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Door Width(s) and D1 / D2 boxes placed directly under each door width box
            val doorGroups = wall.doorGroups()

            if (doorGroups.size <= 1) {
                val spec = wall.doorSpecFor(0)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = doorWidthText,
                        onValueChange = { txt ->
                            doorWidthText = txt
                            parseLengthToMm(txt, unit)?.let { mm ->
                                onUpdateWall { it.withDoorWidth(0, mm) }
                            }
                        },
                        label = { Text("Door width ($unitSuffix)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (spec.isDoubleDoor) {
                        DoubleDoorControlCard(
                            title = "Double Door (${formatLength(spec.widthMm, unit)})",
                            spec = spec,
                            unit = unit,
                            unitSuffix = unitSuffix,
                            wallId = wall.id,
                            groupIndex = 0,
                            onUpdateWall = onUpdateWall,
                        )
                    }
                }
            } else {
                // Separate Door width box for each opening, with D1 and D2 nested directly under its door width box
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    doorGroups.forEachIndexed { gIdx, _ ->
                        val spec = wall.doorSpecFor(gIdx)
                        var dText by remember(wall.id, gIdx, unit, spec.widthMm) {
                            mutableStateOf(formatEditableLength(spec.widthMm, unit))
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = dText,
                                onValueChange = { txt ->
                                    dText = txt
                                    parseLengthToMm(txt, unit)?.let { mm ->
                                        onUpdateWall { it.withDoorWidth(gIdx, mm) }
                                    }
                                },
                                label = { Text("Door ${gIdx + 1} width ($unitSuffix)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (spec.isDoubleDoor) {
                                DoubleDoorControlCard(
                                    title = "Double Door ${gIdx + 1}",
                                    spec = spec,
                                    unit = unit,
                                    unitSuffix = unitSuffix,
                                    wallId = wall.id,
                                    groupIndex = gIdx,
                                    compact = true,
                                    onUpdateWall = onUpdateWall,
                                )
                            }
                        }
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
private fun DoubleDoorControlCard(
    title: String,
    spec: DoorSpec,
    unit: UnitSystem,
    unitSuffix: String,
    wallId: Long,
    groupIndex: Int,
    compact: Boolean = false,
    onUpdateWall: ((PartitionWall) -> PartitionWall) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = AlumAmber.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, AlumAmber.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = AlumAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (spec.doubleDoorStyle == DoubleDoorStyle.SYMMETRIC) {
                            "2× ${formatLength(spec.widthMm / 2, unit)}"
                        } else {
                            "${formatLength(spec.resolvedLeaf1Mm, unit)} + ${formatLength(spec.resolvedLeaf2Mm, unit)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FilterChip(
                    selected = true,
                    onClick = {
                        val next = if (spec.doubleDoorStyle == DoubleDoorStyle.SYMMETRIC) {
                            DoubleDoorStyle.ASYMMETRIC
                        } else {
                            DoubleDoorStyle.SYMMETRIC
                        }
                        onUpdateWall { it.withDoorStyle(groupIndex, next) }
                    },
                    label = { Text(spec.doubleDoorStyle.shortLabel, style = MaterialTheme.typography.labelSmall) },
                )
            }

            if (spec.doubleDoorStyle == DoubleDoorStyle.ASYMMETRIC) {
                var d1Text by remember(wallId, groupIndex, unit, spec.resolvedLeaf1Mm) {
                    mutableStateOf(formatEditableLength(spec.resolvedLeaf1Mm, unit))
                }
                var d2Text by remember(wallId, groupIndex, unit, spec.resolvedLeaf2Mm) {
                    mutableStateOf(formatEditableLength(spec.resolvedLeaf2Mm, unit))
                }
                if (compact) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = d1Text,
                            onValueChange = { txt ->
                                d1Text = txt
                                parseLengthToMm(txt, unit)?.let { d1Mm ->
                                    onUpdateWall { it.withAsymmetricLeaves(groupIndex, d1Mm, spec.resolvedLeaf2Mm) }
                                }
                            },
                            label = { Text("D1 ($unitSuffix)", style = MaterialTheme.typography.labelSmall) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.labelMedium,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = d2Text,
                            onValueChange = { txt ->
                                d2Text = txt
                                parseLengthToMm(txt, unit)?.let { d2Mm ->
                                    onUpdateWall { it.withAsymmetricLeaves(groupIndex, spec.resolvedLeaf1Mm, d2Mm) }
                                }
                            },
                            label = { Text("D2 ($unitSuffix)", style = MaterialTheme.typography.labelSmall) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.labelMedium,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = d1Text,
                            onValueChange = { txt ->
                                d1Text = txt
                                parseLengthToMm(txt, unit)?.let { d1Mm ->
                                    onUpdateWall { it.withAsymmetricLeaves(groupIndex, d1Mm, spec.resolvedLeaf2Mm) }
                                }
                            },
                            label = { Text("D1 ($unitSuffix)", style = MaterialTheme.typography.labelSmall) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.labelMedium,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = d2Text,
                            onValueChange = { txt ->
                                d2Text = txt
                                parseLengthToMm(txt, unit)?.let { d2Mm ->
                                    onUpdateWall { it.withAsymmetricLeaves(groupIndex, spec.resolvedLeaf1Mm, d2Mm) }
                                }
                            },
                            label = { Text("D2 ($unitSuffix)", style = MaterialTheme.typography.labelSmall) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.labelMedium,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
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
