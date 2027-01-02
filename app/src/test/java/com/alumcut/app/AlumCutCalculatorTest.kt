package com.alumcut.app

import com.alumcut.app.calc.AlumCutCalculator
import com.alumcut.app.model.AlumItem
import com.alumcut.app.model.DoubleDoorStyle
import com.alumcut.app.model.PartitionWall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlumCutCalculatorTest {

    private fun workedExampleWall() = PartitionWall(
        id = 1,
        name = "Partition 1",
        columns = 3,
        rows = 2,
        totalWidthMm = 3110,
        rowHeightsMm = listOf(2110, 690),
        doorWidthMm = 900,
        doorCells = setOf("0:0"),
    )

    @Test
    fun doorOffsetAdjustsBayWidthAndDoorHeight() {
        val wall = workedExampleWall()
        // 10mm offset left + right => 900 + 20 = 920mm door bay
        // Remaining 3110 - 920 = 2190mm split equally => 1095, 1095
        assertEquals(listOf(920, 1095, 1095), wall.computedBayWidthsMm())
        // H = sum of rows
        assertEquals(2800, wall.computedHeightMm)
        // HD = row1 - 10mm top offset
        assertEquals(2100, wall.computedDoorHeightMm())
    }

    @Test
    fun workedExampleCalculatesExactProfilesAndAccessories() {
        val res = AlumCutCalculator.calculateProject(1L, listOf(workedExampleWall()))
        val q = res.quantities

        assertEquals(2L, q[AlumItem.L_PROFILE])
        assertEquals(2L, q[AlumItem.T_PROFILE])
        assertEquals(1L, q[AlumItem.Z_PROFILE])
        assertEquals(1L, q[AlumItem.KICK_PLATE])
        assertEquals(1L, q[AlumItem.MID_RAIL])
        assertEquals(3L, q[AlumItem.FERMA_90])
        assertEquals(3L, q[AlumItem.FERMA_OVAL])

        assertEquals(4L, q[AlumItem.ANGLE_CONNECTOR])
        assertEquals(6L, q[AlumItem.T_CONNECTOR])
        assertEquals(4L, q[AlumItem.T_CROSS])
        assertEquals(1L, q[AlumItem.DOOR_LOCK])
        assertEquals(3L, q[AlumItem.DOOR_HINGE])
        assertEquals(32000L, q[AlumItem.GASKET])

        // Check Horizontal T deductions: end bay -30 (920-30=890, 1095-30=1065), middle bay -20 (1095-20=1075)
        val tCuts = res.partitionResults.first().cutsByProfile[AlumItem.T_PROFILE].orEmpty().map { it.lengthMm }
        assertTrue(2680 in tCuts) // vertical T: 2800 - 20 - 100
        assertTrue(890 in tCuts)  // bay 1 (end)
        assertTrue(1075 in tCuts) // bay 2 (middle)
        assertTrue(1065 in tCuts) // bay 3 (end)

        // Check 90° ferma above door = WD - 30 = 870
        val ferma90 = res.partitionResults.first().cutsByProfile[AlumItem.FERMA_90].orEmpty().map { it.lengthMm }
        assertEquals(4, ferma90.count { it == 860 }) // door cells: 900 - 40
        assertEquals(2, ferma90.count { it == 870 }) // above door: WD - 30

        // Check 13-item subtotal with example unit prices == 95,380 (excluding new 14th item Glazing)
        val first13Total = AlumItem.entries.filter { it != AlumItem.GLAZING }.sumOf { (q[it] ?: 0L) * it.exampleUnitPrice }
        assertEquals(95380.0, first13Total, 0.01)
        // Glazing (14th item) packs all 5 non-door glass panes onto 1830x3300mm panels
        assertTrue((q[AlumItem.GLAZING] ?: 0L) >= 1L)
        assertEquals(q[AlumItem.GLAZING], res.glassResult.totalPanels.toLong())
    }

    @Test
    fun doubleDoorSupportsSymmetricAndAsymmetricZProfiles() {
        val sym = workedExampleWall().copy(
            totalWidthMm = 3600,
            doorWidthMm = 1200,
            doubleDoorStyle = DoubleDoorStyle.SYMMETRIC,
        )
        val symZ = AlumCutCalculator.generateRawCuts(sym)[AlumItem.Z_PROFILE].orEmpty().map { it.lengthMm }
        assertEquals(2, symZ.count { it == 610 })  // WD/2 + 10
        assertEquals(4, symZ.count { it == 2000 }) // HD - 100

        val asym = sym.copy(doubleDoorStyle = DoubleDoorStyle.ASYMMETRIC)
        val asymZ = AlumCutCalculator.generateRawCuts(asym)[AlumItem.Z_PROFILE].orEmpty().map { it.lengthMm }
        assertEquals(1, asymZ.count { it == 910 })  // 900 + 10
        assertEquals(1, asymZ.count { it == 310 })  // (1200 - 900) + 10
        assertEquals(4, asymZ.count { it == 2000 }) // HD - 100
    }

    @Test
    fun crossPartitionLeftoverPoolingReusesOffcuts() {
        val p1 = PartitionWall(
            id = 1, name = "P1", columns = 1, rows = 1,
            totalWidthMm = 2000, rowHeightsMm = listOf(2000), doorWidthMm = 0,
        )
        val p2 = PartitionWall(
            id = 2, name = "P2", columns = 1, rows = 1,
            totalWidthMm = 1800, rowHeightsMm = listOf(2000), doorWidthMm = 0,
        )
        val combined = AlumCutCalculator.calculateProject(1L, listOf(p1, p2))
        // Both kick-plates (2000 + 1800 = 3800 <= 5970) must fit in ONE single 5970mm bar!
        assertEquals(1L, combined.quantities[AlumItem.KICK_PLATE])
        val p2KickCuts = combined.partitionResults[1].cutsByProfile[AlumItem.KICK_PLATE].orEmpty()
        assertEquals("P1", p2KickCuts.first().reusedFromPartition)
    }

    @Test
    fun oversizedTopRailSplitsCleanlyAcrossBars() {
        val wide = PartitionWall(
            id = 1, name = "Wide Hall", columns = 6, rows = 2,
            totalWidthMm = 7200, rowHeightsMm = listOf(2100, 700), doorWidthMm = 0,
        )
        val res = AlumCutCalculator.calculateProject(1L, listOf(wide))
        val lCuts = res.partitionResults.first().cutsByProfile[AlumItem.L_PROFILE].orEmpty()
        assertTrue(lCuts.any { it.label.contains("Splice 1") && it.lengthMm == 5970 })
        assertTrue(lCuts.any { it.label.contains("Splice 2") && it.lengthMm == 1230 })
        assertTrue(res.oversizedCuts.isEmpty())
    }

    @Test
    fun ovalFermaCountsTopMiddleBottomRowsProperly() {
        val threeRows = PartitionWall(
            id = 1, name = "3-Row", columns = 2, rows = 3,
            totalWidthMm = 2400, rowHeightsMm = listOf(1000, 1100, 700), doorWidthMm = 0,
        )
        val oval = AlumCutCalculator.generateRawCuts(threeRows)[AlumItem.FERMA_OVAL].orEmpty().map { it.lengthMm }
        assertEquals(4, oval.count { it == 850 })  // bottom row: 1000 - 150
        assertEquals(4, oval.count { it == 1080 }) // middle row: 1100 - 20
        assertEquals(4, oval.count { it == 670 })  // top row: 700 - 30
    }

    @Test
    fun twoSeparateDoorsUseIndependentWidths() {
        val wall = PartitionWall(
            id = 1, name = "Two Doors", columns = 4, rows = 2,
            totalWidthMm = 4200, rowHeightsMm = listOf(2110, 690),
            doorCells = setOf("0:0", "0:3"),
        ).withDoorWidth(0, 800).withDoorWidth(1, 1000)

        // Door 1 bay = 820, Door 2 bay = 1020, remaining = 2360 -> 1180, 1180
        assertEquals(listOf(820, 1180, 1180, 1020), wall.computedBayWidthsMm())

        val midRails = AlumCutCalculator.generateRawCuts(wall)[AlumItem.MID_RAIL].orEmpty().map { it.lengthMm }
        assertEquals(listOf(760, 960), midRails)

        val acc = AlumCutCalculator.calculateAccessories(wall)
        assertEquals(2L, acc[AlumItem.DOOR_LOCK])
        assertEquals(6L, acc[AlumItem.DOOR_HINGE])
    }

    @Test
    fun asymmetricDoubleDoorUsesCustomD1AndD2() {
        val wall = workedExampleWall()
            .copy(totalWidthMm = 3600)
            .withAsymmetricLeaves(0, d1Mm = 850, d2Mm = 450)

        assertEquals(1300, wall.doorSpecFor(0).widthMm)
        assertEquals(listOf(1320, 1140, 1140), wall.computedBayWidthsMm())

        val zTops = AlumCutCalculator.generateRawCuts(wall)[AlumItem.Z_PROFILE].orEmpty().map { it.lengthMm }
        assertTrue(860 in zTops) // D1 + 10
        assertTrue(460 in zTops) // D2 + 10
    }

    @Test
    fun reusePrioritizesEarlierPartitionLongLeftoversAcrossProfiles() {
        val p1 = PartitionWall(
            id = 1, name = "Partition 1", columns = 1, rows = 1,
            totalWidthMm = 3000, rowHeightsMm = listOf(2200), doorWidthMm = 0,
        )
        val p2 = PartitionWall(
            id = 2, name = "Partition 2", columns = 1, rows = 1,
            totalWidthMm = 2500, rowHeightsMm = listOf(2200), doorWidthMm = 0,
        )
        val res = AlumCutCalculator.calculateProject(1L, listOf(p1, p2))
        // Kick-plates: 3000 + 2500 = 5500 <= 5970 -> 1 bar total!
        assertEquals(1L, res.quantities[AlumItem.KICK_PLATE])
        val p2Kick = res.partitionResults[1].cutsByProfile[AlumItem.KICK_PLATE].orEmpty()
        assertEquals("Partition 1", p2Kick.first().reusedFromPartition)
    }

    @Test
    fun trimCutoutsAdjustProfilesAndKickPlate() {
        val base = workedExampleWall().copy(
            trimCutouts = listOf(
                com.alumcut.app.model.TrimCutout(
                    id = "t1",
                    lengthMm = 300,
                    heightMm = 250,
                    corner = com.alumcut.app.model.TrimCorner.BOTTOM_RIGHT,
                ),
            ),
        )
        val cuts = AlumCutCalculator.generateRawCuts(base)
        val lLengths = cuts[AlumItem.L_PROFILE].orEmpty().map { it.lengthMm }
        assertTrue(300 in lLengths)
        assertTrue(250 in lLengths)
        // Right wall jamb reduced by 250: 2800 - 100 - 250 = 2450
        assertTrue(2450 in lLengths)
        // Wall kick-plate reduced by bottom trim L=300: 3110 - 900 - 20 - 300 = 1890
        val kLengths = cuts[AlumItem.KICK_PLATE].orEmpty().map { it.lengthMm }
        assertTrue(1890 in kLengths)
    }

    @Test
    fun glassCutsFollowBottomMiddleTopAndEndVsMiddleRules() {
        // 4 cols (door at 0:0), 3 rows: bay widths = [920, 1000, 1000, 1000], rows = [1000, 1100, 700]
        val wall = PartitionWall(
            id = 1, name = "Glass 4x3", columns = 4, rows = 3,
            totalWidthMm = 3920, rowHeightsMm = listOf(1000, 1100, 700),
            doorWidthMm = 900, doorCells = setOf("0:0"),
        )
        val cuts = AlumCutCalculator.generateGlassCuts(wall).associateBy { it.label }

        // Door cell excluded
        assertTrue("R1 B1" !in cuts)

        // Bottom row (h = y - 120 = 880)
        assertEquals(960 to 880, cuts["R1 B2"]!!.let { it.widthMm to it.heightMm }) // next to door => -40
        assertEquals(970 to 880, cuts["R1 B3"]!!.let { it.widthMm to it.heightMm }) // middle => -30
        assertEquals(960 to 880, cuts["R1 B4"]!!.let { it.widthMm to it.heightMm }) // end => -40

        // Middle row (h = y - 30 = 1070)
        assertEquals(880 to 1070, cuts["R2 B1"]!!.let { it.widthMm to it.heightMm }) // end => -40
        assertEquals(970 to 1070, cuts["R2 B2"]!!.let { it.widthMm to it.heightMm }) // middle => -30
        assertEquals(970 to 1070, cuts["R2 B3"]!!.let { it.widthMm to it.heightMm }) // middle => -30
        assertEquals(960 to 1070, cuts["R2 B4"]!!.let { it.widthMm to it.heightMm }) // end => -40

        // Top row (h = y - 40 = 660)
        assertEquals(880 to 660, cuts["R3 B1"]!!.let { it.widthMm to it.heightMm }) // end => -40
        assertEquals(970 to 660, cuts["R3 B2"]!!.let { it.widthMm to it.heightMm }) // middle => -30
        assertEquals(970 to 660, cuts["R3 B3"]!!.let { it.widthMm to it.heightMm }) // middle => -30
        assertEquals(960 to 660, cuts["R3 B4"]!!.let { it.widthMm to it.heightMm }) // end => -40
    }

    @Test
    fun glassFfdPackingComputesExactPanelsAndWastePercent() {
        val p = PartitionWall(
            id = 1, name = "Single Bay", columns = 1, rows = 1,
            totalWidthMm = 1040, rowHeightsMm = listOf(2120), doorWidthMm = 0,
        )
        // Glass cut: (1040 - 40) x (2120 - 120) = 1000 x 2000 = 2,000,000 mm2
        // Fits on 1 panel of 1830 x 3300 = 6,039,000 mm2
        // Waste = (6,039,000 - 2,000,000) * 100 / 6,039,000 = 66.8819...%
        val res = AlumCutCalculator.calculateGlazing(listOf(p))
        assertEquals(1, res.totalPanels)
        assertEquals(2_000_000L, res.totalCutAreaMm2)
        assertEquals(6_039_000L, res.totalStockAreaMm2)
        assertEquals((6_039_000L - 2_000_000L) * 100.0 / 6_039_000.0, res.wastePercent, 0.001)
    }

    @Test
    fun glassOversizedPaneIsFlaggedWhenExceedingStockPanel() {
        val huge = PartitionWall(
            id = 1, name = "Huge Glass", columns = 1, rows = 1,
            totalWidthMm = 2000, rowHeightsMm = listOf(3500), doorWidthMm = 0,
        )
        // Cut: 1960 x 3380 > 1830 x 3300 in both orientations
        val res = AlumCutCalculator.calculateGlazing(listOf(huge))
        assertEquals(0, res.totalPanels)
        assertEquals(1, res.oversizedCuts.size)
        assertTrue(res.oversizedCuts.first().oversized)
    }
}
