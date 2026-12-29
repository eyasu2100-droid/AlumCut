package com.alumcut.app.calc

import com.alumcut.app.model.AlumItem
import com.alumcut.app.model.CutPiece
import com.alumcut.app.model.DoubleDoorStyle
import com.alumcut.app.model.PartitionCalculationResult
import com.alumcut.app.model.PartitionWall
import com.alumcut.app.model.ProfileLeftover
import com.alumcut.app.model.ProjectCalculationResult
import com.alumcut.app.model.STOCK_BAR_LENGTH_MM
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
                        val fitBar = pool.firstOrNull { it.usedMm + chunk.lengthMm <= STOCK_BAR_LENGTH_MM }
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

        return ProjectCalculationResult(
            projectId = projectId,
            quantities = totals,
            partitionResults = partitionResults,
            totalBarsByProfile = totalBarsByProfile,
            finalLeftoversByProfile = finalLeftovers,
            oversizedCuts = oversizedAll,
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
        if (wall.disabledSegments.isEmpty()) {
            add(AlumItem.L_PROFILE, w, "Top rail")
            add(AlumItem.L_PROFILE, max(0, h - 100), "Left wall jamb")
            add(AlumItem.L_PROFILE, max(0, h - 100), "Right wall jamb")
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
        for (group in doorGroups) {
            val isDouble = wd > 900
            if (!isDouble) {
                add(AlumItem.Z_PROFILE, wd + 20, "Door top Z")
                repeat(2) { i -> add(AlumItem.Z_PROFILE, max(0, hd - 100), "Door vertical Z ${i + 1}") }
            } else {
                when (wall.doubleDoorStyle) {
                    DoubleDoorStyle.SYMMETRIC -> {
                        val half = wd / 2 + 10
                        repeat(2) { i -> add(AlumItem.Z_PROFILE, half, "Double door top Z ${i + 1} (sym)") }
                    }
                    DoubleDoorStyle.ASYMMETRIC -> {
                        add(AlumItem.Z_PROFILE, 900 + 10, "Double door main leaf Z (900)")
                        add(AlumItem.Z_PROFILE, max(0, (wd - 900) + 10), "Double door side leaf Z")
                    }
                }
                repeat(4) { i -> add(AlumItem.Z_PROFILE, max(0, hd - 100), "Double door vertical Z ${i + 1}") }
            }
        }

        // ------------------------------------------------------------------
        // 4. KICK-PLATE (Bottom rail including door)
        // ------------------------------------------------------------------
        if (doorGroups.isNotEmpty() && wd > 0) {
            doorGroups.forEachIndexed { idx, _ ->
                add(AlumItem.KICK_PLATE, wd, "Door ${idx + 1} kick-plate")
            }
            val remainingWall = max(0, w - (wd * doorGroups.size) - (20 * doorGroups.size))
            add(AlumItem.KICK_PLATE, remainingWall, "Wall bottom kick-plate")
        } else {
            add(AlumItem.KICK_PLATE, w, "Wall bottom kick-plate")
        }

        // ------------------------------------------------------------------
        // 5. MID-RAIL (Horizontal divider inside door)
        // ------------------------------------------------------------------
        doorGroups.forEachIndexed { idx, _ ->
            add(AlumItem.MID_RAIL, max(0, wd - 40), "Door ${idx + 1} mid-rail")
        }

        // ------------------------------------------------------------------
        // 6. 90° FERMA (Covers all horizontal profiles between nodes)
        //    - Interior bay: (X - 20) × 2 per cell
        //    - End bay:      (X - 30) × 2 per cell
        //    - Door cells:   (WD - 40) × 4 pcs (2 cells in door)
        //    - Above door:   (WD - 30) × 2 per cell (per user correction!)
        // ------------------------------------------------------------------
        for (c in 0 until cols) {
            val isEndBay = (c == 0 || c == cols - 1)
            val isDoorBay = c in doorCols
            if (isDoorBay) {
                // 2 cells inside the door -> 4 pieces of (WD - 40)
                repeat(4) {
                    add(AlumItem.FERMA_90, max(0, wd - 40), "90° ferma door B${c + 1}")
                }
                // Cells strictly above the door
                val aboveCells = (0 until rows).count { r ->
                    !wall.hasDoorCell(r, c) && (doorRowsSet.isEmpty() || r > (doorRowsSet.maxOrNull() ?: -1)) && wall.isCellEnclosed(r, c)
                }
                repeat(aboveCells * 2) {
                    add(AlumItem.FERMA_90, max(0, wd - 30), "90° ferma above door B${c + 1}")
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
        //    - Top row:    (Y - 30) × (2 × non-door cells in row)
        //    - Middle row: (Y - 20) × (2 × non-door cells in row)
        //    - Bottom row: (Y - 150) × (2 × non-door cells in row)
        //    - Door below lock (900): (900 - 150) × (2 single / 4 double)
        //    - Door above lock:       (HD - 900 - 150) × (2 single / 4 double)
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

        for (group in doorGroups) {
            val leaves = if (wd > 900) 4 else 2
            repeat(leaves) {
                add(AlumItem.FERMA_OVAL, max(0, 900 - 150), "Oval ferma door below lock")
            }
            repeat(leaves) {
                add(AlumItem.FERMA_OVAL, max(0, hd - 900 - 150), "Oval ferma door above lock")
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
        val wd = if (numDoors > 0) wall.doorWidthMm.coerceAtLeast(0) else 0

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

                // Skip nodes strictly inside a multi-row door
                val isInsideDoor = r > 0 && r < rows && c > 0 && c < cols &&
                    wall.hasDoorCell(r - 1, c - 1) && wall.hasDoorCell(r, c - 1) &&
                    wall.hasDoorCell(r - 1, c) && wall.hasDoorCell(r, c)
                if (isInsideDoor) continue

                val isBottom = (r == 0)
                val isCorner = deg == 2 && ((up || down) && (left || right))

                when {
                    isCorner && down && !up -> topCorners++
                    deg == 4 -> {
                        // Interior cross node: gets BOTH a T cross AND a T connector (per spec lines 91-98)
                        tCrosses++
                        tConnectors++
                    }
                    deg == 3 && isBottom -> {
                        // Bottom T node (except corners): T cross
                        tCrosses++
                    }
                    deg == 3 && !isBottom -> {
                        // Top/side T node: T connector
                        tConnectors++
                    }
                }
            }
        }

        val angleConnectors = topCorners + (2 * numDoors)
        val doorLocks = numDoors
        val doorHinges = numDoors * 3

        val rawGasket = (h.toDouble() * cols * 2 + w.toDouble() * rows * 2 + wd.toDouble() * numDoors * 2) * 1.03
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
}
