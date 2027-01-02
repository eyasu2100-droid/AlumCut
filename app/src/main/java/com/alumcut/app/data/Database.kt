package com.alumcut.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import com.alumcut.app.model.AlumProject
import com.alumcut.app.model.DoubleDoorStyle
import com.alumcut.app.model.PartitionWall
import com.alumcut.app.model.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

internal val AlumJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

@Entity(tableName = "projects")
data class AlumProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val unitSystem: String,
    val unitPricesJson: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
) {
    fun toDomain() = AlumProject(
        id = id,
        name = name,
        unitSystem = runCatching { UnitSystem.valueOf(unitSystem) }.getOrDefault(UnitSystem.METRIC),
        unitPrices = runCatching { AlumJson.decodeFromString<Map<String, Double>>(unitPricesJson) }.getOrDefault(emptyMap()),
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
    )
}

fun AlumProject.toEntity() = AlumProjectEntity(
    id = id,
    name = name,
    unitSystem = unitSystem.name,
    unitPricesJson = AlumJson.encodeToString(unitPrices),
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

@Entity(
    tableName = "partitions",
    foreignKeys = [
        ForeignKey(
            entity = AlumProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("projectId")],
)
data class PartitionWallEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val name: String,
    val columns: Int,
    val rows: Int,
    val totalWidthMm: Int,
    val rowHeightsJson: String,
    val doorWidthMm: Int,
    val doubleDoorStyle: String,
    val doorCellsJson: String,
    val disabledSegmentsJson: String,
    val doorSpecsJson: String = "{}",
    val trimCutoutsJson: String = "[]",
    val updatedAtEpochMs: Long,
) {
    fun toDomain() = PartitionWall(
        id = id,
        projectId = projectId,
        name = name,
        columns = columns,
        rows = rows,
        totalWidthMm = totalWidthMm,
        rowHeightsMm = runCatching { AlumJson.decodeFromString<List<Int>>(rowHeightsJson) }.getOrDefault(listOf(2110, 690)),
        doorWidthMm = doorWidthMm,
        doubleDoorStyle = runCatching { DoubleDoorStyle.valueOf(doubleDoorStyle) }.getOrDefault(DoubleDoorStyle.SYMMETRIC),
        doorSpecs = runCatching {
            AlumJson.decodeFromString<Map<Int, com.alumcut.app.model.DoorSpec>>(doorSpecsJson)
        }.getOrDefault(emptyMap()),
        doorCells = runCatching { AlumJson.decodeFromString<Set<String>>(doorCellsJson) }.getOrDefault(emptySet()),
        disabledSegments = runCatching { AlumJson.decodeFromString<Set<String>>(disabledSegmentsJson) }.getOrDefault(emptySet()),
        trimCutouts = runCatching {
            AlumJson.decodeFromString<List<com.alumcut.app.model.TrimCutout>>(trimCutoutsJson)
        }.getOrDefault(emptyList()),
        updatedAtEpochMs = updatedAtEpochMs,
    )
}

fun PartitionWall.toEntity() = PartitionWallEntity(
    id = id,
    projectId = projectId,
    name = name,
    columns = columns,
    rows = rows,
    totalWidthMm = totalWidthMm,
    rowHeightsJson = AlumJson.encodeToString(rowHeightsMm),
    doorWidthMm = doorWidthMm,
    doubleDoorStyle = doubleDoorStyle.name,
    doorCellsJson = AlumJson.encodeToString(doorCells),
    disabledSegmentsJson = AlumJson.encodeToString(disabledSegments),
    doorSpecsJson = AlumJson.encodeToString(doorSpecs),
    trimCutoutsJson = AlumJson.encodeToString(trimCutouts),
    updatedAtEpochMs = updatedAtEpochMs,
)

@Dao
interface AlumProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<AlumProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun getById(id: Long): AlumProjectEntity?

    @Upsert
    suspend fun upsert(entity: AlumProjectEntity): Long

    @Delete
    suspend fun delete(entity: AlumProjectEntity)
}

@Dao
interface PartitionDao {
    @Query("SELECT * FROM partitions ORDER BY id ASC")
    fun observeAll(): Flow<List<PartitionWallEntity>>

    @Upsert
    suspend fun upsert(entity: PartitionWallEntity): Long

    @Delete
    suspend fun delete(entity: PartitionWallEntity)
}

@Database(
    entities = [AlumProjectEntity::class, PartitionWallEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class AlumCutDatabase : RoomDatabase() {
    abstract fun projectDao(): AlumProjectDao
    abstract fun partitionDao(): PartitionDao

    companion object {
        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE partitions ADD COLUMN doorSpecsJson TEXT NOT NULL DEFAULT '{}'")
            }
        }

        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE partitions ADD COLUMN trimCutoutsJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        @Volatile
        private var instance: AlumCutDatabase? = null

        fun getInstance(context: Context): AlumCutDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AlumCutDatabase::class.java,
                    "alumcut.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}

class AlumCutRepository(private val db: AlumCutDatabase) {
    val projectsFlow: Flow<List<AlumProject>> = db.projectDao().observeAll().map { list -> list.map { it.toDomain() } }
    val partitionsFlow: Flow<List<PartitionWall>> = db.partitionDao().observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun saveProject(project: AlumProject): Long =
        db.projectDao().upsert(project.copy(updatedAtEpochMs = System.currentTimeMillis()).toEntity())

    suspend fun deleteProject(project: AlumProject) =
        db.projectDao().delete(project.toEntity())

    suspend fun savePartition(wall: PartitionWall): Long {
        val id = db.partitionDao().upsert(wall.copy(updatedAtEpochMs = System.currentTimeMillis()).toEntity())
        db.projectDao().getById(wall.projectId)?.let { p ->
            db.projectDao().upsert(p.copy(updatedAtEpochMs = System.currentTimeMillis()))
        }
        return id
    }

    suspend fun deletePartition(wall: PartitionWall) =
        db.partitionDao().delete(wall.toEntity())
}
