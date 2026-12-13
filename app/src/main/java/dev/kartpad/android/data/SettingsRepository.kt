package dev.kartpad.android.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

private val Context.kartPadDataStore: DataStore<Preferences> by preferencesDataStore(name = "kartpad_config_v1")

class SettingsRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val configKey = stringPreferencesKey("config_json")
    private val benchmarksKey = stringPreferencesKey("benchmarks_json")
    private val miisKey = stringPreferencesKey("miis_json")
    private val ghostsKey = stringPreferencesKey("ghosts_json")
    private val touchOffsetsKey = stringPreferencesKey("touch_offsets_json")

    val configFlow: Flow<KartPadConfig> = context.kartPadDataStore.data.map { prefs ->
        val raw = prefs[configKey]
        if (raw.isNullOrBlank()) {
            KartPadConfig()
        } else {
            runCatching { json.decodeFromString<KartPadConfig>(raw) }.getOrDefault(KartPadConfig())
        }
    }

    val benchmarksFlow: Flow<List<BenchmarkRecord>> = context.kartPadDataStore.data.map { prefs ->
        val raw = prefs[benchmarksKey]
        if (raw.isNullOrBlank()) emptyList()
        else runCatching { json.decodeFromString<List<BenchmarkRecord>>(raw) }.getOrDefault(emptyList())
    }

    val miisFlow: Flow<List<MiiEntry>> = context.kartPadDataStore.data.map { prefs ->
        val raw = prefs[miisKey]
        if (raw.isNullOrBlank()) defaultMiis()
        else runCatching { json.decodeFromString<List<MiiEntry>>(raw) }.getOrDefault(defaultMiis())
    }

    val ghostsFlow: Flow<List<GhostEntry>> = context.kartPadDataStore.data.map { prefs ->
        val raw = prefs[ghostsKey]
        if (raw.isNullOrBlank()) defaultGhosts()
        else runCatching { json.decodeFromString<List<GhostEntry>>(raw) }.getOrDefault(defaultGhosts())
    }

    val touchOffsetsFlow: Flow<Map<String, TouchControlOffset>> = context.kartPadDataStore.data.map { prefs ->
        val raw = prefs[touchOffsetsKey]
        if (raw.isNullOrBlank()) defaultTouchOffsets()
        else runCatching { json.decodeFromString<Map<String, TouchControlOffset>>(raw) }
            .getOrDefault(defaultTouchOffsets())
    }

    suspend fun currentConfig(): KartPadConfig = configFlow.first()

    suspend fun updateConfig(transform: (KartPadConfig) -> KartPadConfig) {
        context.kartPadDataStore.edit { prefs ->
            val current = prefs[configKey]?.let {
                runCatching { json.decodeFromString<KartPadConfig>(it) }.getOrNull()
            } ?: KartPadConfig()
            val updated = transform(current)
            prefs[configKey] = json.encodeToString(updated)
            writeConfigTomlMirror(updated)
        }
    }

    suspend fun recordBenchmark(record: BenchmarkRecord) {
        context.kartPadDataStore.edit { prefs ->
            val existing = prefs[benchmarksKey]?.let {
                runCatching { json.decodeFromString<List<BenchmarkRecord>>(it) }.getOrNull()
            } ?: emptyList()
            val updated = (listOf(record) + existing).take(20)
            prefs[benchmarksKey] = json.encodeToString(updated)
        }
    }

    suspend fun addMii(entry: MiiEntry) {
        context.kartPadDataStore.edit { prefs ->
            val current = prefs[miisKey]?.let {
                runCatching { json.decodeFromString<List<MiiEntry>>(it) }.getOrNull()
            } ?: defaultMiis()
            prefs[miisKey] = json.encodeToString(current + entry)
        }
    }

    suspend fun removeMii(slot: Int) {
        context.kartPadDataStore.edit { prefs ->
            val current = prefs[miisKey]?.let {
                runCatching { json.decodeFromString<List<MiiEntry>>(it) }.getOrNull()
            } ?: defaultMiis()
            prefs[miisKey] = json.encodeToString(current.filterNot { it.slot == slot })
        }
    }

    suspend fun addGhost(entry: GhostEntry) {
        context.kartPadDataStore.edit { prefs ->
            val current = prefs[ghostsKey]?.let {
                runCatching { json.decodeFromString<List<GhostEntry>>(it) }.getOrNull()
            } ?: defaultGhosts()
            prefs[ghostsKey] = json.encodeToString(listOf(entry) + current)
        }
    }

    suspend fun updateTouchOffsets(offsets: Map<String, TouchControlOffset>) {
        context.kartPadDataStore.edit { prefs ->
            prefs[touchOffsetsKey] = json.encodeToString(offsets)
        }
    }

    suspend fun resetTouchOffsets() {
        updateTouchOffsets(defaultTouchOffsets())
    }

    /** Keeps KartPad/Config.toml synchronized on disk for portable profile export/diagnostics. */
    private fun writeConfigTomlMirror(config: KartPadConfig) {
        runCatching {
            val dir = File(context.filesDir, "KartPad")
            dir.mkdirs()
            val toml = buildString {
                appendLine("[video]")
                appendLine("engine = \"${config.graphicsEngine.id}\"")
                appendLine("render_scale = ${config.renderScale}")
                appendLine("decouple_native_display = ${config.decoupleFromNativeDisplay}")
                appendLine("target_fps = ${config.targetFps}")
                appendLine("skip_unready_pipelines = ${config.skipUnreadyPipelines}")
                appendLine("precompile_shaders = ${config.precompileShadersAtLaunch}")
                appendLine("disable_copy_filter = ${config.disableCopyFilter}")
                appendLine("disable_bloom = ${config.disableBloom}")
                appendLine("aspect_mode = ${config.aspectMode.id}")
                appendLine()
                appendLine("[android_perf]")
                appendLine("adpf_hints = ${config.adpfPerformanceHints}")
                appendLine("unbuffered_input = ${config.unbufferedInput}")
                appendLine("match_display_refresh = ${config.matchDisplayRefresh}")
                appendLine("sustained_performance = ${config.sustainedPerformance}")
                appendLine("thermal_auto_scale = ${config.thermalAutoScale}")
                appendLine("simpler_computer_karts = ${config.simplerComputerKarts}")
                appendLine()
                appendLine("[retro_rewind]")
                appendLine("auto_update = ${config.retroAutoUpdateEnabled}")
                appendLine("installed_version = \"${config.retroInstalledVersion}\"")
                appendLine("country = \"${config.countryCode}\"")
                appendLine("wfc_host = \"${config.wfcServerHost}\"")
            }
            File(dir, "Config.toml").writeText(toml)
        }
    }

    companion object {
        fun defaultTouchOffsets(): Map<String, TouchControlOffset> = mapOf(
            "stick" to TouchControlOffset("stick", 0.16f, 0.68f, 1.05f, false),
            "dpad" to TouchControlOffset("dpad", 0.14f, 0.38f, 0.85f, true),
            "A" to TouchControlOffset("A", 0.86f, 0.68f, 1.20f, false),
            "B" to TouchControlOffset("B", 0.74f, 0.77f, 1.15f, false),
            "R" to TouchControlOffset("R", 0.88f, 0.48f, 1.05f, false),
            "L" to TouchControlOffset("L", 0.14f, 0.24f, 1.0f, false),
            "X" to TouchControlOffset("X", 0.77f, 0.56f, 1.0f, false),
            "Start" to TouchControlOffset("Start", 0.50f, 0.12f, 0.90f, false),
        )

        fun defaultMiis(): List<MiiEntry> = listOf(
            MiiEntry(0, "Racer", "Local"),
            MiiEntry(1, "PadV9 Pro", "KartPad"),
            MiiEntry(2, "Guest 2", "Wii"),
            MiiEntry(3, "Guest 3", "Wii"),
        )

        fun defaultGhosts(): List<GhostEntry> = listOf(
            GhostEntry("g1", "Luigi Circuit", "01:12.484", "Racer", false),
            GhostEntry("g2", "Coconut Mall", "01:58.912", "PadV9 Pro", true),
        )
    }
}
