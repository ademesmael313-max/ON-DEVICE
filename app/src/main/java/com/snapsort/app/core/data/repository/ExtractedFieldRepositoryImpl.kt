package com.snapsort.app.core.data.repository

import com.snapsort.app.core.common.DefaultDispatcher
import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.core.data.local.dao.ExtractedFieldDao
import com.snapsort.app.core.data.local.entity.toDomain
import com.snapsort.app.core.data.local.entity.toEntity
import com.snapsort.app.domain.model.ExtractedField
import com.snapsort.app.domain.repository.ExtractedFieldRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Room-backed [ExtractedFieldRepository]. */
class ExtractedFieldRepositoryImpl(
    private val extractedFieldDao: ExtractedFieldDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : ExtractedFieldRepository {

    override fun observeForScreenshot(screenshotId: Long): Flow<List<ExtractedField>> =
        extractedFieldDao.observeForScreenshot(screenshotId)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(defaultDispatcher)

    override suspend fun fieldsForScreenshot(screenshotId: Long): List<ExtractedField> =
        withContext(ioDispatcher) {
            extractedFieldDao.getForScreenshot(screenshotId).map { it.toDomain() }
        }

    override suspend fun upsert(field: ExtractedField): Long =
        withContext(ioDispatcher) { extractedFieldDao.insert(field.toEntity()) }

    override suspend fun deleteForScreenshot(screenshotId: Long) {
        withContext(ioDispatcher) { extractedFieldDao.deleteForScreenshot(screenshotId) }
    }
}
