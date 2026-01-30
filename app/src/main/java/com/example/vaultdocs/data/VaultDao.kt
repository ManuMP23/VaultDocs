package com.example.vaultdocs.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_items ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<VaultItem>>

    @Insert
    suspend fun insert(item: VaultItem)

    @Query("DELETE FROM vault_items")
    suspend fun deleteAll()

    @Query("SELECT * FROM vault_items ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLast(): VaultItem?
}
