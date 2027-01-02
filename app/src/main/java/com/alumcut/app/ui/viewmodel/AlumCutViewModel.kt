package com.alumcut.app.ui.viewmodel

import android.app.Application
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.alumcut.app.AlumCutApp
import com.alumcut.app.calc.AlumCutCalculator
import com.alumcut.app.model.AlumItem
import com.alumcut.app.model.AlumProject
import com.alumcut.app.model.DoubleDoorStyle
import com.alumcut.app.model.PartitionWall
import com.alumcut.app.model.ProjectCalculationResult
import com.alumcut.app.model.UnitSystem
import com.alumcut.app.model.formatLength
import com.alumcut.app.model.formatNumber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class AlumCutUiState(
    val projects: List<AlumProject> = emptyList(),
    val partitions: List<PartitionWall> = emptyList(),
) {
    fun project(id: Long): AlumProject? = projects.firstOrNull { it.id == id }
    fun partitionsFor(projectId: Long): List<PartitionWall> = partitions.filter { it.projectId == projectId }
}

class AlumCutViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as AlumCutApp).repository

    val uiState: StateFlow<AlumCutUiState> = combine(
        repo.projectsFlow,
        repo.partitionsFlow,
    ) { projects, partitions ->
        AlumCutUiState(projects, partitions)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AlumCutUiState(),
    )

    private val _activeProjectId = MutableStateFlow(0L)
    val activeProjectId: StateFlow<Long> = _activeProjectId.asStateFlow()

    private val _workingWall = MutableStateFlow(defaultWall(0L, 1))
    val workingWall: StateFlow<PartitionWall> = _workingWall.asStateFlow()

    private val _lastResult = MutableStateFlow<ProjectCalculationResult?>(null)
    val lastResult: StateFlow<ProjectCalculationResult?> = _lastResult.asStateFlow()

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    fun createProject(name: String, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val id = repo.saveProject(AlumProject(name = name.trim().ifBlank { "LTZ Project" }))
            _activeProjectId.value = id
            _workingWall.value = defaultWall(id, 1)
            onCreated(id)
        }
    }

    fun openProject(projectId: Long) {
        _activeProjectId.value = projectId
        val nextNum = uiState.value.partitionsFor(projectId).size + 1
        _workingWall.value = defaultWall(projectId, nextNum)
    }

    fun deleteProject(project: AlumProject) {
        viewModelScope.launch {
            repo.deleteProject(project)
            _snackbar.tryEmit("Deleted \"${project.name}\"")
        }
    }

    fun updateUnitSystem(projectId: Long, unit: UnitSystem) {
        val project = uiState.value.project(projectId) ?: return
        viewModelScope.launch {
            repo.saveProject(project.copy(unitSystem = unit))
        }
    }

    fun updateUnitPrice(projectId: Long, item: AlumItem, rawText: String) {
        val project = uiState.value.project(projectId) ?: return
        val nextMap = project.unitPrices.toMutableMap()
        val parsed = rawText.trim().replace(",", "").toDoubleOrNull()
        if (parsed == null || parsed < 0) {
            nextMap.remove(item.name)
        } else {
            nextMap[item.name] = parsed
        }
        viewModelScope.launch {
            repo.saveProject(project.copy(unitPrices = nextMap))
        }
    }

    fun loadExamplePrices(projectId: Long) {
        val project = uiState.value.project(projectId) ?: return
        val map = AlumItem.entries.associate { it.name to it.exampleUnitPrice }
        viewModelScope.launch {
            repo.saveProject(project.copy(unitPrices = map))
            _snackbar.tryEmit("Loaded example ETB unit prices")
        }
    }

    fun clearPrices(projectId: Long) {
        val project = uiState.value.project(projectId) ?: return
        viewModelScope.launch {
            repo.saveProject(project.copy(unitPrices = emptyMap()))
        }
    }

    fun updateWorkingWall(transform: (PartitionWall) -> PartitionWall) {
        _workingWall.value = transform(_workingWall.value)
    }

    fun toggleHorizontalSegment(hLine: Int, col: Int) {
        val key = "H:$hLine:$col"
        updateWorkingWall { w ->
            val next = w.disabledSegments.toMutableSet()
            if (!next.add(key)) next.remove(key)
            w.copy(disabledSegments = next)
        }
    }

    fun toggleVerticalSegment(row: Int, vLine: Int) {
        val key = "V:$row:$vLine"
        updateWorkingWall { w ->
            val next = w.disabledSegments.toMutableSet()
            if (!next.add(key)) next.remove(key)
            w.copy(disabledSegments = next)
        }
    }

    fun toggleDoorCell(row: Int, col: Int) {
        val key = "$row:$col"
        updateWorkingWall { w ->
            val next = w.doorCells.toMutableSet()
            if (!next.add(key)) next.remove(key)
            w.copy(doorCells = next)
        }
    }

    fun toggleDoubleDoorStyle() {
        updateWorkingWall { w ->
            val next = if (w.doubleDoorStyle == DoubleDoorStyle.SYMMETRIC) {
                DoubleDoorStyle.ASYMMETRIC
            } else {
                DoubleDoorStyle.SYMMETRIC
            }
            w.copy(doubleDoorStyle = next)
        }
    }

    fun editSavedPartition(wall: PartitionWall) {
        _workingWall.value = wall
    }

    fun deleteSavedPartition(wall: PartitionWall) {
        viewModelScope.launch {
            repo.deletePartition(wall)
            _snackbar.tryEmit("Deleted ${wall.name}")
        }
    }

    /** Saves current wall and resets the gridded screen for the next partition wall. */
    fun saveCurrentWallAndClear() {
        val wall = _workingWall.value
        val pid = _activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            repo.savePartition(wall.copy(projectId = pid))
            val countAfter = uiState.value.partitionsFor(pid).count { it.id != wall.id } + 1
            _workingWall.value = defaultWall(pid, countAfter + 1)
            _snackbar.tryEmit("Saved \"${wall.name}\" — grid cleared for next partition")
        }
    }

    /** Computes exact project-wide totals strictly from saved partitions (pooling leftovers across partitions). */
    fun calculateAndOpen(onReady: (Long) -> Unit) {
        val pid = _activeProjectId.value
        if (pid <= 0L) return
        val saved = uiState.value.partitionsFor(pid).toMutableList()
        val current = _workingWall.value

        // If editing an already-saved partition, apply its latest unsaved edits without adding default drafts
        if (current.id > 0L && current.totalWidthMm > 0 && current.computedHeightMm > 0) {
            val idx = saved.indexOfFirst { it.id == current.id }
            if (idx >= 0) saved[idx] = current
        }

        if (saved.isEmpty()) {
            _snackbar.tryEmit("Save at least one partition wall first (tap Save & Next)")
            return
        }

        _lastResult.value = AlumCutCalculator.calculateProject(pid, saved)
        onReady(pid)
    }

    fun recomputeResult(projectId: Long) {
        val saved = uiState.value.partitionsFor(projectId)
        if (saved.isNotEmpty()) {
            _lastResult.value = AlumCutCalculator.calculateProject(projectId, saved)
        }
    }

    fun shareTextReport(project: AlumProject, result: ProjectCalculationResult) {
        val ctx = getApplication<Application>()
        val unit = project.unitSystem
        val sb = StringBuilder()
        sb.appendLine("ALUMCUT-LTZ — LTZ PARTITION SCHEDULE")
        sb.appendLine("Project: ${project.name}")
        sb.appendLine("Units: ${unit.label} | Stock bar: ${formatLength(5970, unit)} | Glass panel: 1830 × 3300 mm")
        sb.appendLine()
        sb.appendLine("TABLE 1 — QUANTITY & PRICE")
        var grandTotal = 0.0
        AlumItem.entries.forEach { item ->
            val qty = result.quantities[item] ?: 0L
            val price = project.unitPrices[item.name] ?: 0.0
            val lineTotal = qty * price
            grandTotal += lineTotal
            sb.appendLine("${item.number}. ${item.displayName}: $qty ${item.unitLabel} × ${formatNumber(price)} = ${formatNumber(lineTotal)}")
        }
        sb.appendLine("GRAND TOTAL: ${formatNumber(grandTotal)}")
        sb.appendLine()
        sb.appendLine("TABLE 2 — CUT LIST & LEFTOVERS BY PROFILE")
        AlumItem.profiles.forEach { profile ->
            sb.appendLine()
            sb.appendLine("[${profile.displayName}]")
            sb.appendLine("Partition | Cut list | Leftover list")
            result.partitionResults.forEach { pr ->
                val cuts = pr.cutsByProfile[profile].orEmpty()
                val left = pr.leftoversByProfile[profile].orEmpty()
                val cutStr = if (cuts.isEmpty()) "—" else cuts.joinToString(", ") {
                    val reuse = if (it.reusedFromPartition != null) "(from ${it.reusedFromPartition})" else ""
                    "B${it.barNumber}:${it.lengthMm}$reuse"
                }
                val loStr = if (left.isEmpty()) "—" else left.joinToString(", ") { "B${it.barNumber}:${it.remainingMm}" }
                sb.appendLine("${pr.partitionName} | $cutStr | $loStr")
            }
        }

        sb.appendLine()
        sb.appendLine("TABLE 3 — GLASS CUT LIST (1830 × 3300 mm)")
        sb.appendLine("Partition | Glass Cut List")
        result.glassResult.cutsByPartition.forEach { (partName, cuts) ->
            val listStr = if (cuts.isEmpty()) "—" else cuts.joinToString(", ") { g ->
                val pTag = if (g.oversized) "OVERSIZED" else "P${g.panelNumber}"
                "$pTag (${g.label}): ${g.widthMm}×${g.heightMm}mm"
            }
            sb.appendLine("$partName | $listStr")
        }
        sb.appendLine("Panels needed: ${result.glassResult.totalPanels}")
        sb.appendLine("Glass wastage: ${String.format(java.util.Locale.US, "%.1f%%", result.glassResult.wastePercent)}")

        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                val dir = File(ctx.cacheDir, "reports").apply { mkdirs() }
                val safe = project.name.replace(Regex("[^A-Za-z0-9_-]"), "_")
                File(dir, "AlumCut-LTZ_${safe}.txt").apply { writeText(sb.toString()) }
            }
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "AlumCut-LTZ — ${project.name}")
                putExtra(Intent.EXTRA_TEXT, sb.toString())
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Share AlumCut-LTZ Schedule").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launched = runCatching { ctx.startActivity(chooser) }.isSuccess
            if (!launched) {
                _snackbar.tryEmit("Could not open share sheet")
            }
        }
    }

    private fun defaultWall(projectId: Long, index: Int) = PartitionWall(
        id = 0,
        projectId = projectId,
        name = "Partition $index",
        columns = 3,
        rows = 2,
        totalWidthMm = 3110,
        rowHeightsMm = listOf(2110, 690),
        doorWidthMm = 900,
        doorCells = setOf("0:0"),
    )
}
