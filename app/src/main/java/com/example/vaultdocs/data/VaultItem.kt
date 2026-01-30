package com.example.vaultdocs.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vault_items")
data class VaultItem(
    @PrimaryKey val id: String,
    val createdAt: Long,
    val displayName: String,
    val mime: String,
    val internalPath: String?,
    val contentUri: String?
)
