package com.snapsort.app.core.data.work

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import dagger.assisted.AssistedFactory
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Bridge between WorkManager and Hilt-assisted workers.
 *
 * The workers' `@AssistedInject` constructors make Dagger generate
 * `*_Factory` assisted factories. This factory resolves them
 * through a Hilt entry point and dispatches by class name, so
 * worker creation needs no generated multibinding map (and no
 * androidx.hilt annotation processors).
 */
class AssistedWorkerFactory(context: Context) : WorkerFactory() {

    private val factories: Map<String, AssistedFactory<out ListenableWorker>> =
        EntryPointAccessors.fromApplication(
            context,
            WorkerFactoriesEntryPoint::class.java
        ).let { entryPoint ->
            mapOf(
                ScanWorker::class.java.name to entryPoint.scanWorkerFactory(),
                OcrWorker::class.java.name to entryPoint.ocrWorkerFactory(),
                ClassificationWorker::class.java.name to entryPoint.classificationWorkerFactory()
            )
        }

    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters
    ): ListenableWorker? =
        factories[workerClassName]?.create(appContext, workerParameters)
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WorkerFactoriesEntryPoint {
    fun scanWorkerFactory(): ScanWorker_Factory
    fun ocrWorkerFactory(): OcrWorker_Factory
    fun classificationWorkerFactory(): ClassificationWorker_Factory
}
