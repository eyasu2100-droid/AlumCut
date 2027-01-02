package com.alumcut.app.calc

import com.alumcut.app.model.AlumItem
import com.alumcut.app.model.CutPiece
import com.alumcut.app.model.DoubleDoorStyle
import com.alumcut.app.model.GlassCutPiece
import com.alumcut.app.model.GlassResult
import com.alumcut.app.model.PartitionCalculationResult
import com.alumcut.app.model.PartitionWall
import com.alumcut.app.model.ProfileLeftover
import com.alumcut.app.model.ProjectCalculationResult
import com.alumcut.app.model.STOCK_BAR_LENGTH_MM
import com.alumcut.app.model.STOCK_GLASS_AREA_MM2
import com.alumcut.app.model.STOCK_GLASS_HEIGHT_MM
import com.alumcut.app.model.STOCK_GLASS_WIDTH_MM
import kotlin.math.ceil
import kotlin.math.max

/**
 * Exact LTZ aluminum partition wall calculator implementing AlumCut's 13-item ruleset:
 * - Stock bar usable length: 5970 mm (0 mm extra kerf)
 * - Door offset: 10 mm on left, right, and top; 0 mm on bottom
 * - Horizontal T & 90° Ferma bay deductions: X - 30 (end bay), X - 20 (middle bay)
 * - 90° Ferma above door: WD - 30
 * - Double doors (WD > 900 mm): symmetric (WD/2 + 10) or asymmetric (900 + (WD - 900))
 * - Cross-partition FFD bar packing reusing leftovers from earlier partitions
 * - Gasket rounded up to the nearest 1000 mm
 */
object AlumCutCalculator {

    private class OpenBar(
        val barNumber: Int,
        val originPartition: String,
        var usedMm: Int = 0,
    ) {
        val remainingMm: Int get() = STOCK_BAR_LENGTH_MM - usedMm
    }

    fun calculateProject(
        projectId: Long,
        partitions: List<PartitionWall>,
    ): ProjectCalculationResult {
        val barPools = AlumItem.profiles.associateWith { mutableListOf<OpenBar>() }
        val barCounters = AlumItem.profiles.associateWith { 0 }.toMutableMap()
        val oversizedAll = mutableListOf<CutPiece>()
        val totals = AlumItem.entries.associateWith { 0L }.toMutableMap()
        val partitionResults = mutableListOf<PartitionCalculationResult>()

        for (wall in partitions) {
            val rawCuts = generateRawCuts(wall)
            val accessories = calculateAccessories(wall)

            val placedCutsByProfile = mutableMapOf<AlumItem, List<CutPiece>>()
            val leftoversByProfile = mutableMapOf<AlumItem, List<ProfileLeftover>>()

            for (profile in AlumItem.profiles) {
                val pool = barPools.getValue(profile)
                val cuts = rawCuts[profile].orEmpty().sortedByDescending { it.lengthMm }
                val placed = mutableListOf<CutPiece>()
                val touchedBars = mutableSetOf<OpenBar>()

                for (piece in cuts) {
                    if (piece.lengthMm <= 0) continue
                    // Split oversized linear rails (e.g., top L rail or kick-plate > 5970 mm)
                    val chunks = splitOversizedIfNeeded(piece)
                    for (chunk in chunks) {
                        if (chunk.lengthMm > STOCK_BAR_LENGTH_MM) {
                            oversizedAll.add(chunk)
                            continue
                        }
                        val fitBar = pool
                            .filter { it.remainingMm >= chunk.lengthMm }
                            .minWithOrNull(
                                compareBy<OpenBar> { if (it.originPartition != wall.name) 0 else 1 }
                                    .thenBy { it.remainingMm - chunk.lengthMm }
                            )
                        if (fitBar != null) {
                            val reusedFrom = if (fitBar.originPartition != wall.name) fitBar.originPartition else null
                            fitBar.usedMm += chunk.lengthMm
                            touchedBars.add(fitBar)
                            placed.add(chunk.copy(barNumber = fitBar.barNumber, reusedFromPartition = reusedFrom))
                        } else {
                            val nextNo = (barCounters[profile] ?: 0) + 1
                            barCounters[profile] = nextNo
                            val newBar = OpenBar(barNumber = nextNo, originPartition = wall.name, usedMm = chunk.lengthMm)
                            pool.add(newBar)
                            touchedBars.add(newBar)
                            placed.add(chunk.copy(barNumber = newBar.barNumber))
                        }
                    }
                }

                placedCutsByProfile[profile] = placed
                leftoversByProfile[profile] = touchedBars
                    .filter { it.remainingMm > 0 }
                    .sortedBy { it.barNumber }
                    .map { ProfileLeftover(it.barNumber, it.remainingMm, wall.name) }
            }

            accessories.forEach { (item, qty) ->
                totals[item] = (totals[item] ?: 0L) + qty
            }

            partitionResults.add(
                PartitionCalculationResult(
                    partitionId = wall.id,
                    partitionName = wall.name,
                    widthMm = wall.totalWidthMm,
                    heightMm = wall.computedHeightMm,
                    doorHeightMm = wall.computedDoorHeightMm(),
                    doorCount = wall.doorGroups().size,
                    bayWidthsMm = wall.computedBayWidthsMm(),
                    cutsByProfile = placedCutsByProfile,
                    leftoversByProfile = leftoversByProfile,
                    accessories = accessories,
                )
            )
        }

        val totalBarsByProfile = AlumItem.profiles.associateWith { profile ->
            val count = barCounters[profile] ?: 0
            totals[profile] = count.toLong()
            count
        }

        val finalLeftovers = AlumItem.profiles.associateWith { profile ->
            barPools.getValue(profile)
                .filter { it.remainingMm > 0 }
                .map { ProfileLeftover(it.barNumber, it.remainingMm, it.originPartition) }
        }

        val glassResult = calculateGlazing(partitions)
        totals[AlumItem.GLAZING] = glassResult.totalPanels.toLong()

        return ProjectCalculationResult(
            projectId = projectId,
            quantities = totals,
            partitionResults = partitionResults,
            totalBarsByProfile = totalBarsByProfile,
            finalLeftoversByProfile = finalLeftovers,
            oversizedCuts = oversizedAll,
            glassResult = glassResult,
        )
    }

    private fun splitOversizedIfNeeded(piece: CutPiece): List<CutPiece> {
        if (piece.lengthMm <= STOCK_BAR_LENGTH_MM) return listOf(piece)
        val canSplice = piece.profile == AlumItem.L_PROFILE || piece.profile == AlumItem.KICK_PLATE
        if (!canSplice) return listOf(piece)
        var rem = piece.lengthMm
        var idx = 1
        val out = mutableListOf<CutPiece>()
        while (rem > 0) {
            val part = minOf(rem, STOCK_BAR_LENGTH_MM)
            out.add(piece.copy(lengthMm = part, label = "${piece.label} (Splice $idx)"))
            rem -= part
            idx++
        }
        return out
    }

    fun generateRawCuts(wall: PartitionWall): Map<AlumItem, List<CutPiece>> {
        val cuts = AlumItem.profiles.associateWith { mutableListOf<CutPiece>() }
        fun add(item: AlumItem, lengthMm: Int, label: String) {
            if (lengthMm > 0) {
                cuts.getValue(item).add(CutPiece(item, lengthMm, label, wall.name))
            }
        }

        val cols = wall.columns.coerceIn(1, 15)
        val rows = wall.rows.coerceIn(1, 6)
        val bayWidths = wall.computedBayWidthsMm()
        val rowHeights = wall.rowHeightsMm.take(rows)
        val w = bayWidths.sum()
        val h = rowHeights.sum()
        val doorGroups = wall.doorGroups()
        val doorCols = doorGroups.flatten().toSet()
        val doorRows = wall.doorRows()
        val doorRowsSet = doorRows.toSet()
        val wd = wall.doorWidthMm.coerceAtLeast(0)
        val hd = wall.computedDoorHeightMm()

        // ------------------------------------------------------------------
        // 1. L-PROFILE (Outer perimeter except bottom — no extra bend length)
        // ------------------------------------------------------------------
        val trims = wall.trimCutouts.filter { it.lengthMm > 0 && it.heightMm > 0 }
        val topTrimL = trims.filter {
            it.corner == com.alumcut.app.model.TrimCorner.TOP_LEFT ||
                it.corner == com.alumcut.app.model.TrimCorner.TOP_RIGHT
        }.sumOf { it.lengthMm }
        val leftTrimH = trims.filter {
            it.corner == com.alumcut.app.model.TrimCorner.TOP_LEFT ||
                it.corner == com.alumcut.app.model.TrimCorner.BOTTOM_LEFT
        }.sumOf { it.heightMm }
        val rightTrimH = trims.filter {
            it.corner == com.alumcut.app.model.TrimCorner.TOP_RIGHT ||
                it.corner == com.alumcut.app.model.TrimCorner.BOTTOM_RIGHT
        }.sumOf { it.heightMm }
        val bottomTrimL = trims.filter {
            it.corner == com.alumcut.app.model.TrimCorner.BOTTOM_LEFT ||
                it.corner == com.alumcut.app.model.TrimCorner.BOTTOM_RIGHT
        }.sumOf { it.lengthMm }

        if (wall.disabledSegments.isEmpty()) {
            add(AlumItem.L_PROFILE, max(0, w - topTrimL), "Top rail")
            add(AlumItem.L_PROFILE, max(0, h - 100 - leftTrimH), "Left wall jamb")
            add(AlumItem.L_PROFILE, max(0, h - 100 - rightTrimH), "Right wall jamb")
        } else {
            // Shaped partition: only active perimeter segments (no bend allowance added)
            for (r in 0..rows) {
                var c = 0
                while (c < cols) {
                    val isActive = wall.isHorizontalActive(r, c)
                    val isOuterTop = isActive && r > 0 && (r == rows || !isCellHasAbove(wall, r, c))
                    if (isOuterTop) {
                        var span = 0
                        val startC = c
                        while (c < cols && wall.isHorizontalActive(r, c) && (r == rows || !isCellHasAbove(wall, r, c))) {
                            span += bayWidths[c]
                            c++
                        }
                        add(AlumItem.L_PROFILE, span, "Outer top rail R$r C${startC + 1}-${c}")
                    } else {
                        c++
                    }
                }
            }
            for (c in 0..cols) {
                var r = 0
                while (r < rows) {
                    val isActive = wall.isVerticalActive(r, c)
                    val isOuterSide = isActive && (c == 0 || c == cols || !isBothSidesEnclosed(wall, r, c))
                    if (isOuterSide) {
                        val startR = r
                        var span = 0
                        while (r < rows && wall.isVerticalActive(r, c) && (c == 0 || c == cols || !isBothSidesEnclosed(wall, r, c))) {
                            span += rowHeights[r]
                            r++
                        }
                        val bottomDeduct = if (startR == 0) 100 else 0
                        add(AlumItem.L_PROFILE, max(0, span - bottomDeduct), "Outer jamb C$c R${startR + 1}-$r")
                    } else {
                        r++
                    }
                }
            }
        }

        // Add straight L-Profile border lengths around each drawn TrimCutout (no bend allowance)
        trims.forEachIndexed { idx, trim ->
            val tNo = idx + 1
            if (trim.corner == com.alumcut.app.model.TrimCorner.INTERIOR) {
                repeat(2) { add(AlumItem.L_PROFILE, trim.lengthMm, "Trim $tNo L (interior)") }
                repeat(2) { add(AlumItem.L_PROFILE, trim.heightMm, "Trim $tNo H (interior)") }
            } else {
                add(AlumItem.L_PROFILE, trim.lengthMm, "Trim $tNo L (${trim.corner.label})")
                add(AlumItem.L_PROFILE, trim.heightMm, "Trim $tNo H (${trim.corner.label})")
            }
        }

        // ------------------------------------------------------------------
        // 2. T-PROFILE (Internal dividers)
        //    Vertical T: continuous (H - 20 - 100)
        //    Horizontal T: X - 30 (end bay), X - 20 (middle bay)
        // ------------------------------------------------------------------
        for (c in 1 until cols) {
            var r = 0
            while (r < rows) {
                if (wall.isVerticalActive(r, c) && isInternalVertical(wall, r, c)) {
                    val startR = r
                    var span = 0
                    while (r < rows && wall.isVerticalActive(r, c) && isInternalVertical(wall, r, c)) {
                        span += rowHeights[r]
                        r++
                    }
                    val topDeduct = if (r == rows) 20 else 0
                    val bottomDeduct = if (startR == 0) 100 else 0
                    add(AlumItem.T_PROFILE, max(0, span - topDeduct - bottomDeduct), "Vertical T divider $c")
                } else {
                    r++
                }
            }
        }

        for (r in 1 until rows) {
            for (c in 0 until cols) {
                if (!wall.isHorizontalActive(r, c)) continue
                // Skip horizontal divider strictly inside a multi-row door
                val belowDoor = wall.hasDoorCell(r - 1, c)
                val aboveDoor = wall.hasDoorCell(r, c)
                if (belowDoor && aboveDoor) continue
                // Only count internal horizontal dividers (outer top is L-profile)
                val isEndBay = (c == 0 || c == cols - 1)
                val deduct = if (isEndBay) 30 else 20
                val len = max(0, bayWidths[c] - deduct)
                add(AlumItem.T_PROFILE, len, "Horizontal T R$r B${c + 1}")
            }
        }

        // ------------------------------------------------------------------
        // 3. Z-PROFILE (Door top, left & right jambs)
        // ------------------------------------------------------------------
        doorGroups.forEachIndexed { gIdx, _ ->
            val spec = wall.doorSpecFor(gIdx)
            val dWd = spec.widthMm
            if (!spec.isDoubleDoor) {
                add(AlumItem.Z_PROFILE, dWd + 20, "Door ${gIdx + 1} top Z")
                repeat(2) { i -> add(AlumItem.Z_PROFILE, max(0, hd - 100), "Door ${gIdx + 1} vertical Z ${i + 1}") }
            } else {
                when (spec.doubleDoorStyle) {
                    DoubleDoorStyle.SYMMETRIC -> {
                        val half = dWd / 2 + 10
                        repeat(2) { i -> add(AlumItem.Z_PROFILE, half, "Door ${gIdx + 1} top Z ${i + 1} (sym)") }
                    }
                    DoubleDoorStyle.ASYMMETRIC -> {
                        add(AlumItem.Z_PROFILE, spec.resolvedLeaf1Mm + 10, "Door ${gIdx + 1} D1 top Z")
                        add(AlumItem.Z_PROFILE, spec.resolvedLeaf2Mm + 10, "Door ${gIdx + 1} D2 top Z")
                    }
                }
                repeat(4) { i -> add(AlumItem.Z_PROFILE, max(0, hd - 100), "Door ${gIdx + 1} vertical Z ${i + 1}") }
            }
        }

        // ------------------------------------------------------------------
        // 4. KICK-PLATE (Bottom rail including door)
        // ------------------------------------------------------------------
        if (doorGroups.isNotEmpty()) {
            var totalDoorW = 0
            doorGroups.forEachIndexed { gIdx, _ ->
                val dWd = wall.doorSpecFor(gIdx).widthMm
                if (dWd > 0) {
                    add(AlumItem.KICK_PLATE, dWd, "Door ${gIdx + 1} kick-plate")
                    totalDoorW += dWd
                }
            }
            val remainingWall = max(0, w - totalDoorW - (20 * doorGroups.size) - bottomTrimL)
            add(AlumItem.KICK_PLATE, remainingWall, "Wall bottom kick-plate")
        } else {
            add(AlumItem.KICK_PLATE, max(0, w - bottomTrimL), "Wall bottom kick-plate")
        }

        // ------------------------------------------------------------------
        // 5. MID-RAIL (Horizontal divider inside door)
        // ------------------------------------------------------------------
        doorGroups.forEachIndexed { gIdx, _ ->
            val dWd = wall.doorSpecFor(gIdx).widthMm
            add(AlumItem.MID_RAIL, max(0, dWd - 40), "Door ${gIdx + 1} mid-rail")
        }

        // ------------------------------------------------------------------
        // 6. 90° FERMA (Covers all horizontal profiles between nodes)
        //    - Interior bay: (X - 20) × 2 per cell
        //    - End bay:      (X - 30) × 2 per cell
        //    - Door cells:   (WD_i - 40) × 4 pcs (2 cells in door)
        //    - Above door:   (WD_i - 30) × 2 per cell
        // ------------------------------------------------------------------
        for (c in 0 until cols) {
            val isEndBay = (c == 0 || c == cols - 1)
            val doorGroupIdx = wall.doorGroupIndexForCol(c)
            if (doorGroupIdx != null) {
                val dWd = wall.doorSpecFor(doorGroupIdx).widthMm
                repeat(4) {
                    add(AlumItem.FERMA_90, max(0, dWd - 40), "90° ferma door ${doorGroupIdx + 1} B${c + 1}")
                }
                val aboveCells = (0 until rows).count { r ->
                    !wall.hasDoorCell(r, c) && (doorRowsSet.isEmpty() || r > (doorRowsSet.maxOrNull() ?: -1)) && wall.isCellEnclosed(r, c)
                }
                repeat(aboveCells * 2) {
                    add(AlumItem.FERMA_90, max(0, dWd - 30), "90° ferma above door ${doorGroupIdx + 1} B${c + 1}")
                }
            } else {
                val cellCount = (0 until rows).count { r -> wall.isCellEnclosed(r, c) }
                val deduct = if (isEndBay) 30 else 20
                val len = max(0, bayWidths[c] - deduct)
                repeat(cellCount * 2) {
                    add(AlumItem.FERMA_90, len, "90° ferma B${c + 1}")
                }
            }
        }

        // ------------------------------------------------------------------
        // 7. OVAL FERMA (Covers all vertical profiles between nodes)
        // ------------------------------------------------------------------
        for (r in 0 until rows) {
            val nonDoorCells = (0 until cols).count { c ->
                !wall.hasDoorCell(r, c) && wall.isCellEnclosed(r, c)
            }
            if (nonDoorCells > 0) {
                val deduct = when {
                    r == 0 -> 150
                    r == rows - 1 -> 30
                    else -> 20
                }
                val len = max(0, rowHeights[r] - deduct)
                repeat(nonDoorCells * 2) {
                    add(AlumItem.FERMA_OVAL, len, "Oval ferma R${r + 1}")
                }
            }
        }

        doorGroups.forEachIndexed { gIdx, _ ->
            val spec = wall.doorSpecFor(gIdx)
            val leaves = if (spec.isDoubleDoor) 4 else 2
            repeat(leaves) {
                add(AlumItem.FERMA_OVAL, max(0, 900 - 150), "Oval ferma door ${gIdx + 1} below lock")
            }
            repeat(leaves) {
                add(AlumItem.FERMA_OVAL, max(0, hd - 900 - 150), "Oval ferma door ${gIdx + 1} above lock")
            }
        }

        return cuts
    }

    fun calculateAccessories(wall: PartitionWall): Map<AlumItem, Long> {
        val cols = wall.columns.coerceIn(1, 15)
        val rows = wall.rows.coerceIn(1, 6)
        val h = wall.computedHeightMm
        val w = wall.totalWidthMm
        val doorGroups = wall.doorGroups()
        val numDoors = doorGroups.size
        val totalDoorWidth = doorGroups.indices.sumOf { wall.doorSpecFor(it).widthMm }

        var topCorners = 0
        var tConnectors = 0
        var tCrosses = 0

        for (r in 0..rows) {
            for (c in 0..cols) {
                val up = r < rows && wall.isVerticalActive(r, c)
                val down = r > 0 && wall.isVerticalActive(r - 1, c)
                val right = c < cols && wall.isHorizontalActive(r, c)
                val left = c > 0 && wall.isHorizontalActive(r, c - 1)
                val deg = listOf(up, down, left, right).count { it }
                if (deg < 2) continue

                val isInsideDoor = r > 0 && r < rows && c > 0 && c < cols &&
                    wall.hasDoorCell(r - 1, c - 1) && wall.hasDoorCell(r, c - 1) &&
                    wall.hasDoorCell(r - 1, c) && wall.hasDoorCell(r, c)
                if (isInsideDoor) continue

                val isBottom = (r == 0)
                val isCorner = deg == 2 && ((up || down) && (left || right))

                when {
                    isCorner && down && !up -> topCorners++
                    deg == 4 -> {
                        tCrosses++
                        tConnectors++
                    }
                    deg == 3 && isBottom -> {
                        tCrosses++
                    }
                    deg == 3 && !isBottom -> {
                        tConnectors++
                    }
                }
            }
        }

        val angleConnectors = topCorners + (2 * numDoors)
        val doorLocks = numDoors
        val doorHinges = numDoors * 3

        val rawGasket = (h.toDouble() * cols * 2 + w.toDouble() * rows * 2 + totalDoorWidth.toDouble() * 2) * 1.03
        val gasketRounded = (ceil(rawGasket / 1000.0) * 1000.0).toLong()

        return mapOf(
            AlumItem.ANGLE_CONNECTOR to angleConnectors.toLong(),
            AlumItem.T_CONNECTOR to tConnectors.toLong(),
            AlumItem.T_CROSS to tCrosses.toLong(),
            AlumItem.DOOR_LOCK to doorLocks.toLong(),
            AlumItem.DOOR_HINGE to doorHinges.toLong(),
            AlumItem.GASKET to gasketRounded,
        )
    }

    private fun isCellHasAbove(wall: PartitionWall, hLine: Int, col: Int): Boolean {
        if (hLine >= wall.rows) return false
        return wall.isVerticalActive(hLine, col) || wall.isVerticalActive(hLine, col + 1) || wall.isHorizontalActive(hLine + 1, col)
    }

    private fun isBothSidesEnclosed(wall: PartitionWall, row: Int, vLine: Int): Boolean {
        val left = vLine > 0 && wall.isCellEnclosed(row, vLine - 1)
        val right = vLine < wall.columns && wall.isCellEnclosed(row, vLine)
        return left && right
    }

    private fun isInternalVertical(wall: PartitionWall, row: Int, vLine: Int): Boolean {
        return vLine in 1 until wall.columns && isBothSidesEnclosed(wall, row, vLine)
    }

    // ------------------------------------------------------------------
    // 14. GLAZING (Stock panel 1830 × 3300 mm, 2D FFD guillotine packing)
    //     Width deduction:  x - 40 mm (end grid or next to door), x - 30 mm (middle grid)
    //     Height deduction: y - 120 mm (bottom row), y - 30 mm (middle row), y - 40 mm (top row)
    // ------------------------------------------------------------------
    private data class FreeRect(val x: Int, val y: Int, val w: Int, val h: Int)

    private class GlassPanel(val panelNumber: Int) {
        val freeRects = mutableListOf(FreeRect(0, 0, STOCK_GLASS_WIDTH_MM, STOCK_GLASS_HEIGHT_MM))

        /** Tries to place a w×h piece (or rotated h×w) in this panel using First-Fit guillotine split. */
        fun tryPlace(pw: Int, ph: Int): Boolean? {
            // Returns Boolean = rotated (true/false), or null if it doesn't fit.
            for (i in freeRects.indices) {
                val r = freeRects[i]
                val fitsNormal = pw <= r.w && ph <= r.h
                val fitsRotated = ph <= r.w && pw <= r.h
                if (!fitsNormal && !fitsRotated) continue

                val rotated = !fitsNormal
                val placedW = if (rotated) ph else pw
                val placedH = if (rotated) pw else ph

                freeRects.removeAt(i)
                val rw = r.w - placedW
                val rh = r.h - placedH
                if (rw > 0 && rh > 0) {
                    // Max-area guillotine split to preserve the largest contiguous leftover sheet
                    if (rw.toLong() * r.h >= r.w.toLong() * rh) {
                        freeRects.add(FreeRect(r.x + placedW, r.y, rw, r.h))
                        freeRects.add(FreeRect(r.x, r.y + placedH, placedW, rh))
                    } else {
                        freeRects.add(FreeRect(r.x, r.y + placedH, r.w, rh))
                        freeRects.add(FreeRect(r.x + placedW, r.y, rw, placedH))
                    }
                } else if (rw > 0) {
                    freeRects.add(FreeRect(r.x + placedW, r.y, rw, r.h))
                } else if (rh > 0) {
                    freeRects.add(FreeRect(r.x, r.y + placedH, r.w, rh))
                }
                return rotated
            }
            return null
        }
    }

    fun generateGlassCuts(wall: PartitionWall): List<GlassCutPiece> {
        val cols = wall.columns.coerceIn(1, 15)
        val rows = wall.rows.coerceIn(1, 6)
        val bayWidths = wall.computedBayWidthsMm()
        val rowHeights = wall.rowHeightsMm.take(rows)
        val out = mutableListOf<GlassCutPiece>()

        for (r in 0 until rows) {
            val hDeduct = when {
                r == 0 -> 120
                r == rows - 1 -> 40
                else -> 30
            }
            val glassH = rowHeights[r] - hDeduct
            for (c in 0 until cols) {
                if (wall.hasDoorCell(r, c)) continue
                if (!wall.isCellEnclosed(r, c)) continue
                val isEndOrNextToDoor = (c == 0) ||
                    (c == cols - 1) ||
                    (c > 0 && wall.hasDoorCell(r, c - 1)) ||
                    (c < cols - 1 && wall.hasDoorCell(r, c + 1))
                val wDeduct = if (isEndOrNextToDoor) 40 else 30
                val glassW = bayWidths[c] - wDeduct
                if (glassW > 0 && glassH > 0) {
                    out.add(
                        GlassCutPiece(
                            widthMm = glassW,
                            heightMm = glassH,
                            label = "R${r + 1} B${c + 1}",
                            partitionName = wall.name,
                        )
                    )
                }
            }
        }
        return out
    }

    fun calculateGlazing(partitions: List<PartitionWall>): GlassResult {
        val rawByPartition = partitions.map { it.name to generateGlassCuts(it) }
        val allIndexed = mutableListOf<Pair<Int, GlassCutPiece>>()
        rawByPartition.forEachIndexed { pIdx, (_, list) ->
            list.forEach { piece -> allIndexed.add(pIdx to piece) }
        }

        if (allIndexed.isEmpty()) {
            return GlassResult(
                totalPanels = 0,
                cutsByPartition = rawByPartition,
            )
        }

        // Sort descending from longest side to shortest, then by area (FFD)
        val sorted = allIndexed.sortedWith(
            compareByDescending<Pair<Int, GlassCutPiece>> { max(it.second.widthMm, it.second.heightMm) }
                .thenByDescending { it.second.widthMm.toLong() * it.second.heightMm.toLong() }
        )

        val panels = mutableListOf<GlassPanel>()
        val placedMap = Array(partitions.size) { mutableListOf<GlassCutPiece>() }
        val oversized = mutableListOf<GlassCutPiece>()
        var totalCutAreaMm2 = 0L

        for ((pIdx, piece) in sorted) {
            val fitsStock = (piece.widthMm <= STOCK_GLASS_WIDTH_MM && piece.heightMm <= STOCK_GLASS_HEIGHT_MM) ||
                (piece.heightMm <= STOCK_GLASS_WIDTH_MM && piece.widthMm <= STOCK_GLASS_HEIGHT_MM)
            if (!fitsStock) {
                val flagged = piece.copy(oversized = true)
                oversized.add(flagged)
                placedMap[pIdx].add(flagged)
                continue
            }

            var assignedPanel = 0
            var assignedRotated = false
            for (panel in panels) {
                val rot = panel.tryPlace(piece.widthMm, piece.heightMm)
                if (rot != null) {
                    assignedPanel = panel.panelNumber
                    assignedRotated = rot
                    break
                }
            }
            if (assignedPanel == 0) {
                val newPanel = GlassPanel(panels.size + 1)
                val rot = newPanel.tryPlace(piece.widthMm, piece.heightMm) ?: false
                panels.add(newPanel)
                assignedPanel = newPanel.panelNumber
                assignedRotated = rot
            }

            val placed = piece.copy(panelNumber = assignedPanel, rotated = assignedRotated)
            placedMap[pIdx].add(placed)
            totalCutAreaMm2 += piece.widthMm.toLong() * piece.heightMm.toLong()
        }

        val totalPanels = panels.size
        val totalStockAreaMm2 = totalPanels.toLong() * STOCK_GLASS_AREA_MM2
        val wastePercent = if (totalStockAreaMm2 > 0L) {
            ((totalStockAreaMm2 - totalCutAreaMm2) * 100.0) / totalStockAreaMm2.toDouble()
        } else {
            0.0
        }

        val cutsByPartition = partitions.mapIndexed { pIdx, wall ->
            val ordered = placedMap[pIdx].sortedWith(compareBy({ it.panelNumber }, { it.label }))
            wall.name to ordered
        }

        return GlassResult(
            totalPanels = totalPanels,
            cutsByPartition = cutsByPartition,
            oversizedCuts = oversized,
            totalCutAreaMm2 = totalCutAreaMm2,
            totalStockAreaMm2 = totalStockAreaMm2,
            wastePercent = wastePercent,
        )
    }
}
