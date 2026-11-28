package com.example.davidsmonopoly.storage

import androidx.compose.runtime.Composable

interface GameSaveStorage {
    fun saveSlot(slotId: Int, payload: String): Boolean
    fun loadSlot(slotId: Int): String?
    fun deleteSlot(slotId: Int)
}

class InMemoryGameSaveStorage : GameSaveStorage {
    private val data = mutableMapOf<Int, String>()

    override fun saveSlot(slotId: Int, payload: String): Boolean {
        data[slotId] = payload
        return true
    }

    override fun loadSlot(slotId: Int): String? = data[slotId]

    override fun deleteSlot(slotId: Int) {
        data.remove(slotId)
    }
}

@Composable
expect fun rememberGameSaveStorage(): GameSaveStorage
