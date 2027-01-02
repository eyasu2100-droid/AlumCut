package com.alumcut.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.alumcut.app.model.AlumItem
import com.alumcut.app.model.AlumProject
import com.alumcut.app.model.ProjectCalculationResult
import com.alumcut.app.model.STOCK_BAR_LENGTH_MM
import com.alumcut.app.model.STOCK_GLASS_HEIGHT_MM
import com.alumcut.app.model.STOCK_GLASS_WIDTH_MM
import com.alumcut.app.model.formatLength
import com.alumcut.app.model.formatNumber
import com.alumcut.app.ui.theme.AlumAmber
import com.alumcut.app.ui.theme.AlumEmerald
import com.alumcut.app.ui.theme.AlumTealDark
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    project: AlumProject,
    result: ProjectCalculationResult,
    onBack: () -> Unit,
    onUpdateUnitPrice: (AlumItem, String) -> Unit,
    onLoadExamplePrices: () -> Unit,
    onClearPrices: () -> Unit,
    onShare: () -> Unit,
) {
    val unit = project.unitSystem
    val grandTotal = remember(result, project.unitPrices) {
        AlumItem.entries.sumOf { item ->
            val qty = result.quantities[item] ?: 0L
            val price = project.unitPrices[item.name] ?: 0.0
            qty * price
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Calculation Output", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${project.name} • ${result.partitionResults.size} partition${if (result.partitionResults.size == 1) "" else "s"}",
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
                    IconButton(onClick = onShare) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share report")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // TABLE 1: Quantity & Editable Unit Price
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Table 1 — Quantity & Price",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Row {
                                TextButton(onClick = onLoadExamplePrices, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                    Text("Example Prices", style = MaterialTheme.typography.labelSmall)
                                }
                                if (project.unitPrices.isNotEmpty()) {
                                    TextButton(onClick = onClearPrices, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                        Text("Clear", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Table Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(AlumTealDark, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("#", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.width(22.dp))
                            Text("Item", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.weight(1.35f))
                            Text("Qty", style = MaterialTheme.typography.labelSmall, color = Color.White, textAlign = TextAlign.End, modifier = Modifier.width(56.dp))
                            Text("Unit Price", style = MaterialTheme.typography.labelSmall, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.width(86.dp))
                            Text("Total", style = MaterialTheme.typography.labelSmall, color = Color.White, textAlign = TextAlign.End, modifier = Modifier.width(74.dp))
                        }

                        AlumItem.entries.forEachIndexed { idx, item ->
                            val qty = result.quantities[item] ?: 0L
                            val savedPrice = project.unitPrices[item.name]
                            var priceText by remember(project.id, item.name, savedPrice) {
                                mutableStateOf(
                                    savedPrice?.let {
                                        if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString()
                                    }.orEmpty()
                                )
                            }
                            val liveUnitPrice = priceText.trim().replace(",", "").toDoubleOrNull() ?: 0.0
                            val lineTotal = qty * liveUnitPrice

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f) else Color.Transparent)
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${item.number}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(22.dp),
                                )
                                Column(modifier = Modifier.weight(1.35f)) {
                                    Text(item.displayName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val unitDetail = when {
                                        item.isProfile -> "${item.unitLabel} (${STOCK_BAR_LENGTH_MM}mm)"
                                        item == AlumItem.GLAZING -> "${item.unitLabel} (${STOCK_GLASS_WIDTH_MM}×${STOCK_GLASS_HEIGHT_MM}mm)"
                                        else -> item.unitLabel
                                    }
                                    Text(unitDetail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = formatNumber(qty.toDouble()),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.width(56.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                OutlinedTextField(
                                    value = priceText,
                                    onValueChange = { txt ->
                                        priceText = txt
                                        onUpdateUnitPrice(item, txt)
                                    },
                                    singleLine = true,
                                    placeholder = { Text("0", style = MaterialTheme.typography.labelSmall) },
                                    textStyle = MaterialTheme.typography.labelMedium.copy(
                                        textAlign = TextAlign.End,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.width(80.dp),
                                )
                                Text(
                                    text = formatNumber(lineTotal),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.width(74.dp),
                                )
                            }
                            if (idx == 6) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AlumTealDark,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Grand Total", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(
                                    text = formatNumber(grandTotal),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = Color(0xFFFDE68A),
                                )
                            }
                        }
                    }
                }
            }

            if (result.oversizedCuts.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AlumAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, AlumAmber.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Oversized Cuts (> ${STOCK_BAR_LENGTH_MM} mm)", style = MaterialTheme.typography.titleSmall, color = AlumAmber)
                            result.oversizedCuts.forEach { c ->
                                Text("• ${c.profile.displayName} — ${c.label}: ${formatLength(c.lengthMm, unit)}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            // TABLE 2: One table per profile with Partition | Cut list | Leftover list
            item {
                Text(
                    "Table 2 — Cut List & Leftover List by Profile",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            items(AlumItem.profiles, key = { it.name }) { profile ->
                val totalBars = result.totalBarsByProfile[profile] ?: 0
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = profile.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "$totalBars bar${if (totalBars == 1) "" else "s"} (${STOCK_BAR_LENGTH_MM} mm)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        // Table Header: Partition | Cut list | Leftover list
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(AlumTealDark, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Partition",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.weight(0.95f),
                            )
                            Text(
                                text = "Cut list",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.weight(1.45f),
                            )
                            Text(
                                text = "Leftover list",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1.0f),
                            )
                        }

                        result.partitionResults.forEachIndexed { idx, pr ->
                            val cuts = pr.cutsByProfile[profile].orEmpty()
                            val leftovers = pr.leftoversByProfile[profile].orEmpty()
                            val cutText = if (cuts.isEmpty()) {
                                "—"
                            } else {
                                cuts.joinToString("\n") { c ->
                                    val reuse = if (c.reusedFromPartition != null) " ↺(${c.reusedFromPartition})" else ""
                                    "B${c.barNumber}: ${formatLength(c.lengthMm, unit)}$reuse"
                                }
                            }
                            val leftoverText = if (leftovers.isEmpty()) {
                                "—"
                            } else {
                                leftovers.joinToString("\n") { "B${it.barNumber}: ${formatLength(it.remainingMm, unit)}" }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        else Color.Transparent
                                    )
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = pr.partitionName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(0.95f).padding(end = 6.dp),
                                )
                                Text(
                                    text = cutText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1.45f).padding(end = 6.dp),
                                )
                                Text(
                                    text = leftoverText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = if (leftovers.isNotEmpty()) AlumEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1.0f),
                                )
                            }
                        }
                    }
                }
            }

            // Final reusable leftovers pool summary across all partitions
            val hasFinalLeftovers = result.finalLeftoversByProfile.values.any { it.isNotEmpty() }
            if (hasFinalLeftovers) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, AlumEmerald.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Reusable Leftovers Remaining (Project Pool)",
                                style = MaterialTheme.typography.titleSmall,
                                color = AlumEmerald,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Long offcuts from earlier partitions are automatically reused first (↺) before opening new 5,970 mm bars.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            AlumItem.profiles.forEach { profile ->
                                val poolLeft = result.finalLeftoversByProfile[profile].orEmpty()
                                if (poolLeft.isNotEmpty()) {
                                    Text(
                                        text = "${profile.displayName}: ${poolLeft.joinToString(", ") { "B${it.barNumber}=${formatLength(it.remainingMm, unit)}" }}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // TABLE 3: Glass Cut List (no per-row wastage; wastage % shown at the bottom)
            val glass = result.glassResult
            item {
                Text(
                    "Table 3 — Glass Cut List (${STOCK_GLASS_WIDTH_MM} × ${STOCK_GLASS_HEIGHT_MM} mm)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (glass.oversizedCuts.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AlumAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, AlumAmber.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                "Oversized Glass (> ${STOCK_GLASS_WIDTH_MM} × ${STOCK_GLASS_HEIGHT_MM} mm)",
                                style = MaterialTheme.typography.titleSmall,
                                color = AlumAmber,
                            )
                            glass.oversizedCuts.forEach { g ->
                                Text(
                                    "• ${g.partitionName} (${g.label}): ${g.widthMm} × ${g.heightMm} mm",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Glazing Panels",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${glass.totalPanels} panel${if (glass.totalPanels == 1) "" else "s"} (${STOCK_GLASS_WIDTH_MM} × ${STOCK_GLASS_HEIGHT_MM} mm)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        // Table 3 Header: Partition | Glass Cut List (no wastage column)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(AlumTealDark, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Partition",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.weight(0.95f),
                            )
                            Text(
                                text = "Glass cut list",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.weight(2.05f),
                            )
                        }

                        glass.cutsByPartition.forEachIndexed { idx, (partName, cuts) ->
                            val cutLines = if (cuts.isEmpty()) {
                                "—"
                            } else {
                                cuts.joinToString("\n") { g ->
                                    val pTag = if (g.oversized) "OVERSIZED" else "P${g.panelNumber}"
                                    val rotTag = if (g.rotated) " ↻" else ""
                                    "$pTag (${g.label}): ${formatLength(g.widthMm, unit)} × ${formatLength(g.heightMm, unit)}$rotTag"
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        else Color.Transparent
                                    )
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = partName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(0.95f).padding(end = 6.dp),
                                )
                                Text(
                                    text = cutLines,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(2.05f),
                                )
                            }
                        }

                        // Footer row showing percentage of glass wastage
                        HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Glass Wastage",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f%%", glass.wastePercent),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = if (glass.wastePercent > 35.0) AlumAmber else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(18.dp)) }
        }
    }
}
