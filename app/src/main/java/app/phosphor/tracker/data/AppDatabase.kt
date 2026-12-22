package app.phosphor.tracker.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PhosphorDao {
    // Regimen blocks
    @Query("SELECT * FROM regimen_blocks ORDER BY fromDay ASC, id ASC")
    fun observeBlocks(): Flow<List<RegimenBlockEntity>>

    @Query("SELECT * FROM regimen_blocks ORDER BY fromDay ASC, id ASC")
    suspend fun getBlocks(): List<RegimenBlockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlock(block: RegimenBlockEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlocks(blocks: List<RegimenBlockEntity>)

    @Delete
    suspend fun deleteBlock(block: RegimenBlockEntity)

    @Query("DELETE FROM regimen_blocks")
    suspend fun clearBlocks()

    // Injections
    @Query("SELECT * FROM injections ORDER BY timestampMs ASC")
    fun observeInjections(): Flow<List<InjectionEntity>>

    @Query("SELECT * FROM injections ORDER BY timestampMs ASC")
    suspend fun getInjections(): List<InjectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInjection(item: InjectionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInjections(items: List<InjectionEntity>)

    @Delete
    suspend fun deleteInjection(item: InjectionEntity)

    @Query("DELETE FROM injections")
    suspend fun clearInjections()

    // Presets
    @Query("SELECT * FROM saved_presets ORDER BY createdAtMs DESC")
    fun observePresets(): Flow<List<SavedPresetEntity>>

    @Query("SELECT * FROM saved_presets ORDER BY createdAtMs DESC")
    suspend fun getPresets(): List<SavedPresetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreset(preset: SavedPresetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPresets(presets: List<SavedPresetEntity>)

    @Delete
    suspend fun deletePreset(preset: SavedPresetEntity)

    @Query("DELETE FROM saved_presets")
    suspend fun clearPresets()

    // Labs
    @Query("SELECT * FROM lab_results ORDER BY timestampMs DESC")
    fun observeLabs(): Flow<List<LabResultEntity>>

    @Query("SELECT * FROM lab_results ORDER BY timestampMs DESC")
    suspend fun getLabs(): List<LabResultEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLab(lab: LabResultEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLabs(labs: List<LabResultEntity>)

    @Delete
    suspend fun deleteLab(lab: LabResultEntity)

    @Query("DELETE FROM lab_results")
    suspend fun clearLabs()

    // Vials
    @Query("SELECT * FROM vials ORDER BY isActive DESC, id DESC")
    fun observeVials(): Flow<List<VialEntity>>

    @Query("SELECT * FROM vials ORDER BY isActive DESC, id DESC")
    suspend fun getVials(): List<VialEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVial(vial: VialEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVials(vials: List<VialEntity>)

    @Update
    suspend fun updateVial(vial: VialEntity)

    @Delete
    suspend fun deleteVial(vial: VialEntity)

    @Query("DELETE FROM vials")
    suspend fun clearVials()

    // Supplies
    @Query("SELECT * FROM supplies ORDER BY category ASC, name ASC")
    fun observeSupplies(): Flow<List<SupplyItemEntity>>

    @Query("SELECT * FROM supplies ORDER BY category ASC, name ASC")
    suspend fun getSupplies(): List<SupplyItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSupply(item: SupplyItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupplies(items: List<SupplyItemEntity>)

    @Delete
    suspend fun deleteSupply(item: SupplyItemEntity)

    @Query("DELETE FROM supplies")
    suspend fun clearSupplies()

    // Journal
    @Query("SELECT * FROM journal_entries ORDER BY timestampMs DESC")
    fun observeJournal(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries ORDER BY timestampMs DESC")
    suspend fun getJournal(): List<JournalEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJournal(entry: JournalEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJournal(entries: List<JournalEntryEntity>)

    @Delete
    suspend fun deleteJournal(entry: JournalEntryEntity)

    @Query("DELETE FROM journal_entries")
    suspend fun clearJournal()

    // Milestones
    @Query("SELECT * FROM milestones ORDER BY dateIso ASC")
    fun observeMilestones(): Flow<List<MilestoneEntity>>

    @Query("SELECT * FROM milestones ORDER BY dateIso ASC")
    suspend fun getMilestones(): List<MilestoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMilestone(m: MilestoneEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMilestones(items: List<MilestoneEntity>)

    @Delete
    suspend fun deleteMilestone(m: MilestoneEntity)

    @Query("DELETE FROM milestones")
    suspend fun clearMilestones()

    // Custom reminders
    @Query("SELECT * FROM custom_reminders ORDER BY isEnabled DESC, hour ASC, minute ASC, id ASC")
    fun observeReminders(): Flow<List<CustomReminderEntity>>

    @Query("SELECT * FROM custom_reminders ORDER BY isEnabled DESC, hour ASC, minute ASC, id ASC")
    suspend fun getReminders(): List<CustomReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(r: CustomReminderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminders(items: List<CustomReminderEntity>)

    @Delete
    suspend fun deleteReminder(r: CustomReminderEntity)

    @Query("DELETE FROM custom_reminders")
    suspend fun clearReminders()
}

@Database(
    entities = [
        RegimenBlockEntity::class,
        InjectionEntity::class,
        SavedPresetEntity::class,
        LabResultEntity::class,
        VialEntity::class,
        SupplyItemEntity::class,
        JournalEntryEntity::class,
        MilestoneEntity::class,
        CustomReminderEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): PhosphorDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "phosphor_hrt.db"
            ).build().also { INSTANCE = it }
        }
    }
}
