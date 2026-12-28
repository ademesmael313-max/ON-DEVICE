package com.snapsort.app.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index

/** Many-to-many join between screenshots and tags. */
@Entity(
    tableName = "screenshot_tags",
    primaryKeys = ["screenshotId", "tagId"],
    indices = [
        Index(value = ["screenshotId"]),
        Index(value = ["tagId"])
    ]
)
data class ScreenshotTagCrossRef(
    val screenshotId: Long,
    val tagId: Long
)
