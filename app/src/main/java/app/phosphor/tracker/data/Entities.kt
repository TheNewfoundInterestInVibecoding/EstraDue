package app.phosphor.tracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "regimen_blocks")
data class RegimenBlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val isRepeating: Boolean = true,
    val esterName: String = "EV_IM",
    val doseMg: Double = 5.0,
    val intervalDays: Double = 5.0,
    val fromDay: Double = 0.0,
    val stopOnDay: Double? = null,
    val firstDoseMg: Double? = null,
    val label: String = ""
)

@Serializable
@Entity(tableName = "injections")
data class InjectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val esterName: String,
    val doseMg: Double,
    val volumeMl: Double? = null,
    val route: String = "IM",
    val siteId: String = "vg_r",
    val needleGauge: String = "25G 1\"",
    val status: String = "LOGGED",           // LOGGED | SKIPPED
    val isOneOffOverride: Boolean = false,
    val overrideNextIntervalDays: Double? = null,
    val reanchorFromHere: Boolean = true,
    val vialId: Long? = null,
    val painScore: Int = 1,                  // 1..5
    val bleeding: Boolean = false,
    val notes: String = ""
)

@Serializable
@Entity(tableName = "saved_presets")
data class SavedPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtMs: Long,
    val blocksJson: String
)

@Serializable
@Entity(tableName = "lab_results")
data class LabResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val e2PgMl: Double? = null,
    val totalTNgDl: Double? = null,
    val freeTPgMl: Double? = null,
    val shbgNmolL: Double? = null,
    val prolactinNgMl: Double? = null,
    val lhIU: Double? = null,
    val fshIU: Double? = null,
    val dhtPgMl: Double? = null,
    val progesteroneNgMl: Double? = null,
    val hematocritPct: Double? = null,
    val astUL: Double? = null,
    val altUL: Double? = null,
    val timingTag: String = "TROUGH",        // TROUGH | MID | PEAK | AUTO
    val notes: String = ""
)

@Serializable
@Entity(tableName = "vials")
data class VialEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val esterName: String,
    val concentrationMgMl: Double,
    val carrierOil: String = "MCT",
    val initialVolumeMl: Double = 10.0,
    val remainingVolumeMl: Double = 10.0,
    val deadSpaceMlPerDraw: Double = 0.03,
    val openedDateIso: String = "",
    val expiryDateIso: String = "",
    val costUsd: Double = 75.0,
    val isActive: Boolean = true,
    val notes: String = ""
)

@Serializable
@Entity(tableName = "supplies")
data class SupplyItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String,                    // NEEDLE_DRAW | NEEDLE_INJ | SYRINGE | SWAB | SHARPS | BANDAGE | OTHER
    val quantity: Int,
    val capacity: Int = 100,
    val lowThreshold: Int = 10,
    val autoDecrement: Boolean = true,
    val unitCostUsd: Double = 0.0
)

@Serializable
@Entity(tableName = "journal_entries")
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateIso: String,
    val timestampMs: Long,
    val mood: Int = 3,
    val energy: Int = 3,
    val anxiety: Int = 2,
    val sleep: Int = 3,
    val libido: Int = 3,
    val tagsCsv: String = "",
    val notes: String = ""
)

@Serializable
@Entity(tableName = "milestones")
data class MilestoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val dateIso: String,
    val note: String = "",
    val isCustom: Boolean = true,
    val isReached: Boolean = false
)

@Serializable
@Entity(tableName = "custom_reminders")
data class CustomReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val note: String = "",
    val category: String = "GENERAL",        // GENERAL | MED | LAB | SUPPLY | PHOTO | CLINIC
    val ruleType: String = "MONTHLY_DAY",    // ReminderRuleType.name
    val hour: Int = 9,
    val minute: Int = 0,
    val startDateIso: String = "2026-12-22",
    val endDateIso: String? = null,
    val intervalDays: Int = 30,
    val weekdaysCsv: String = "1",
    val monthDay: Int = 2,
    val nthWeek: Int = 1,
    val nthWeekday: Int = 7,
    val specificDatesCsv: String = "",
    val relativeOffsetDays: Int = -1,
    val isEnabled: Boolean = true,
    val isDiscreet: Boolean = false,
    val lastCompletedDateIso: String? = null
)

@Serializable
data class FullBackupPayload(
    val version: Int = 1,
    val exportedAtMs: Long,
    val startDateIso: String,
    val regimenName: String,
    val calibrationFactor: Double,
    val targetLowPgMl: Double,
    val targetHighPgMl: Double,
    val blocks: List<RegimenBlockEntity> = emptyList(),
    val injections: List<InjectionEntity> = emptyList(),
    val presets: List<SavedPresetEntity> = emptyList(),
    val labs: List<LabResultEntity> = emptyList(),
    val vials: List<VialEntity> = emptyList(),
    val supplies: List<SupplyItemEntity> = emptyList(),
    val journal: List<JournalEntryEntity> = emptyList(),
    val milestones: List<MilestoneEntity> = emptyList(),
    val reminders: List<CustomReminderEntity> = emptyList()
)

data class InjectionSiteInfo(
    val id: String,
    val shortName: String,
    val fullName: String,
    val route: String,                       // IM | SubQ
    val isFront: Boolean,
    val normX: Float,                        // 0..1 on silhouette canvas
    val normY: Float,                        // 0..1 on silhouette canvas
    val cooldownDays: Int = 14
)

object InjectionSites {
    val ALL: List<InjectionSiteInfo> = listOf(
        // Front body sites
        InjectionSiteInfo("delt_l", "L DELT", "Left Deltoid", "IM", true, 0.25f, 0.23f, 14),
        InjectionSiteInfo("delt_r", "R DELT", "Right Deltoid", "IM", true, 0.75f, 0.23f, 14),
        InjectionSiteInfo("ab_ul", "AB UL", "Abdomen Upper Left", "SubQ", true, 0.42f, 0.41f, 10),
        InjectionSiteInfo("ab_ur", "AB UR", "Abdomen Upper Right", "SubQ", true, 0.58f, 0.41f, 10),
        InjectionSiteInfo("ab_ll", "AB LL", "Abdomen Lower Left", "SubQ", true, 0.42f, 0.48f, 10),
        InjectionSiteInfo("ab_lr", "AB LR", "Abdomen Lower Right", "SubQ", true, 0.58f, 0.48f, 10),
        InjectionSiteInfo("thigh_l", "L THIGH", "Left Vastus Lateralis", "IM", true, 0.36f, 0.66f, 14),
        InjectionSiteInfo("thigh_r", "R THIGH", "Right Vastus Lateralis", "IM", true, 0.64f, 0.66f, 14),
        // Back body sites
        InjectionSiteInfo("vg_l", "L VG", "Left Ventrogluteal", "IM", false, 0.30f, 0.48f, 14),
        InjectionSiteInfo("vg_r", "R VG", "Right Ventrogluteal", "IM", false, 0.70f, 0.48f, 14),
        InjectionSiteInfo("dg_l", "L DG", "Left Dorsogluteal", "IM", false, 0.39f, 0.51f, 14),
        InjectionSiteInfo("dg_r", "R DG", "Right Dorsogluteal", "IM", false, 0.61f, 0.51f, 14),
        InjectionSiteInfo("glsq_l", "L GL-SQ", "Left Glute SubQ", "SubQ", false, 0.36f, 0.57f, 10),
        InjectionSiteInfo("glsq_r", "R GL-SQ", "Right Glute SubQ", "SubQ", false, 0.64f, 0.57f, 10)
    )

    fun byId(id: String?): InjectionSiteInfo? = ALL.firstOrNull { it.id == id }
}
