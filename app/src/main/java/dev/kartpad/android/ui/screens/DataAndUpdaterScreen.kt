package dev.kartpad.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.work.WorkInfo
import dev.kartpad.android.data.GhostEntry
import dev.kartpad.android.data.KartPadConfig
import dev.kartpad.android.data.MiiEntry
import dev.kartpad.android.ui.components.ActionRowCard
import dev.kartpad.android.ui.components.PacingPill
import dev.kartpad.android.ui.components.SectionHeader
import dev.kartpad.android.ui.components.ToggleRowCard
import dev.kartpad.android.ui.theme.LocalTelemetryColors
import dev.kartpad.android.updater.RetroRewindAutoUpdateWorker

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DataAndUpdaterScreen(
    config: KartPadConfig,
    miis: List<MiiEntry>,
    ghosts: List<GhostEntry>,
    retroCheckState: String,
    retroWorkInfo: WorkInfo?,
    onUpdateConfig: ((KartPadConfig) -> KartPadConfig) -> Unit,
    onCheckRetroUpdate: () -> Unit,
    onTriggerPackSyncNow: () -> Unit,
    onCancelRetroUpdate: () -> Unit,
    onPickGameFolder: () -> Unit,
    onPickGameZip: () -> Unit,
    onPickCommonKey: () -> Unit,
    onExportSaveBackup: () -> Unit,
    onImportGhost: () -> Unit,
    onAddMii: (String) -> Unit,
    onRemoveMii: (Int) -> Unit,
) {
    val telemetryColors = LocalTelemetryColors.current
    var showAddMiiDialog by remember { mutableStateOf(false) }
    var newMiiName by remember { mutableStateOf("") }

    val isUpdating = retroWorkInfo != null &&
        (retroWorkInfo.state == WorkInfo.State.RUNNING || retroWorkInfo.state == WorkInfo.State.ENQUEUED)
    val progressPct = retroWorkInfo?.progress?.getInt(RetroRewindAutoUpdateWorker.KEY_PROGRESS_PCT, 0) ?: 0

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = "DATA & RETRO REWIND",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "Automatic online Retro WFC pack updates, SAF game import, saves, ghosts & Miis",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Retro Rewind Auto-Updater section
            item { SectionHeader(title = "Retro Rewind Online Auto-Updater") }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, telemetryColors.cardBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "Pack v${config.retroInstalledVersion}",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Remote latest: v${config.retroLatestKnownVersion} · $retroCheckState",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PacingPill(
                                label = if (config.retroUpdateAvailable) "UPDATE READY" else "SYNCED",
                                color = if (config.retroUpdateAvailable) telemetryColors.warn else telemetryColors.good,
                            )
                        }
                        if (isUpdating) {
                            LinearProgressIndicator(
                                progress = { (progressPct / 100f).coerceIn(0.05f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onCheckRetroUpdate,
                                enabled = !isUpdating,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("rr_check_now_button"),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Check Manifest")
                            }
                            OutlinedButton(
                                onClick = if (isUpdating) onCancelRetroUpdate else onTriggerPackSyncNow,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("rr_sync_button"),
                            ) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isUpdating) "Cancel" else "Sync Pack Now")
                            }
                        }
                    }
                }
            }
            item {
                ToggleRowCard(
                    title = "Auto-Update Retro Rewind in Background",
                    description = "Periodically checks update.rwfc.net every 6 hours so online WFC rooms never fail",
                    checked = config.retroAutoUpdateEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(retroAutoUpdateEnabled = v) } },
                    testTag = "toggle_rr_auto_update",
                    icon = Icons.Rounded.CloudDownload,
                )
            }
            item {
                ToggleRowCard(
                    title = "Only Auto-Download on Unmetered Wi-Fi",
                    description = "Defers background pack updates when using mobile hotspot or cellular data",
                    checked = config.retroAutoCheckWifiOnly,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(retroAutoCheckWifiOnly = v) } },
                    testTag = "toggle_rr_wifi_only",
                    icon = Icons.Rounded.Wifi,
                )
            }
            item {
                ToggleRowCard(
                    title = "Custom Retro Rewind Music Pack",
                    description = "Enable custom brstm track music replacements inside RetroRewind6/MyStuff",
                    checked = config.retroMusicCustomEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(retroMusicCustomEnabled = v) } },
                    testTag = "toggle_rr_music",
                    icon = Icons.Rounded.LibraryMusic,
                )
            }

            // SAF Game Data & Saves
            item { SectionHeader(title = "Game Data, Keys & Saves (SAF)") }
            item {
                ActionRowCard(
                    title = "Import Extracted Game Folder",
                    subtitle = if (config.gameDataImported) {
                        "${config.gameDataLabel} (${config.gameDataFileCount} entries indexed)"
                    } else {
                        "Select extracted PAL RMCP01 DATA folder via Storage Access Framework"
                    },
                    icon = Icons.Rounded.FolderOpen,
                    trailingBadge = if (config.gameDataImported) "READY" else "PICK",
                    onClick = onPickGameFolder,
                    testTag = "import_folder_button",
                )
            }
            item {
                ActionRowCard(
                    title = "Import Game Archive (.zip)",
                    subtitle = "Verify & index compressed game data archive directly",
                    icon = Icons.Rounded.UploadFile,
                    trailingBadge = "ZIP",
                    onClick = onPickGameZip,
                    testTag = "import_zip_button",
                )
            }
            item {
                ActionRowCard(
                    title = "Import Wii Common Key (common-key.bin)",
                    subtitle = if (config.commonKeyInstalled) "16-byte key installed privately" else "Required for encrypted disc image decryption",
                    icon = Icons.Rounded.Key,
                    trailingBadge = if (config.commonKeyInstalled) "SAVED" else "16B",
                    onClick = onPickCommonKey,
                    testTag = "import_key_button",
                )
            }
            item {
                ActionRowCard(
                    title = "Export rksys.dat Save Backup",
                    subtitle = "Save license progress, unlocked karts & Time Trial records",
                    icon = Icons.Rounded.Backup,
                    trailingBadge = "EXPORT",
                    onClick = onExportSaveBackup,
                    testTag = "export_save_button",
                )
            }

            // Online Region & WFC
            item { SectionHeader(title = "Online Region & WFC Server") }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("GB", "US", "DE", "JP", "FR").forEach { code ->
                        FilterChip(
                            selected = config.countryCode == code,
                            onClick = { onUpdateConfig { it.copy(countryCode = code) } },
                            label = { Text("Flag: $code") },
                            modifier = Modifier.height(48.dp),
                        )
                    }
                }
            }
            item {
                ToggleRowCard(
                    title = "Custom Private WFC Server",
                    description = "Route online matchmaking to ${config.wfcServerHost}",
                    checked = config.privateServerEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(privateServerEnabled = v) } },
                    testTag = "toggle_private_wfc",
                    icon = Icons.Rounded.Public,
                )
            }

            // Ghosts
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionHeader(title = "Time Trial Ghosts (.rkg)")
                    TextButton(
                        onClick = onImportGhost,
                        modifier = Modifier.height(48.dp).testTag("import_ghost_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import .rkg")
                    }
                }
            }
            items(ghosts, key = { it.id }) { ghost ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, telemetryColors.cardBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, tint = telemetryColors.cyan)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(ghost.trackName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${ghost.playerName} · ${if (ghost.isRetro) "Retro Rewind" else "MKW PAL"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        PacingPill(label = ghost.lapTime, color = telemetryColors.cyan)
                    }
                }
            }

            // Miis
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionHeader(title = "Mii Garage (${miis.size})")
                    TextButton(
                        onClick = { showAddMiiDialog = true },
                        modifier = Modifier.height(48.dp).testTag("add_mii_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Mii")
                    }
                }
            }
            items(miis, key = { it.slot }) { mii ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, telemetryColors.cardBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Person, contentDescription = mii.name, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(mii.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Slot ${mii.slot + 1} · Creator: ${mii.creator}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (miis.size > 1) {
                            IconButton(
                                onClick = { onRemoveMii(mii.slot) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove ${mii.name}")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddMiiDialog) {
        AlertDialog(
            onDismissRequest = { showAddMiiDialog = false },
            title = { Text("Add Mii Driver") },
            text = {
                OutlinedTextField(
                    value = newMiiName,
                    onValueChange = { if (it.length <= 10) newMiiName = it },
                    label = { Text("Driver Name (max 10 chars)") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAddMii(newMiiName)
                        newMiiName = ""
                        showAddMiiDialog = false
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddMiiDialog = false }) { Text("Cancel") }
            },
        )
    }
}
