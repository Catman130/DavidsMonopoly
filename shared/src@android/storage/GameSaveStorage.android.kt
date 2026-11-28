package com.example.davidsmonopoly.storage

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import java.io.File

private class AndroidFileGameSaveStorage(
    private val filesDir: File,
) : GameSaveStorage {

    private fun slotFile(slotId: Int): File = File(filesDir, "nebula_save_slot_$slotId.dat")

    override fun saveSlot(slotId: Int, payload: String): Boolean {
        return try {
            if (!filesDir.exists()) filesDir.mkdirs()
            val target = slotFile(slotId)
            val tmp = File(filesDir, "nebula_save_slot_${slotId}.tmp")
            tmp.writeText(payload, Charsets.UTF_8)
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                target.writeText(payload, Charsets.UTF_8)
                tmp.delete()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    override fun loadSlot(slotId: Int): String? {
        return try {
            val file = slotFile(slotId)
            if (file.exists()) file.readText(Charsets.UTF_8) else null
        } catch (_: Exception) {
            null
        }
    }

    override fun deleteSlot(slotId: Int) {
        try {
            val file = slotFile(slotId)
            if (file.exists()) file.delete()
        } catch (_: Exception) {
            // Ignore cleanup failure
        }
    }
}

@Composable
actual fun rememberGameSaveStorage(): GameSaveStorage {
    if (LocalInspectionMode.current) {
        return remember { InMemoryGameSaveStorage() }
    }
    val appContext: Context = LocalContext.current.applicationContext
    return remember(appContext) { AndroidFileGameSaveStorage(appContext.filesDir) }
}
