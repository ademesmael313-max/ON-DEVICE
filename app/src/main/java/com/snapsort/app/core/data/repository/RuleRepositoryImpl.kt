package com.snapsort.app.core.data.repository

import com.snapsort.app.core.common.DefaultDispatcher
import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.core.data.local.dao.RuleDao
import com.snapsort.app.core.data.local.entity.toDomain
import com.snapsort.app.core.data.local.entity.toEntity
import com.snapsort.app.domain.model.Rule
import com.snapsort.app.domain.repository.RuleRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Room-backed [RuleRepository]. */
class RuleRepositoryImpl(
    private val ruleDao: RuleDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : RuleRepository {

    override fun observeAll(): Flow<List<Rule>> =
        ruleDao.observeAll()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(defaultDispatcher)

    override fun observeEnabled(): Flow<List<Rule>> =
        ruleDao.observeEnabled()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(defaultDispatcher)

    override suspend fun getById(id: Long): Rule? =
        withContext(ioDispatcher) { ruleDao.getById(id)?.toDomain() }

    override suspend fun upsert(rule: Rule): Long =
        withContext(ioDispatcher) { ruleDao.insert(rule.toEntity()) }

    override suspend fun delete(id: Long) {
        withContext(ioDispatcher) { ruleDao.deleteById(id) }
    }

    override suspend fun setEnabled(id: Long, isEnabled: Boolean) {
        withContext(ioDispatcher) { ruleDao.setEnabled(id, isEnabled) }
    }

    override suspend fun reorder(idsInOrder: List<Long>) {
        withContext(ioDispatcher) {
            idsInOrder.forEachIndexed { index, id -> ruleDao.updateSortOrder(id, index) }
        }
    }
}
