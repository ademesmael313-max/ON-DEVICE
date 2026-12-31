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
 * Assisted factories for the background workers. Dagger
 * implements each interface, supplying the injected
 * dependencies and forwarding the assisted
 * [Context] and [WorkerParameters].
 */
@AssistedFactory
interface ScanWorkerFactory {
    fun create(context: Context, params: WorkerParameters): ScanWorker
}

@AssistedFactory
interface OcrWorkerFactory {
    fun create(context: Context, params: WorkerParameters): OcrWorker
}

@AssistedFactory
interface ClassificationWorkerFactory {
    fun create(context: Context, params: WorkerParameters): ClassificationWorker
}

/**
 * Bridge between WorkManager and the Hilt-assisted workers.
 *
 * Resolves the assisted factories through a Hilt entry point
 * and dispatches by worker class name, so worker creation
 * needs no generated multibinding map (and no androidx.hilt
 * annotation processors).
 */
class AssistedWorkerFactory(context: Context) : WorkerFactory() {

    private val factories: Map<String, (Context, WorkerParameters) -> ListenableWorker> =
        EntryPointAccessors.fromApplication(
            context,
            WorkerFactoriesEntryPoint::class.java
        ).let { entryPoint ->
            val scanFactory = entryPoint.scanWorkerFactory()
            val ocrFactory = entryPoint.ocrWorkerFactory()
            val classificationFactory = entryPoint.classificationWorkerFactory()
            mapOf(
                ScanWorker::class.java.name to { appContext: Context, params: WorkerParameters ->
                    scanFactory.create(appContext, params)
                },
                OcrWorker::class.java.name to { appContext: Context, params: WorkerParameters ->
                    ocrFactory.create(appContext, params)
                },
                ClassificationWorker::class.java.name to { appContext: Context, params: WorkerParameters ->
                    classificationFactory.create(appContext, params)
                }
            )
        }

    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters
    ): ListenableWorker? =
        factories[workerClassName]?.invoke(appContext, workerParameters)
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WorkerFactoriesEntryPoint {
    fun scanWorkerFactory(): ScanWorkerFactory
    fun ocrWorkerFactory(): OcrWorkerFactory
    fun classificationWorkerFactory(): ClassificationWorkerFactory
}
