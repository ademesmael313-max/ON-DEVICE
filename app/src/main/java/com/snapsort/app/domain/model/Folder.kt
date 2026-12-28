package com.snapsort.app.domain.model

/** Domain model for a sort folder (built-in or user-created). */
data class Folder(
    val id: Long,
    val name: String,
    val iconName: String,
    val colorArgb: Int,
    val isBuiltIn: Boolean,
    val sortOrder: Int,
    val screenshotCount: Int = 0
)
