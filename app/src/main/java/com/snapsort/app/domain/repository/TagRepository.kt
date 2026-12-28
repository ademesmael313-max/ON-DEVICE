package com.snapsort.app.domain.repository

import com.snapsort.app.domain.model.Tag
import kotlinx.coroutines.flow.Flow

/** Tag data access. */
interface TagRepository {

    fun observeAll(): Flow<List<Tag>>
}
