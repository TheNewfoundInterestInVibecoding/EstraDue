package app.phosphor.tracker.data

import android.content.Context
import app.phosphor.tracker.BuildConfig
import app.phosphor.tracker.pk.EsterType
import app.phosphor.tracker.pk.ScheduleEngine
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.max

class PhosphorRepository(
    val context: Context,
    val db: AppDatabase,
    val store: SettingsStore
) {
    val dao: PhosphorDao = db.dao()
    val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    suspend fun ensureSeeded() {
        val prefs = store.current()
        if (prefs.seeded) return
        if (BuildConfig.PRELOAD_PERSONAL) {
            seedPersonalState()
        } else {
            seedCleanPublicState()
        }
        store.update { it.copy(seeded = true) }
    }

    /**
     * Loads a local gitignored `app/src/personal/assets/personal_seed.json` if bundled
     * into the `personal` flavor. ZERO personal data lives in tracked source code.
     */
    suspend fun seedPersonalState() {
        val raw = runCatching {
            context.assets.open("personal_seed.json").bufferedReader().use { it.readText() }
        }.getOrNull()
        if (!raw.isNullOrBlank()) {
            val loaded = runCatching { importBackupJson(raw) }.isSuccess
            if (loaded) return
        }
        seedCleanPublicState()
    }

    /** Clean public GitHub release seed: zero personal history, zero fake shots. */
    suspend fun seedCleanPublicState() {
        dao.clearBlocks(); dao.clearInjections(); dao.clearPresets()
        dao.clearVials(); dao.clearSupplies(); dao.clearMilestones(); dao.clearReminders(); dao.clearJournal()

        val today = LocalDate.now()
        store.update {
            it.copy(
                startDateIso = today.toString(),
                regimenName = "my regimen",
                calibrationFactor = 1.0,
                snoozedUntilMs = 0L
            )
        }
        dao.upsertBlock(
            RegimenBlockEntity(
                isRepeating = true,
                esterName = EsterType.EV_IM.name,
                doseMg = 5.0,
                intervalDays = 5.0,
                fromDay = 0.0,
                label = "Default"
            )
        )
        val evPreset = listOf(RegimenBlockEntity(isRepeating = true, esterName = "EV_IM", doseMg = 5.0, intervalDays = 5.0, fromDay = 0.0))
        val eenPreset = listOf(RegimenBlockEntity(isRepeating = true, esterName = "EEN_IM", doseMg = 5.0, intervalDays = 7.0, fromDay = 0.0))
        dao.upsertPreset(SavedPresetEntity(name = "EV 5mg/5d", createdAtMs = System.currentTimeMillis(), blocksJson = json.encodeToString(evPreset)))
        dao.upsertPreset(SavedPresetEntity(name = "EEn 5mg/7d", createdAtMs = System.currentTimeMillis() - 1000, blocksJson = json.encodeToString(eenPreset)))
    }

    suspend fun seedDefaultState(startDateIso: String = LocalDate.now().toString(), hour: Int = 9, minute: Int = 0) {
        if (BuildConfig.PRELOAD_PERSONAL) seedPersonalState() else seedCleanPublicState()
    }

    suspend fun logInjectionAndUpdateInventory(
        entity: InjectionEntity,
        autoDecrementVial: Boolean,
        autoDecrementSupplies: Boolean
    ): Long {
        val isNew = entity.id == 0L
        val savedId = dao.upsertInjection(entity)
        if (isNew && entity.status == "LOGGED") {
            if (autoDecrementVial && entity.vialId != null) {
                val vial = dao.getVials().firstOrNull { it.id == entity.vialId }
                if (vial != null && vial.concentrationMgMl > 0.0) {
                    val drawMl = entity.volumeMl ?: (entity.doseMg / vial.concentrationMgMl)
                    val totalUsed = drawMl + vial.deadSpaceMlPerDraw
                    dao.updateVial(vial.copy(remainingVolumeMl = max(0.0, vial.remainingVolumeMl - totalUsed)))
                }
            }
            if (autoDecrementSupplies) {
                for (item in dao.getSupplies()) {
                    if (!item.autoDecrement) continue
                    val updatedQty = when (item.category) {
                        "SHARPS" -> (item.quantity + 2).coerceAtMost(item.capacity)
                        "SWAB" -> (item.quantity - 2).coerceAtLeast(0)
                        else -> (item.quantity - 1).coerceAtLeast(0)
                    }
                    dao.upsertSupply(item.copy(quantity = updatedQty))
                }
            }
        }
        return savedId
    }

    suspend fun exportBackupJson(): String {
        val prefs = store.current()
        val payload = FullBackupPayload(
            version = 1,
            exportedAtMs = System.currentTimeMillis(),
            startDateIso = prefs.startDateIso,
            regimenName = prefs.regimenName,
            calibrationFactor = prefs.calibrationFactor,
            targetLowPgMl = prefs.targetLowPgMl,
            targetHighPgMl = prefs.targetHighPgMl,
            blocks = dao.getBlocks(),
            injections = dao.getInjections(),
            presets = dao.getPresets(),
            labs = dao.getLabs(),
            vials = dao.getVials(),
            supplies = dao.getSupplies(),
            journal = dao.getJournal(),
            milestones = dao.getMilestones(),
            reminders = dao.getReminders()
        )
        return json.encodeToString(payload)
    }

    suspend fun importBackupJson(plainJson: String) {
        val payload = json.decodeFromString<FullBackupPayload>(plainJson)
        dao.clearBlocks(); dao.clearInjections(); dao.clearPresets(); dao.clearLabs()
        dao.clearVials(); dao.clearSupplies(); dao.clearJournal(); dao.clearMilestones(); dao.clearReminders()
        if (payload.blocks.isNotEmpty()) dao.insertBlocks(payload.blocks)
        if (payload.injections.isNotEmpty()) dao.insertInjections(payload.injections)
        if (payload.presets.isNotEmpty()) dao.insertPresets(payload.presets)
        if (payload.labs.isNotEmpty()) dao.insertLabs(payload.labs)
        if (payload.vials.isNotEmpty()) dao.insertVials(payload.vials)
        if (payload.supplies.isNotEmpty()) dao.insertSupplies(payload.supplies)
        if (payload.journal.isNotEmpty()) dao.insertJournal(payload.journal)
        if (payload.milestones.isNotEmpty()) dao.insertMilestones(payload.milestones)
        if (payload.reminders.isNotEmpty()) dao.insertReminders(payload.reminders)
        store.update {
            it.copy(
                seeded = true,
                startDateIso = payload.startDateIso,
                regimenName = payload.regimenName,
                calibrationFactor = payload.calibrationFactor,
                targetLowPgMl = payload.targetLowPgMl,
                targetHighPgMl = payload.targetHighPgMl
            )
        }
    }

    suspend fun exportInjectionsCsv(): String {
        val rows = dao.getInjections()
        val prefs = store.current()
        val startMs = ScheduleEngine.startEpochMs(prefs.startDateIso, prefs.defaultHour, prefs.defaultMinute)
        val sb = StringBuilder()
        sb.appendLine("id,date_iso,day_offset,ester,dose_mg,volume_ml,route,status,one_off,next_gap_days,notes")
        for (r in rows) {
            val dateIso = ScheduleEngine.localDateOf(r.timestampMs)
            val day = String.format("%.2f", ScheduleEngine.dayOffsetOf(r.timestampMs, startMs))
            val cleanNotes = r.notes.replace("\"", "\"\"")
            sb.appendLine("${r.id},$dateIso,$day,${r.esterName},${r.doseMg},${r.volumeMl ?: ""},${r.route},${r.status},${r.isOneOffOverride},${r.overrideNextIntervalDays ?: ""},\"$cleanNotes\"")
        }
        return sb.toString()
    }

    suspend fun wipeAllData() {
        dao.clearBlocks(); dao.clearInjections(); dao.clearPresets(); dao.clearLabs()
        dao.clearVials(); dao.clearSupplies(); dao.clearJournal(); dao.clearMilestones(); dao.clearReminders()
        store.update { it.copy(seeded = true, calibrationFactor = 1.0, snoozedUntilMs = 0L, checklistDoneCsv = "") }
    }
}
