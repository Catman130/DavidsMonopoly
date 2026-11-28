@file:OptIn(ExperimentalWasmJsInterop::class)

package com.example.davidsmonopoly.storage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Suppress("UNUSED_PARAMETER")
private fun jsSetLocalStorageItem(key: String, value: String): Boolean =
    js("(() => { try { window.localStorage.setItem(key, value); return true; } catch (e) { return false; } })()")

@Suppress("UNUSED_PARAMETER")
private fun jsGetLocalStorageItem(key: String): String =
    js("(() => { try { const v = window.localStorage.getItem(key); return v === null ? '' : v; } catch (e) { return ''; } })()")

@Suppress("UNUSED_PARAMETER")
private fun jsRemoveLocalStorageItem(key: String): Unit =
    js("(() => { try { window.localStorage.removeItem(key); } catch (e) {} })()")

private class WasmLocalGameSaveStorage : GameSaveStorage {
    private fun key(slotId: Int): String = "nebula_frontier_save_slot_$slotId"

    override fun saveSlot(slotId: Int, payload: String): Boolean =
        jsSetLocalStorageItem(key(slotId), payload)

    override fun loadSlot(slotId: Int): String? =
        jsGetLocalStorageItem(key(slotId)).takeIf { it.isNotEmpty() }

    override fun deleteSlot(slotId: Int) {
        jsRemoveLocalStorageItem(key(slotId))
    }
}

@Composable
actual fun rememberGameSaveStorage(): GameSaveStorage {
    return remember { WasmLocalGameSaveStorage() }
}
