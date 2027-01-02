package com.alumcut.app.model

import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

const val STOCK_BAR_LENGTH_MM = 5970
const val STOCK_GLASS_WIDTH_MM = 1830
const val STOCK_GLASS_HEIGHT_MM = 3300
const val STOCK_GLASS_AREA_MM2 = STOCK_GLASS_WIDTH_MM.toLong() * STOCK_GLASS_HEIGHT_MM.toLong()

@Serializable
enum class UnitSystem(val label: String, val shortLabel: String) {
    METRIC("Metric (mm)", "mm"),
    FPS("FPS (ft / in)", "ft/in"),
}

@Serializable
enum class DoubleDoorStyle(val label: String, val shortLabel: String) {
    SYMMETRIC("Symmetric (WD/2 + 10)", "Sym"),
    ASYMMETRIC("Asymmetric (D1 + D2)", "Asym"),
}

@Serializable
data class DoorSpec(
    val widthMm: Int = 900,
    val doubleDoorStyle: DoubleDoorStyle = DoubleDoorStyle.SYMMETRIC,
    val leaf1Mm: Int = 900,
    val leaf2Mm: Int = 0,
) {
    val isDoubleDoor: Boolean get() = widthMm > 900
    val resolvedLeaf1Mm: Int
        get() = when {
            !isDoubleDoor -> widthMm
            doubleDoorStyle == DoubleDoorStyle.SYMMETRIC -> widthMm / 2
            else -> leaf1Mm.coerceIn(1, widthMm)
        }
    val resolvedLeaf2Mm: Int
        get() = when {
            !isDoubleDoor -> 0
            doubleDoorStyle == DoubleDoorStyle.SYMMETRIC -> widthMm - (widthMm / 2)
            else -> if (leaf2Mm > 0) leaf2Mm else (widthMm - resolvedLeaf1Mm).coerceAtLeast(0)
        }
}

@Serializable
enum class AlumItem(
    val number: Int,
    val displayName: String,
    val unitLabel: String,
    val isProfile: Boolean,
    val exampleUnitPrice: Double,
) {
    L_PROFILE(1, "L-Profile", "bars", true, 6700.0),
    T_PROFILE(2, "T-Profile", "bars", true, 7100.0),
    Z_PROFILE(3, "Z-Profile", "bars", true, 9000.0),
    KICK_PLATE(4, "Kick-plate", "bars", true, 18500.0),
    MID_RAIL(5, "Mid-rail", "bars", true, 17000.0),
    FERMA_90(6, "90° Ferma", "bars", true, 2500.0),
    FERMA_OVAL(7, "Oval Ferma", "bars", true, 2500.0),
    ANGLE_CONNECTOR(8, "Angle connector", "pcs", false, 90.0),
    T_CONNECTOR(9, "T connector", "pcs", false, 90.0),
    T_CROSS(10, "T cross", "pcs", false, 90.0),
    DOOR_LOCK(11, "Door lock", "pcs", false, 3500.0),
    DOOR_HINGE(12, "Door hinge", "pcs", false, 800.0),
    GASKET(13, "Gasket", "mm", false, 0.035),
    GLAZING(14, "Glazing", "panels", false, 12500.0);

    companion object {
        val profiles: List<AlumItem> get() = entries.filter { it.isProfile }
        val accessories: List<AlumItem> get() = entries.filter { !it.isProfile }
    }
}

@Serializable
enum class TrimCorner(val label: String) {
    TOP_LEFT("Top-Left"),
    TOP_RIGHT("Top-Right"),
    BOTTOM_LEFT("Bottom-Left"),
    BOTTOM_RIGHT("Bottom-Right"),
    INTERIOR("Inside"),
}

@Serializable
data class TrimCutout(
    val id: String,
    /** Horizontal length (width) of trimmed area in mm. */
    val lengthMm: Int,
    /** Vertical height of trimmed area in mm. */
    val heightMm: Int,
    /** Normalized left X (0f..1f) of the trimmed box within the wall bounds (used for INTERIOR placement). */
    val normLeft: Float = 0f,
    /** Normalized top Y (0f..1f) of the trimmed box within the wall bounds (used for INTERIOR placement). */
    val normTop: Float = 0f,
    val corner: TrimCorner = TrimCorner.TOP_RIGHT,
)

@Serializable
data class PartitionWall(
    val id: Long = 0,
    val projectId: Long = 0,
    val name: String = "Partition 1",
    val columns: Int = 3,
    val rows: Int = 2,
    val totalWidthMm: Int = 3110,
    /** Bottom-to-top row heights in mm. Size matches [rows]. */
    val rowHeightsMm: List<Int> = listOf(2110, 690),
    /** Primary door width (kept for backward compatibility with Door 1). */
    val doorWidthMm: Int = 900,
    val doubleDoorStyle: DoubleDoorStyle = DoubleDoorStyle.SYMMETRIC,
    /** Per-door-group specs keyed by 0-based door group index. */
    val doorSpecs: Map<Int, DoorSpec> = emptyMap(),
    /** Keys formatted as "r:c" where r=0 is bottom row. */
    val doorCells: Set<String> = emptySet(),
    /** De-highlighted grid line segments formatted as "H:r:c" or "V:r:c". */
    val disabledSegments: Set<String> = emptySet(),
    /** Drawn trim cutouts (corner notches or interior cutouts) with exact L × H dimensions. */
    val trimCutouts: List<TrimCutout> = emptyList(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
) {
    val computedHeightMm: Int
        get() = rowHeightsMm.take(rows).sum().coerceAtLeast(0)

    fun hasDoorCell(row: Int, col: Int): Boolean = "$row:$col" in doorCells

    fun isHorizontalActive(hLine: Int, col: Int): Boolean = "H:$hLine:$col" !in disabledSegments

    fun isVerticalActive(row: Int, vLine: Int): Boolean = "V:$row:$vLine" !in disabledSegments

    fun isCellEnclosed(row: Int, col: Int): Boolean {
        val top = isHorizontalActive(row + 1, col)
        val bottom = isHorizontalActive(row, col)
        val left = isVerticalActive(row, col)
        val right = isVerticalActive(row, col + 1)
        return top || bottom || left || right
    }

    fun doorColumns(): List<Int> =
        doorCells.mapNotNull { it.substringAfter(':').toIntOrNull() }
            .filter { it in 0 until columns }
            .distinct()
            .sorted()

    fun doorRows(): List<Int> =
        doorCells.mapNotNull { it.substringBefore(':').toIntOrNull() }
            .filter { it in 0 until rows }
            .distinct()
            .sorted()

    /** Groups adjacent door columns into logical door openings. */
    fun doorGroups(): List<List<Int>> {
        val cols = doorColumns()
        if (cols.isEmpty()) return emptyList()
        val groups = mutableListOf<MutableList<Int>>()
        for (c in cols) {
            if (groups.isEmpty() || c != groups.last().last() + 1) {
                groups.add(mutableListOf(c))
            } else {
                groups.last().add(c)
            }
        }
        return groups
    }

    fun doorGroupIndexForCol(col: Int): Int? {
        val groups = doorGroups()
        val idx = groups.indexOfFirst { col in it }
        return if (idx >= 0) idx else null
    }

    fun doorSpecFor(groupIndex: Int): DoorSpec {
        doorSpecs[groupIndex]?.let { return it }
        val baseW = doorWidthMm.coerceAtLeast(0)
        val defaultL1 = if (baseW > 900) 900 else baseW
        val defaultL2 = if (baseW > 900) (baseW - 900).coerceAtLeast(0) else 0
        return DoorSpec(
            widthMm = baseW,
            doubleDoorStyle = doubleDoorStyle,
            leaf1Mm = defaultL1,
            leaf2Mm = defaultL2,
        )
    }

    fun withDoorWidth(groupIndex: Int, newWidthMm: Int): PartitionWall {
        val cleanW = newWidthMm.coerceAtLeast(0)
        val existing = doorSpecFor(groupIndex)
        val nextL1 = if (cleanW > 900) {
            if (existing.leaf1Mm in 1 until cleanW) existing.leaf1Mm else 900
        } else cleanW
        val nextL2 = if (cleanW > 900) (cleanW - nextL1).coerceAtLeast(0) else 0
        val updatedSpec = existing.copy(widthMm = cleanW, leaf1Mm = nextL1, leaf2Mm = nextL2)
        val nextMap = doorSpecs.toMutableMap().apply { put(groupIndex, updatedSpec) }
        return copy(
            doorWidthMm = if (groupIndex == 0) cleanW else doorWidthMm,
            doorSpecs = nextMap,
        )
    }

    fun withDoorStyle(groupIndex: Int, style: DoubleDoorStyle): PartitionWall {
        val existing = doorSpecFor(groupIndex)
        val l1 = if (style == DoubleDoorStyle.ASYMMETRIC && existing.isDoubleDoor) {
            if (existing.leaf1Mm in 1 until existing.widthMm) existing.leaf1Mm else 900
        } else existing.leaf1Mm
        val l2 = if (style == DoubleDoorStyle.ASYMMETRIC && existing.isDoubleDoor) {
            (existing.widthMm - l1).coerceAtLeast(0)
        } else existing.leaf2Mm
        val updatedSpec = existing.copy(doubleDoorStyle = style, leaf1Mm = l1, leaf2Mm = l2)
        val nextMap = doorSpecs.toMutableMap().apply { put(groupIndex, updatedSpec) }
        return copy(
            doubleDoorStyle = if (groupIndex == 0) style else doubleDoorStyle,
            doorSpecs = nextMap,
        )
    }

    fun withAsymmetricLeaves(groupIndex: Int, d1Mm: Int, d2Mm: Int): PartitionWall {
        val cleanD1 = d1Mm.coerceAtLeast(0)
        val cleanD2 = d2Mm.coerceAtLeast(0)
        val sumW = cleanD1 + cleanD2
        val updatedSpec = doorSpecFor(groupIndex).copy(
            widthMm = sumW,
            doubleDoorStyle = DoubleDoorStyle.ASYMMETRIC,
            leaf1Mm = cleanD1,
            leaf2Mm = cleanD2,
        )
        val nextMap = doorSpecs.toMutableMap().apply { put(groupIndex, updatedSpec) }
        return copy(
            doorWidthMm = if (groupIndex == 0) sumW else doorWidthMm,
            doubleDoorStyle = if (groupIndex == 0) DoubleDoorStyle.ASYMMETRIC else doubleDoorStyle,
            doorSpecs = nextMap,
        )
    }

    /** Door height = sum of heights of marked door rows minus 10 mm top offset. */
    fun computedDoorHeightMm(): Int {
        val dr = doorRows()
        if (dr.isEmpty()) return 0
        val raw = dr.sumOf { rowHeightsMm.getOrElse(it) { 0 } }
        return (raw - 10).coerceAtLeast(0)
    }

    /**
     * Bay widths in mm summing to [totalWidthMm].
     * Each door bay is adjusted to WD_i + 20 mm (10 mm offset left & right),
     * and remaining bays divide the leftover width equally.
     */
    fun computedBayWidthsMm(): List<Int> {
        val cols = columns.coerceIn(1, 15)
        val w = totalWidthMm.coerceAtLeast(cols * 100)
        val groups = doorGroups()
        if (groups.isEmpty()) {
            return splitEqually(w, cols)
        }

        val result = MutableList(cols) { 0 }
        val doorColSet = mutableSetOf<Int>()
        groups.forEachIndexed { gIdx, group ->
            val wd = doorSpecFor(gIdx).widthMm
            if (wd > 0) {
                val bayWidthForDoor = wd + 20 // 10 mm left + 10 mm right offset
                val perCol = splitEqually(bayWidthForDoor, group.size)
                group.forEachIndexed { idx, col ->
                    result[col] = perCol[idx]
                    doorColSet.add(col)
                }
            }
        }

        val nonDoorCols = (0 until cols).filter { it !in doorColSet }
        if (nonDoorCols.isNotEmpty()) {
            val usedByDoors = doorColSet.sumOf { result[it] }
            val remaining = (w - usedByDoors).coerceAtLeast(nonDoorCols.size * 50)
            val eq = splitEqually(remaining, nonDoorCols.size)
            nonDoorCols.forEachIndexed { idx, col -> result[col] = eq[idx] }
        }
        return result
    }

    fun withGridSize(newCols: Int, newRows: Int): PartitionWall {
        val c = newCols.coerceIn(1, 15)
        val r = newRows.coerceIn(1, 6)
        val nextRows = List(r) { idx ->
            rowHeightsMm.getOrElse(idx) {
                if (idx == 0) 2110 else 690
            }
        }
        val filteredDoors = doorCells.filter { key ->
            val parts = key.split(':')
            val ri = parts.getOrNull(0)?.toIntOrNull() ?: return@filter false
            val ci = parts.getOrNull(1)?.toIntOrNull() ?: return@filter false
            ri in 0 until r && ci in 0 until c
        }.toSet()
        val filteredDisabled = disabledSegments.filter { key ->
            val parts = key.split(':')
            if (parts.size != 3) return@filter false
            val ri = parts[1].toIntOrNull() ?: return@filter false
            val ci = parts[2].toIntOrNull() ?: return@filter false
            when (parts[0]) {
                "H" -> ri in 0..r && ci in 0 until c
                "V" -> ri in 0 until r && ci in 0..c
                else -> false
            }
        }.toSet()
        return copy(
            columns = c,
            rows = r,
            rowHeightsMm = nextRows,
            doorCells = filteredDoors,
            disabledSegments = filteredDisabled,
        )
    }

    companion object {
        fun splitEqually(total: Int, count: Int): List<Int> {
            if (count <= 0) return emptyList()
            val base = total / count
            val rem = total % count
            return List(count) { idx -> base + if (idx < rem) 1 else 0 }
        }
    }
}

@Serializable
data class AlumProject(
    val id: Long = 0,
    val name: String,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    /** Editable unit price per AlumItem.name; blank/absent means empty cell. */
    val unitPrices: Map<String, Double> = emptyMap(),
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
)

data class CutPiece(
    val profile: AlumItem,
    val lengthMm: Int,
    val label: String,
    val partitionName: String,
    val barNumber: Int = 0,
    val reusedFromPartition: String? = null,
)

data class ProfileLeftover(
    val barNumber: Int,
    val remainingMm: Int,
    val partitionName: String,
)

data class PartitionCalculationResult(
    val partitionId: Long,
    val partitionName: String,
    val widthMm: Int,
    val heightMm: Int,
    val doorHeightMm: Int,
    val doorCount: Int,
    val bayWidthsMm: List<Int>,
    val cutsByProfile: Map<AlumItem, List<CutPiece>>,
    val leftoversByProfile: Map<AlumItem, List<ProfileLeftover>>,
    val accessories: Map<AlumItem, Long>,
)

data class GlassCutPiece(
    val widthMm: Int,
    val heightMm: Int,
    val label: String,
    val partitionName: String,
    val panelNumber: Int = 0,
    val rotated: Boolean = false,
    val oversized: Boolean = false,
)

data class GlassResult(
    val totalPanels: Int = 0,
    val cutsByPartition: List<Pair<String, List<GlassCutPiece>>> = emptyList(),
    val oversizedCuts: List<GlassCutPiece> = emptyList(),
    val totalCutAreaMm2: Long = 0L,
    val totalStockAreaMm2: Long = 0L,
    val wastePercent: Double = 0.0,
)

data class ProjectCalculationResult(
    val projectId: Long,
    val quantities: Map<AlumItem, Long>,
    val partitionResults: List<PartitionCalculationResult>,
    val totalBarsByProfile: Map<AlumItem, Int>,
    val finalLeftoversByProfile: Map<AlumItem, List<ProfileLeftover>>,
    val oversizedCuts: List<CutPiece>,
    val glassResult: GlassResult = GlassResult(),
)

fun formatLength(mm: Int, unit: UnitSystem): String = when (unit) {
    UnitSystem.METRIC -> "$mm mm"
    UnitSystem.FPS -> {
        val totalInches = mm / 25.4
        val feet = floor(totalInches / 12.0).toInt()
        val inches = totalInches - feet * 12.0
        if (feet > 0) String.format(Locale.US, "%d' %.1f\"", feet, inches)
        else String.format(Locale.US, "%.1f\"", inches)
    }
}

fun formatNumber(value: Double): String {
    return if (value == floor(value)) {
        String.format(Locale.US, "%,.0f", value)
    } else {
        String.format(Locale.US, "%,.2f", value)
    }
}

fun parseLengthToMm(input: String, unit: UnitSystem): Int? {
    val clean = input.trim().replace(",", "")
    if (clean.isEmpty()) return null
    val num = clean.toDoubleOrNull() ?: return null
    if (num < 0) return null
    return when (unit) {
        UnitSystem.METRIC -> num.roundToInt()
        UnitSystem.FPS -> (num * 304.8).roundToInt()
    }
}

fun formatEditableLength(mm: Int, unit: UnitSystem): String = when (unit) {
    UnitSystem.METRIC -> mm.toString()
    UnitSystem.FPS -> String.format(Locale.US, "%.2f", mm / 304.8)
}
