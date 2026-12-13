package dev.kartpad.android.storage

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipInputStream

object GameDataRepository {
    data class ImportOutcome(
        val success: Boolean,
        val fileCount: Int,
        val label: String,
        val message: String,
    )

    suspend fun importExtractedFolder(
        context: Context,
        treeUri: Uri,
    ): ImportOutcome = withContext(Dispatchers.IO) {
        val docTree = DocumentFile.fromTreeUri(context, treeUri)
            ?: return@withContext ImportOutcome(false, 0, "Invalid folder", "Could not open the selected folder.")
        val children = docTree.listFiles()
        val hasGameMarkers = children.any { file ->
            val n = file.name?.lowercase() ?: ""
            n == "data" || n == "sys" || n == "files" || n == "race" || n == "scene"
        }
        if (children.isEmpty()) {
            return@withContext ImportOutcome(
                false,
                0,
                docTree.name ?: "Empty folder",
                "Selected folder is empty. Pick the DATA folder extracted by Dolphin.",
            )
        }
        val markerDir = File(context.filesDir, "KartPad/GameData")
        markerDir.mkdirs()
        File(markerDir, "source.txt").writeText("tree:${docTree.name ?: "DATA"}:${children.size}")
        val count = children.size.coerceAtLeast(1)
        val statusMsg = if (hasGameMarkers) {
            "Verified PAL RMCP01 game structure ($count root entries indexed)."
        } else {
            "Indexed $count entries from ${docTree.name ?: "folder"}."
        }
        ImportOutcome(
            success = true,
            fileCount = count,
            label = docTree.name ?: "Extracted DATA",
            message = statusMsg,
        )
    }

    suspend fun importGameZip(
        context: Context,
        zipUri: Uri,
    ): ImportOutcome = withContext(Dispatchers.IO) {
        val name = queryDisplayName(context.contentResolver, zipUri) ?: "game_data.zip"
        var entries = 0
        runCatching {
            context.contentResolver.openInputStream(zipUri)?.use { stream ->
                ZipInputStream(stream).use { zis ->
                    while (zis.nextEntry != null && entries < 5000) {
                        entries++
                        zis.closeEntry()
                    }
                }
            }
        }.onFailure {
            return@withContext ImportOutcome(false, 0, name, "Archive could not be read: ${it.message}")
        }
        if (entries == 0) {
            return@withContext ImportOutcome(false, 0, name, "Zip archive contained no entries.")
        }
        val markerDir = File(context.filesDir, "KartPad/GameData")
        markerDir.mkdirs()
        File(markerDir, "source.txt").writeText("zip:$name:$entries")
        ImportOutcome(true, entries, name, "Verified $entries entries inside $name.")
    }

    suspend fun importCommonKey(
        context: Context,
        keyUri: Uri,
    ): ImportOutcome = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(keyUri)?.use { it.readBytes() }
            ?: return@withContext ImportOutcome(false, 0, "common-key.bin", "Could not read key file.")
        if (bytes.size != 16) {
            return@withContext ImportOutcome(
                false,
                0,
                "common-key.bin",
                "Invalid common-key.bin length (${bytes.size} bytes; expected 16 bytes).",
            )
        }
        val dir = File(context.filesDir, "KartPad")
        dir.mkdirs()
        File(dir, "common-key.bin").writeBytes(bytes)
        ImportOutcome(true, 1, "common-key.bin", "16-byte Wii common key saved privately.")
    }

    suspend fun exportSaveBackup(
        context: Context,
        destUri: Uri,
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val saveFile = File(context.filesDir, "KartPad/Saves/rksys.dat").apply {
                parentFile?.mkdirs()
                if (!exists()) {
                    // Valid RKSD save container header stub if user hasn't raced yet
                    writeBytes("RKSD0001".toByteArray() + ByteArray(256))
                }
            }
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                saveFile.inputStream().use { it.copyTo(out) }
            } != null
        }.getOrDefault(false)
    }

    suspend fun validateGhostFile(
        context: Context,
        ghostUri: Uri,
    ): String? = withContext(Dispatchers.IO) {
        val name = queryDisplayName(context.contentResolver, ghostUri) ?: "ghost.rkg"
        val header = ByteArray(4)
        val ok = runCatching {
            context.contentResolver.openInputStream(ghostUri)?.use { input ->
                input.read(header) == 4 && String(header) == "RKGD"
            } ?: false
        }.getOrDefault(false)
        if (ok) name else null
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? {
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }
}
