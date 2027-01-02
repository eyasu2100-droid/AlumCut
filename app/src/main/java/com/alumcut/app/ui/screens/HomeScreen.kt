package com.alumcut.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.alumcut.app.model.AlumProject
import com.alumcut.app.ui.theme.AlumAmber
import com.alumcut.app.ui.theme.AlumTeal
import com.alumcut.app.ui.theme.AlumTealDark
import com.alumcut.app.ui.viewmodel.AlumCutUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: AlumCutUiState,
    onCreateProject: (String) -> Unit,
    onOpenProject: (Long) -> Unit,
    onDeleteProject: (AlumProject) -> Unit,
) {
    var showNewDialog by remember { mutableStateOf(false) }
    var showExistingSheet by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Hero card with New Project & Existing Project buttons
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(listOf(AlumTealDark, AlumTeal)))
                        .padding(24.dp),
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "AlumCut-LTZ",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = Color.White,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "LTZ Aluminum Partition Wall\nProfile & Accessory Calculator",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFBAE6FD),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Architecture,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { showNewDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AlumAmber,
                                    contentColor = Color.White,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("New Project", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showExistingSheet = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (state.projects.isEmpty()) "Existing Project"
                                    else "Existing (${state.projects.size})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Compact Rules Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Standard Rules Applied", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Text("• 14 items: L, T, Z, Kick-plate, Mid-rail, 90° & Oval Ferma, 6 accessories + Glazing", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("• Stock: 5,970 mm bars • 1,830 × 3,300 mm glass panels • Leftover pooling", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("• Metric (mm) & FPS (ft/in), shaped grids, single & double doors", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Bottom LTZ Aluminum Profiles Graphic (L, T, and Z cross-sections)
            LtzProfilesGraphicCard(modifier = Modifier.fillMaxWidth())
        }
    }

    // Saved Projects Modal Sheet opened via "Existing Project" button
    if (showExistingSheet) {
        ModalBottomSheet(
            onDismissRequest = { showExistingSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = if (state.projects.isEmpty()) "No Saved Projects Yet" else "Saved Projects (${state.projects.size})",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                if (state.projects.isEmpty()) {
                    Text(
                        text = "Tap New Project on the home screen to create your first LTZ partition project.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(state.projects, key = { it.id }) { project ->
                            val wallCount = state.partitionsFor(project.id).size
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showExistingSheet = false
                                        onOpenProject(project.id)
                                    },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(project.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "$wallCount partition${if (wallCount == 1) "" else "s"} • ${project.unitSystem.shortLabel} • ${dateFmt.format(Date(project.updatedAtEpochMs))}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { onDeleteProject(project) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete project", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewDialog = false },
            title = { Text("New LTZ Project") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Project Name") },
                    placeholder = { Text("e.g. Office Floor 3 Partitions") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    showNewDialog = false
                    onCreateProject(name.ifBlank { "Office Partition Project" })
                }) { Text("Start") }
            },
            dismissButton = {
                TextButton(onClick = { showNewDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun LtzProfilesGraphicCard(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "LTZ Aluminum Profiles",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Cross-Section Guide",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProfileTile(
                    code = "L",
                    subtitle = "Outer Frame",
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                    drawProfile = { w, h, strokeColor ->
                        val t = w * 0.22f
                        val x0 = w * 0.24f
                        val y0 = h * 0.14f
                        val bw = w * 0.56f
                        val bh = h * 0.72f
                        val path = Path().apply {
                            moveTo(x0, y0)
                            lineTo(x0 + t, y0)
                            lineTo(x0 + t, y0 + bh - t)
                            lineTo(x0 + bw, y0 + bh - t)
                            lineTo(x0 + bw, y0 + bh)
                            lineTo(x0, y0 + bh)
                            close()
                        }
                        drawPath(path, Brush.linearGradient(listOf(Color(0xFFCBD5E1), Color(0xFF64748B))))
                        drawPath(path, strokeColor, style = Stroke(width = 2.6f, join = StrokeJoin.Round))
                    },
                )
                ProfileTile(
                    code = "T",
                    subtitle = "Divider",
                    accent = AlumTeal,
                    modifier = Modifier.weight(1f),
                    drawProfile = { w, h, strokeColor ->
                        val x0 = w * 0.16f
                        val y0 = h * 0.16f
                        val tw = w * 0.68f
                        val th = h * 0.68f
                        val fl = h * 0.22f
                        val stem = w * 0.24f
                        val stemX = x0 + (tw - stem) / 2f
                        val path = Path().apply {
                            moveTo(x0, y0)
                            lineTo(x0 + tw, y0)
                            lineTo(x0 + tw, y0 + fl)
                            lineTo(stemX + stem, y0 + fl)
                            lineTo(stemX + stem, y0 + th)
                            lineTo(stemX, y0 + th)
                            lineTo(stemX, y0 + fl)
                            lineTo(x0, y0 + fl)
                            close()
                        }
                        drawPath(path, Brush.linearGradient(listOf(Color(0xFFBAE6FD), Color(0xFF0E7490))))
                        drawPath(path, strokeColor, style = Stroke(width = 2.6f, join = StrokeJoin.Round))
                    },
                )
                ProfileTile(
                    code = "Z",
                    subtitle = "Door Sash",
                    accent = AlumAmber,
                    modifier = Modifier.weight(1f),
                    drawProfile = { w, h, strokeColor ->
                        val x0 = w * 0.16f
                        val y0 = h * 0.16f
                        val zw = w * 0.68f
                        val zh = h * 0.68f
                        val fl = h * 0.21f
                        val web = w * 0.24f
                        val webX = x0 + (zw - web) / 2f
                        val path = Path().apply {
                            moveTo(x0, y0)
                            lineTo(webX + web, y0)
                            lineTo(webX + web, y0 + zh - fl)
                            lineTo(x0 + zw, y0 + zh - fl)
                            lineTo(x0 + zw, y0 + zh)
                            lineTo(webX, y0 + zh)
                            lineTo(webX, y0 + fl)
                            lineTo(x0, y0 + fl)
                            close()
                        }
                        drawPath(path, Brush.linearGradient(listOf(Color(0xFFFDE68A), Color(0xFFD97706))))
                        drawPath(path, strokeColor, style = Stroke(width = 2.6f, join = StrokeJoin.Round))
                    },
                )
            }
        }
    }
}

@Composable
private fun ProfileTile(
    code: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    drawProfile: androidx.compose.ui.graphics.drawscope.DrawScope.(Float, Float, Color) -> Unit,
) {
    val outlineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(modifier = Modifier.size(width = 74.dp, height = 66.dp)) {
                drawProfile(size.width, size.height, outlineColor)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "$code-Profile",
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
