package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vault_entities")
data class VaultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isFolder: Boolean,
    val parentId: Long?, // null means root directory
    val size: Long, // in bytes, 0 for folders
    val mimeType: String?, // e.g. "application/pdf", "image/png", "folder"
    val addedTime: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
    val isPinned: Boolean = false,
    val localFilePath: String? = null, // For files copied to app private storage
    val ownerUsername: String = "Chinmay"
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String? = null,
    val dateMillis: Long, // Midnight of the day
    val timeMillis: Long? = null, // Time of day
    val category: String, // Academic, Personal, Finance, Work, Health
    val priority: String, // Low, Medium, High
    val isCompleted: Boolean = false,
    val repeatType: String = "None", // None, Daily, Weekly, Monthly
    val reminderOffsetMillis: Long? = null, // Reminder offset
    val addedTime: Long = System.currentTimeMillis(),
    val ownerUsername: String = "Chinmay"
)

@Entity(tableName = "activities")
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val action: String,
    val details: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val ownerUsername: String = "Chinmay"
)
